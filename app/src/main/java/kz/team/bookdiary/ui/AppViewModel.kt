package kz.team.bookdiary.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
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
class AppViewModel : ViewModel() {
    private val source: BookSource = DemoBookSource()
    private var searchJob: Job? = null

    // Изменяемый поток закрыт (private), наружу отдаётся только StateFlow
    private val _data = MutableStateFlow(AppData(chats = demoChats()))
    val data: StateFlow<AppData> = _data.asStateFlow()

    private val _searchState = MutableStateFlow<SearchState>(SearchState.Idle)
    val searchState: StateFlow<SearchState> = _searchState.asStateFlow()

    private val _title = MutableStateFlow("")
    val title: StateFlow<String> = _title.asStateFlow()

    private val _author = MutableStateFlow("")
    val author: StateFlow<String> = _author.asStateFlow()

    init {
        // Поиск запускается сам, когда пользователь перестал печатать
        combine(_title, _author) { title, author -> title to author }
            .debounce(500)
            .distinctUntilChanged()
            .onEach { search() }
            .launchIn(viewModelScope)
    }

    fun onTitleChange(value: String) { _title.value = value }
    fun onAuthorChange(value: String) { _author.value = value }

    fun book(id: String): Book? = DemoBookSource.books.find { it.id == id }

    fun booksOn(data: AppData, shelf: Shelf): List<Book> =
        DemoBookSource.books.filter { data.shelves[it.id] == shelf }

    fun search() {
        searchJob?.cancel() // старый запрос больше не нужен
        if (_title.value.isBlank() && _author.value.isBlank()) {
            _searchState.value = SearchState.Idle
            return
        }
        searchJob = viewModelScope.launch {
            _searchState.value = SearchState.Loading
            _searchState.value = try {
                val found = source.search(_title.value, _author.value)
                if (found.isEmpty()) SearchState.Empty else SearchState.Success(found)
            } catch (e: CancellationException) {
                throw e // отмену корутины нельзя проглатывать
            } catch (e: Exception) {
                SearchState.Error(e.message ?: "Неизвестная ошибка")
            }
        }
    }

    fun moveToShelf(id: String, shelf: Shelf) = _data.update { Rules.moveToShelf(it, id, shelf) }
    fun remove(id: String) = _data.update { Rules.remove(it, id) }
    fun setPages(id: String, pages: Int) = _data.update { it.copy(pagesRead = it.pagesRead + (id to pages)) }
    fun buy(item: Decoration) = _data.update { Rules.buy(it, item) }
    fun togglePlaced(id: String) = _data.update { Rules.togglePlaced(it, id) }
    fun join(id: String) = _data.update { it.copy(joinedChats = it.joinedChats + id) }
    fun send(id: String, text: String) = _data.update { Rules.send(it, id, text) }

    private fun demoChats() = DemoBookSource.books.associate {
        it.id to listOf(Message("Айгерим (пример)", "Кто уже читает «${it.title}»?", false))
    }
}
