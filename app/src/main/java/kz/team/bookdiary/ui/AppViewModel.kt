package kz.team.bookdiary.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kz.team.bookdiary.data.OpenLibrarySource
import kz.team.bookdiary.BookDiaryApp
import kz.team.bookdiary.data.FriendsRepository
import kz.team.bookdiary.data.FriendsResponse
import kz.team.bookdiary.data.LibraryRepository
import kz.team.bookdiary.data.hasInternet
import kz.team.bookdiary.data.internetChanges
import kz.team.bookdiary.reminder.Reminders
import retrofit2.HttpException
import java.io.IOException
import kz.team.bookdiary.model.Review
import kz.team.bookdiary.model.*

/** Состояние экрана поиска (лекции 3, 10, 12). */
sealed interface SearchState {
    data object Idle : SearchState
    data object Loading : SearchState
    data object Empty : SearchState
    data class Success(val books: List<Book>, val offline: Boolean = false, val canRetry: Boolean = true) : SearchState
    data class Error(val message: String) : SearchState
}

/** MVVM: экран только показывает состояние, изменяет его ViewModel. */
@OptIn(FlowPreview::class)
class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val storage = (app as BookDiaryApp).let {
        LibraryRepository(it.storage, it.searchCache, OpenLibrarySource())
    }
    val online = app.internetChanges().stateIn(viewModelScope, SharingStarted.Eagerly, app.hasInternet())
    private var observation: Job? = null
    private var profileObservation: Job? = null
    private val _profiles = MutableStateFlow(emptyMap<String, AppData>())
    val profiles = _profiles.asStateFlow()
    private var searchJob: Job? = null
    private var subject = ""
    private var lastQuery = ""

    // Изменяемый поток закрыт (private), наружу отдаётся только StateFlow
    private val _data = MutableStateFlow(AppData())
    val data: StateFlow<AppData> = _data.asStateFlow()

    private val _user = MutableStateFlow<String?>(null)
    val user: StateFlow<String?> = _user.asStateFlow()

    private val _authError = MutableStateFlow<String?>(null)
    val authError: StateFlow<String?> = _authError.asStateFlow()

    private val _authBusy = MutableStateFlow(true)
    val authBusy: StateFlow<Boolean> = _authBusy.asStateFlow()

    fun register(name: String, password: String, repeat: String) =
        enter(Auth.checkRegistration(name, password, repeat)) { storage.register(name, password) }

    fun login(name: String, password: String) =
        enter(Auth.checkLogin(name, password)) { storage.login(name, password) }

    fun clearAuthError() { _authError.value = null }

    private fun enter(invalid: String?, action: suspend () -> String?) {
        _authError.value = invalid
        if (invalid != null || _authBusy.value) return
        _authBusy.value = true
        viewModelScope.launch {
            // Хеширование пароля идёт не на главном потоке
            val error = withContext(Dispatchers.Default) { action() }
            _authError.value = error
            if (error == null) {
                openAccount()
                Reminders.apply(getApplication(), _data.value)
            }
            _authBusy.value = false
        }
    }

    private suspend fun openAccount() {
        val name = storage.user ?: return
        val initial = storage.observe(name).first() ?: run {
            storage.logout()
            _authError.value = "Аккаунт деректерін оқу мүмкін болмады"
            return
        }
        profileObservation = storage.profiles(name).onEach { _profiles.value = it }
            .launchIn(viewModelScope)
        storage.lastSearch(name)?.let { saved ->
            _found.value = saved.books.associateBy { it.id }
            _searchState.value = SearchState.Success(saved.books, offline = true, canRetry = false)
        }
        _data.value = initial
        _user.value = name
        server?.saved(name)?.let { _serverFriends.value = it.relations() }
        observation = storage.observe(name).filterNotNull().onEach { _data.value = it }
            .launchIn(viewModelScope)
    }

    private fun change(transform: (AppData) -> AppData) {
        val name = _user.value ?: return
        viewModelScope.launch { storage.update(name, transform) }
    }

    fun logout() {
        observation?.cancel()
        profileObservation?.cancel()
        _profiles.value = emptyMap()
        _serverFriends.value = emptyMap()
        _foundPeople.value = null
        _friendsError.value = null
        _failed.value = emptySet()
        clearSearch()
        _found.value = emptyMap()
        storage.logout()
        Reminders.apply(getApplication(), AppData())
        _user.value = null
        _data.value = AppData()
    }

    private val _searchState = MutableStateFlow<SearchState>(SearchState.Idle)
    val searchState: StateFlow<SearchState> = _searchState.asStateFlow()

    private val _title = MutableStateFlow("")
    val title: StateFlow<String> = _title.asStateFlow()

    private val _author = MutableStateFlow("")
    val author: StateFlow<String> = _author.asStateFlow()

    // Книги из интернета, открытые в этом запуске
    private val _found = MutableStateFlow<Map<String, Book>>(emptyMap())
    val found: StateFlow<Map<String, Book>> = _found.asStateFlow()

    // Достар: сервер бапталса — ортақ серверден, әйтпесе осы телефондағы аккаунттардан
    private val server: FriendsRepository? = (app as BookDiaryApp).friends
    val sharedFriends = server != null
    private val _serverFriends = MutableStateFlow(emptyMap<String, Relation>())

    val relations: StateFlow<Map<String, Relation>> =
        combine(_user, _data, _profiles, _serverFriends) { user, data, profiles, fromServer ->
            when {
                user == null -> emptyMap()
                server != null -> fromServer
                else -> Friendship.relations(user, data, profiles)
            }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    /** Серверден табылғандар; null — іздеу әлі жасалмаған. */
    private val _foundPeople = MutableStateFlow<List<Person>?>(null)
    val foundPeople: StateFlow<List<Person>?> = _foundPeople.asStateFlow()

    private val _friendsError = MutableStateFlow<String?>(null)
    val friendsError: StateFlow<String?> = _friendsError.asStateFlow()

    init {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { storage.prepare() }
            openAccount()
            _authBusy.value = false
        }

        // Желі қосылғанда жанрлар интернетсіз іздеуге сақталады; желі үзілсе, тоқтайды
        viewModelScope.launch {
            online.collectLatest { connected ->
                if (!connected) return@collectLatest
                try {
                    storage.saveGenres()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // Бұл тек қосымша дайындық: қатесі қосымшаны тоқтатпауы керек
                }
            }
        }

        // Поиск запускается сам, когда пользователь перестал печатать
        combine(_title, _author) { title, author -> title to author }
            .drop(1)
            .debounce(700)
            .distinctUntilChanged()
            .onEach { (title, author) ->
                if ((title.isNotBlank() || author.isNotBlank()) && "$title|$author|" != lastQuery) search()
            }
            .launchIn(viewModelScope)
    }

    fun onTitleChange(value: String) { _title.value = value }
    fun onAuthorChange(value: String) { _author.value = value }

    fun book(id: String): Book? = _data.value.books[id] ?: _found.value[id] ?: Catalog.find(id)

    fun booksOn(data: AppData, shelf: Shelf): List<Book> =
        data.shelves.filterValues { it == shelf }.keys.mapNotNull { data.books[it] }

    fun search() {
        subject = ""
        load()
    }

    /** Повторяет последний запрос, в том числе поиск по жанру. */
    fun retry() = load()

    fun searchSubject(value: String) {
        _title.value = ""
        _author.value = ""
        subject = value
        load()
    }

    fun clearSearch() {
        searchJob?.cancel()
        lastQuery = ""
        subject = ""
        _title.value = ""
        _author.value = ""
        _searchState.value = SearchState.Idle
    }

    private fun load() {
        searchJob?.cancel() // старый запрос больше не нужен
        if (_title.value.isBlank() && _author.value.isBlank() && subject.isEmpty()) {
            _searchState.value = SearchState.Idle
            return
        }
        val user = _user.value ?: return
        val title = _title.value
        val author = _author.value
        val genre = subject
        lastQuery = "$title|$author|$genre"
        searchJob = viewModelScope.launch {
            // При смене сети отменяем незавершённый запрос и повторяем только текущий.
            online.collectLatest { connected ->
                if (title != _title.value || author != _author.value || genre != subject) return@collectLatest
                _searchState.value = SearchState.Loading
                _searchState.value = try {
                    val result = storage.searchBooks(user, title, author, genre, connected)
                    val books = result.books
                    _found.update { old ->
                        old + books.associate { book ->
                            book.id to book.copy(description = book.description ?: old[book.id]?.description)
                        }
                    }
                    if (books.isEmpty()) SearchState.Empty else SearchState.Success(books, result.offline)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: IOException) {
                    SearchState.Error("Интернет байланысы жоқ")
                } catch (e: HttpException) {
                    SearchState.Error("Сервер жауап бермейді (код ${e.code()})")
                } catch (e: Exception) {
                    SearchState.Error("Сервер жауабы оқылмады")
                }
            }
        }
    }

    // Книги, описание которых загрузить не получилось
    private val _failed = MutableStateFlow<Set<String>>(emptySet())
    val failed: StateFlow<Set<String>> = _failed.asStateFlow()

    suspend fun loadDescription(id: String, connected: Boolean) {
        val book = book(id) ?: return
        if (book.description != null || !id.startsWith("OL")) return
        _failed.update { it - id }
        val owner = _user.value ?: return
        val text = try {
            storage.description(id, connected) ?: "Сипаттама әзірге жоқ"
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (_user.value == owner) _failed.update { it + id }
            return
        }
        if (_user.value != owner) return
        _found.update { it + (id to book.copy(description = text)) }
        change { data ->
            val current = data.books[id] ?: return@change data
            data.copy(books = data.books + (id to current.copy(description = text)))
        }
    }

    /** Добавляет свою книгу. Если файл не PDF, EPUB или TXT, ничего не сохраняет и вызывает onError. */
    fun addOwnBook(
        title: String, author: String, description: String, cover: Uri?, file: Uri?,
        onError: () -> Unit, onDone: (String) -> Unit,
    ) {
        val owner = _user.value ?: return
        viewModelScope.launch {
            val saved = file?.let { withContext(Dispatchers.IO) { storage.copyBookFile(it) } }
            if (saved == null) {
                onError()
                return@launch
            }
            val path = cover?.let { withContext(Dispatchers.IO) { storage.copyCover(it) } }
            val book = Book(
                id = "my-${System.currentTimeMillis()}",
                title = title.trim(),
                author = author.trim().ifEmpty { "Авторы белгісіз" },
                year = 0,
                pages = 0,
                coverUrl = path,
                description = description.trim().ifEmpty { null },
                filePath = saved.first,
                fileName = saved.second,
            )
            storage.saveToShelf(owner, book, Shelf.READING)
            if (_user.value != owner) return@launch
            _found.update { it + (book.id to book) }
            onDone(book.id)
        }
    }

    /** Прикрепляет файл к книге и ставит её на полку «Читаю», если она ещё нигде не стоит. */
    fun attachFile(id: String, uri: Uri, onError: () -> Unit) {
        val owner = _user.value ?: return
        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) { storage.copyBookFile(uri) }
            if (_user.value != owner) return@launch
            val book = book(id)
            if (saved == null || book == null) {
                onError()
                return@launch
            }
            val updated = book.copy(filePath = saved.first, fileName = saved.second, pages = 0)
            change {
                val withBook = it.copy(books = it.books + (id to updated), pagesRead = it.pagesRead - id)
                if (id in withBook.shelves) withBook else Rules.moveToShelf(withBook, id, Shelf.READING)
            }
        }
    }

    /** Запоминает, на какой странице остановились. */
    fun savePosition(id: String, page: Int, total: Int) {
        val book = book(id) ?: return
        change {
            it.copy(books = it.books + (id to book.copy(pages = total)), pagesRead = it.pagesRead + (id to page))
        }
    }

    /** Открыли книгу читать: она попадает на полку «Читаю», если ещё нигде не стоит. */
    fun startReading(id: String) {
        if (id !in _data.value.shelves) moveToShelf(id, Shelf.READING)
    }

    fun toggleFavorite(id: String) {
        val book = book(id) ?: return
        change { Rules.toggleFavorite(it, book) }
    }

    fun moveToShelf(id: String, shelf: Shelf) {
        val book = book(id) ?: return
        val name = _user.value ?: return
        viewModelScope.launch { storage.saveToShelf(name, book, shelf) }
    }

    fun remove(id: String) {
        val name = _user.value ?: return
        viewModelScope.launch { storage.delete(name, id) }
    }
    fun setPages(id: String, pages: Int) = change { it.copy(pagesRead = it.pagesRead + (id to pages)) }
    fun buy(item: Decoration) = change { Rules.buy(it, item) }
    fun togglePlaced(id: String) = change { Rules.togglePlaced(it, id) }
    fun join(id: String) {
        val book = book(id) ?: return
        change { it.copy(books = it.books + (id to book), joinedChats = it.joinedChats + id) }
    }
    fun send(id: String, text: String) = change { Rules.send(it, id, text) }
    fun updateProfile(name: String, bio: String) = change {
        it.copy(displayName = name.trim().take(30).ifEmpty { null }, bio = bio.trim().take(150).ifEmpty { null })
    }

    fun setAvatar(uri: Uri) {
        val owner = _user.value ?: return
        viewModelScope.launch {
            val path = withContext(Dispatchers.IO) { storage.copyCover(uri) } ?: return@launch
            if (_user.value != owner) return@launch
            change { it.copy(avatarPath = path) }
        }
    }

    fun saveReview(id: String, rating: Int, text: String, recommend: Boolean) {
        val book = book(id) ?: return
        change { Rules.saveReview(it, book, Review(rating.coerceIn(1, 5), text.trim().take(1000), recommend)) }
    }

    fun deleteReview(id: String) = change { it.copy(reviews = it.reviews.orEmpty() - id) }

    fun setReminder(on: Boolean, hour: Int, minute: Int) {
        val name = _user.value ?: return
        val settings = _data.value.copy(reminderOn = on, reminderHour = hour, reminderMinute = minute)
        viewModelScope.launch {
            storage.update(name) { it.copy(reminderOn = on, reminderHour = hour, reminderMinute = minute) }
            if (_user.value == name) Reminders.apply(getApplication(), settings)
        }
    }

    fun testReminder() = Reminders.test(getApplication())

    /** Вызывать после ответа API с логином, для которого был начат запрос. */
    fun cacheProfiles(owner: String, people: List<Person>) {
        if (owner != _user.value) return
        viewModelScope.launch { storage.saveProfiles(owner, people) }
    }

    /** Бір батырма: заявка жібереді, келгенін қабылдайды, ал жіберілген заявканы немесе досты өшіреді. */
    fun toggleFriend(id: String) = when (relations.value[id] ?: Relation.NONE) {
        Relation.NONE -> friendAction(id, { user -> send(user, id) }) { storage.update(it) { data -> Friendship.add(data, id) } }
        Relation.RECEIVED -> friendAction(id, { user -> accept(user, id) }) { storage.update(it) { data -> Friendship.add(data, id) } }
        Relation.SENT, Relation.FRIEND -> removeFriend(id)
    }

    /** Заявканы қабылдамау, қайтарып алу немесе достардан өшіру: екі жақтан да өшеді. */
    fun removeFriend(id: String) = friendAction(id, { user -> remove(user, id) }) { user ->
        storage.update(user) { Friendship.remove(it, id) }
        storage.update(id) { Friendship.remove(it, user) }
    }

    private fun friendAction(
        id: String,
        remote: suspend FriendsRepository.(String) -> FriendsResponse,
        local: suspend (String) -> Unit,
    ) {
        val user = _user.value ?: return
        if (id == user) return
        viewModelScope.launch {
            if (server == null) local(user) else askServer(user) { showFriends(user, server.remote(user)) }
        }
    }

    /** Жаңа заявкаларды серверден алады. Сервер жоқ болса, Room өзгерісті өзі жібереді. */
    suspend fun refreshFriends() {
        val user = _user.value ?: return
        val server = server ?: return
        askServer(user) { showFriends(user, server.refresh(user, _data.value)) }
    }

    suspend fun searchPeople(query: String) {
        val user = _user.value ?: return
        val server = server ?: return
        _foundPeople.value = null
        if (query.trim().length < 2) return
        askServer(user) {
            val people = server.search(user, query)
            storage.saveProfiles(user, people)
            if (_user.value == user) _foundPeople.value = people
        }
    }

    private suspend fun showFriends(user: String, list: FriendsResponse) {
        storage.saveProfiles(user, list.people())
        if (_user.value == user) _serverFriends.value = list.relations()
    }

    private suspend fun askServer(user: String, action: suspend () -> Unit) {
        val error = try {
            action()
            null
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            "Достар серверімен байланыс жоқ"
        } catch (e: HttpException) {
            if (e.code() == 409) "Бұл никнейм немесе нөмір серверде бос емес" else "Сервер жауап бермейді (код ${e.code()})"
        } catch (e: Exception) {
            "Сервер жауабы оқылмады"
        }
        if (_user.value == user) _friendsError.value = error
    }

    /** Чужую книгу можно посмотреть, но без чужого файла. */
    fun peek(book: Book) {
        if (book(book.id) == null) _found.update { it + (book.id to book.copy(filePath = null, fileName = null)) }
    }

    fun setShelfColor(index: Int) {
        change { it.copy(shelfColor = index.coerceIn(0, 5)) }
    }

    fun addSticker(uri: Uri) {
        val owner = _user.value ?: return
        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) { storage.copySticker(uri) } ?: return@launch
            if (_user.value != owner) return@launch
            change { it.copy(stickerPaths = it.stickerPaths.orEmpty() + saved) }
        }
    }

    fun removeSticker(path: String) {
        change { it.copy(stickerPaths = it.stickerPaths.orEmpty() - path) }
    }
}
