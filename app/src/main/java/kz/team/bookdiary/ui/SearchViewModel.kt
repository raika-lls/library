package kz.team.bookdiary.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kz.team.bookdiary.data.ApiResult
import kz.team.bookdiary.data.BookRepository
import kz.team.bookdiary.data.NetworkError
import kz.team.bookdiary.data.UserRepository
import kz.team.bookdiary.model.Book

/** Состояние экрана поиска (лекции 3, 10, 12). */
sealed interface SearchState {
    data object Idle : SearchState
    data object Loading : SearchState
    data object Empty : SearchState
    /** [warning] не null, если сети нет и показаны сохранённые книги. */
    data class Success(val books: List<Book>, val warning: String? = null) : SearchState
    data class Error(val message: String) : SearchState
}

/** Поиск книг: запускается сам, когда пользователь перестал печатать. */
@OptIn(FlowPreview::class)
class SearchViewModel(private val books: BookRepository, users: UserRepository) : ViewModel() {
    private var searchJob: Job? = null
    private var subject = ""
    private var lastQuery = ""

    private val _searchState = MutableStateFlow<SearchState>(SearchState.Idle)
    val searchState: StateFlow<SearchState> = _searchState.asStateFlow()

    private val _title = MutableStateFlow("")
    val title: StateFlow<String> = _title.asStateFlow()

    private val _author = MutableStateFlow("")
    val author: StateFlow<String> = _author.asStateFlow()

    init {
        combine(_title, _author) { title, author -> title to author }
            .drop(1)
            .debounce(700)
            .distinctUntilChanged()
            .onEach { (title, author) ->
                if ((title.isNotBlank() || author.isNotBlank()) && "$title|$author|" != lastQuery) search()
            }
            .launchIn(viewModelScope)

        // Другой пользователь не должен видеть чужой поиск
        users.user.drop(1).onEach { clearSearch() }.launchIn(viewModelScope)
    }

    fun onTitleChange(value: String) { _title.value = value }
    fun onAuthorChange(value: String) { _author.value = value }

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
            _searchState.value = when (val answer = books.search(_title.value, _author.value, subject)) {
                is ApiResult.Failed -> SearchState.Error(answer.error.text())
                is ApiResult.Ok -> {
                    val (found, problem) = answer.value
                    if (found.isEmpty()) SearchState.Empty
                    else SearchState.Success(found, problem?.let { "${it.text()}. Показаны сохранённые книги" })
                }
            }
        }
    }
}

/** Текст ошибки для пользователя. when без else: новый вид ошибки не забудем подписать. */
fun NetworkError.text(): String = when (this) {
    NetworkError.NoInternet -> "Нет соединения с интернетом"
    NetworkError.Timeout -> "Сервер слишком долго не отвечает"
    NetworkError.TooManyRequests -> "Слишком много запросов, подождите минуту"
    is NetworkError.Server -> "Сервер не отвечает (код $code)"
    NetworkError.BadAnswer -> "Не удалось прочитать ответ сервера"
}
