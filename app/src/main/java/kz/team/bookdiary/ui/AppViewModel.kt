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
import kz.team.bookdiary.data.Storage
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
    data class Success(val books: List<Book>) : SearchState
    data class Error(val message: String) : SearchState
}

/** MVVM: экран только показывает состояние, изменяет его ViewModel. */
@OptIn(FlowPreview::class)
class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val source: BookSource = OpenLibrarySource()
    private val storage = Storage(app)
    private var searchJob: Job? = null
    private var subject = ""
    private var lastQuery = ""

    // Изменяемый поток закрыт (private), наружу отдаётся только StateFlow
    private val _data = MutableStateFlow(storage.load())
    val data: StateFlow<AppData> = _data.asStateFlow()

    private val _user = MutableStateFlow(storage.user)
    val user: StateFlow<String?> = _user.asStateFlow()

    private val _authError = MutableStateFlow<String?>(null)
    val authError: StateFlow<String?> = _authError.asStateFlow()

    private val _authBusy = MutableStateFlow(false)
    val authBusy: StateFlow<Boolean> = _authBusy.asStateFlow()

    fun register(name: String, password: String, repeat: String) =
        enter(Auth.checkRegistration(name, password, repeat)) { storage.register(name, password) }

    fun login(name: String, password: String) =
        enter(Auth.checkLogin(name, password)) { storage.login(name, password) }

    fun clearAuthError() { _authError.value = null }

    private fun enter(invalid: String?, action: () -> String?) {
        _authError.value = invalid
        if (invalid != null || _authBusy.value) return
        _authBusy.value = true
        viewModelScope.launch {
            // Хеширование пароля идёт не на главном потоке
            val error = withContext(Dispatchers.Default) { action() }
            _authError.value = error
            if (error == null) {
                _data.value = storage.load()
                _user.value = storage.user
                Reminders.apply(getApplication(), _data.value)
            }
            _authBusy.value = false
        }
    }

    fun logout() {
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

    init {
        // Любое изменение сразу сохраняется
        _data.drop(1).onEach { storage.save(it) }.launchIn(viewModelScope)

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
        lastQuery = "${_title.value}|${_author.value}|$subject"
        searchJob = viewModelScope.launch {
            _searchState.value = SearchState.Loading
            _searchState.value = try {
                val books = source.search(_title.value, _author.value, subject)
                _found.update { old -> old + books.associateBy { it.id } }
                if (books.isEmpty()) SearchState.Empty else SearchState.Success(books)
            } catch (e: CancellationException) {
                throw e // отмену корутины нельзя проглатывать
            } catch (e: IOException) {
                SearchState.Error("Интернет байланысы жоқ")
            } catch (e: HttpException) {
                SearchState.Error("Сервер жауап бермейді (код ${e.code()})")
            } catch (e: Exception) {
                SearchState.Error("Сервер жауабы оқылмады")
            }
        }
    }

    // Книги, описание которых загрузить не получилось
    private val _failed = MutableStateFlow<Set<String>>(emptySet())
    val failed: StateFlow<Set<String>> = _failed.asStateFlow()

    fun loadDescription(id: String) {
        val book = book(id) ?: return
        if (book.description != null || !id.startsWith("OL")) return
        _failed.update { it - id }
        viewModelScope.launch {
            val text = try {
                source.description(id) ?: "Сипаттама әзірге жоқ"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _failed.update { it + id }
                return@launch
            }
            val updated = book.copy(description = text)
            _found.update { it + (id to updated) }
            _data.update { if (id in it.books) it.copy(books = it.books + (id to updated)) else it }
        }
    }

    fun addOwnBook(title: String, author: String, description: String, cover: Uri?, file: Uri?, onDone: (String) -> Unit) {
        viewModelScope.launch {
            val path = cover?.let { withContext(Dispatchers.IO) { storage.copyCover(it) } }
            val saved = file?.let { withContext(Dispatchers.IO) { storage.copyBookFile(it) } }
            val book = Book(
                id = "my-${System.currentTimeMillis()}",
                title = title.trim(),
                author = author.trim().ifEmpty { "Авторы белгісіз" },
                year = 0,
                pages = 0,
                coverUrl = path,
                description = description.trim().ifEmpty { null },
                filePath = saved?.first,
                fileName = saved?.second,
            )
            _data.update { Rules.moveToShelf(it.copy(books = it.books + (book.id to book)), book.id, Shelf.READING) }
            onDone(book.id)
        }
    }

    /** Прикрепляет файл к книге и ставит её на полку «Читаю», если она ещё нигде не стоит. */
    fun attachFile(id: String, uri: Uri, onError: () -> Unit) {
        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) { storage.copyBookFile(uri) }
            val book = book(id)
            if (saved == null || book == null) {
                onError()
                return@launch
            }
            val updated = book.copy(filePath = saved.first, fileName = saved.second, pages = 0)
            _data.update {
                val withBook = it.copy(books = it.books + (id to updated), pagesRead = it.pagesRead - id)
                if (id in withBook.shelves) withBook else Rules.moveToShelf(withBook, id, Shelf.READING)
            }
        }
    }

    /** Запоминает, на какой странице остановились. */
    fun savePosition(id: String, page: Int, total: Int) {
        val book = book(id) ?: return
        _data.update {
            it.copy(books = it.books + (id to book.copy(pages = total)), pagesRead = it.pagesRead + (id to page))
        }
    }

    /** Открыли книгу читать: она попадает на полку «Читаю», если ещё нигде не стоит. */
    fun startReading(id: String) {
        if (id !in _data.value.shelves) moveToShelf(id, Shelf.READING)
    }

    fun toggleFavorite(id: String) {
        val book = book(id) ?: return
        _data.update { Rules.toggleFavorite(it, book) }
    }

    fun moveToShelf(id: String, shelf: Shelf) {
        val book = book(id) ?: return
        _data.update { Rules.moveToShelf(it.copy(books = it.books + (id to book)), id, shelf) }
    }

    fun remove(id: String) = _data.update { Rules.remove(it, id) }
    fun setPages(id: String, pages: Int) = _data.update { it.copy(pagesRead = it.pagesRead + (id to pages)) }
    fun buy(item: Decoration) = _data.update { Rules.buy(it, item) }
    fun togglePlaced(id: String) = _data.update { Rules.togglePlaced(it, id) }
    fun join(id: String) {
        val book = book(id) ?: return
        _data.update { it.copy(books = it.books + (id to book), joinedChats = it.joinedChats + id) }
    }
    fun send(id: String, text: String) = _data.update { Rules.send(it, id, text) }
    fun updateProfile(name: String, bio: String) = _data.update {
        it.copy(displayName = name.trim().take(30).ifEmpty { null }, bio = bio.trim().take(150).ifEmpty { null })
    }

    fun setAvatar(uri: Uri) {
        viewModelScope.launch {
            val path = withContext(Dispatchers.IO) { storage.copyCover(uri) } ?: return@launch
            _data.update { it.copy(avatarPath = path) }
        }
    }

    fun saveReview(id: String, rating: Int, text: String, recommend: Boolean) {
        val book = book(id) ?: return
        _data.update { Rules.saveReview(it, book, Review(rating.coerceIn(1, 5), text.trim().take(1000), recommend)) }
    }

    fun deleteReview(id: String) = _data.update { it.copy(reviews = it.reviews.orEmpty() - id) }

    fun setReminder(on: Boolean, hour: Int, minute: Int) {
        _data.update { it.copy(reminderOn = on, reminderHour = hour, reminderMinute = minute) }
        // Сохраняем сразу: уведомление читает данные из хранилища
        storage.save(_data.value)
        Reminders.apply(getApplication(), _data.value)
    }

    fun testReminder() = Reminders.test(getApplication())

    /** Другие аккаунты этого телефона вместе с их полками и отзывами. */
    fun people(): List<Person> = storage.otherAccounts().map { Person(it, storage.dataOf(it)) }

    fun person(id: String) = Person(id, storage.dataOf(id))

    fun toggleFriend(id: String) = _data.update {
        val friends = it.friends.orEmpty()
        it.copy(friends = if (id in friends) friends - id else friends + id)
    }

    /** Чужую книгу можно посмотреть, но без чужого файла. */
    fun peek(book: Book) {
        if (book(book.id) == null) _found.update { it + (book.id to book.copy(filePath = null, fileName = null)) }
    }

    fun setShelfColor(index: Int) {
        _data.update { it.copy(shelfColor = index.coerceIn(0, 5)) }
    }

    fun addSticker(uri: Uri) {
        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) { storage.copySticker(uri) } ?: return@launch
            _data.update { it.copy(stickerPaths = it.stickerPaths.orEmpty() + saved) }
        }
    }

    fun removeSticker(path: String) {
        _data.update { it.copy(stickerPaths = it.stickerPaths.orEmpty() - path) }
    }
}
