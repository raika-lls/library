package kz.team.bookdiary.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kz.team.bookdiary.data.BookRepository
import kz.team.bookdiary.data.UserRepository
import kz.team.bookdiary.model.Book
import retrofit2.HttpException
import java.io.IOException
import java.net.SocketTimeoutException

/** Состояние экрана поиска (лекции 3, 10, 12). */
sealed interface SearchState {
    data object Idle : SearchState
    data object Loading : SearchState
    data object Empty : SearchState
    data class Success(val books: List<Book>) : SearchState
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
        users.user.drop(1).onEach {
            clearSearch()
            books.clear()
        }.launchIn(viewModelScope)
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
            _searchState.value = try {
                val found = books.search(_title.value, _author.value, subject)
                if (found.isEmpty()) SearchState.Empty else SearchState.Success(found)
            } catch (e: TimeoutCancellationException) {
                TIMEOUT // это подтип CancellationException, поэтому ловим его раньше
            } catch (e: CancellationException) {
                throw e // отмену корутины нельзя проглатывать
            } catch (e: SocketTimeoutException) {
                TIMEOUT // подтип IOException, поэтому тоже раньше
            } catch (e: IOException) {
                SearchState.Error("Нет соединения с интернетом")
            } catch (e: HttpException) {
                SearchState.Error("Сервер не отвечает (код ${e.code()})")
            } catch (e: Exception) {
                SearchState.Error("Не удалось прочитать ответ сервера")
            }
        }
    }

    private companion object {
        val TIMEOUT = SearchState.Error("Сервер слишком долго не отвечает")
    }
}
