package kz.team.bookdiary.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kz.team.bookdiary.model.*

sealed interface SearchState {
    data object Idle : SearchState
    data object Loading : SearchState
    data object Empty : SearchState
    data class Success(val books: List<Book>) : SearchState
    data class Error(val message: String) : SearchState
}

/** Временная ViewModel для UI. Участник 4 переведёт её на StateFlow и Repository. */
class AppViewModel : ViewModel() {
    private val source: BookSource = DemoBookSource()
    private var searchJob: Job? = null

    var data by mutableStateOf(AppData(chats = demoChats()))
        private set
    var searchState by mutableStateOf<SearchState>(SearchState.Idle)
        private set
    var title by mutableStateOf("")
    var author by mutableStateOf("")

    fun book(id: String): Book? = DemoBookSource.books.find { it.id == id }

    fun booksOn(shelf: Shelf): List<Book> =
        DemoBookSource.books.filter { data.shelves[it.id] == shelf }

    fun search() {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            searchState = SearchState.Loading
            searchState = try {
                val found = source.search(title, author)
                if (found.isEmpty()) SearchState.Empty else SearchState.Success(found)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                SearchState.Error(e.message ?: "Неизвестная ошибка")
            }
        }
    }

    fun moveToShelf(id: String, shelf: Shelf) { data = Rules.moveToShelf(data, id, shelf) }
    fun remove(id: String) { data = Rules.remove(data, id) }
    fun setPages(id: String, pages: Int) { data = data.copy(pagesRead = data.pagesRead + (id to pages)) }
    fun buy(item: Decoration) { data = Rules.buy(data, item) }
    fun togglePlaced(id: String) { data = Rules.togglePlaced(data, id) }
    fun join(id: String) { data = data.copy(joinedChats = data.joinedChats + id) }
    fun send(id: String, text: String) { data = Rules.send(data, id, text) }

    private fun demoChats() = DemoBookSource.books.associate {
        it.id to listOf(Message("Айгерим (пример)", "Кто уже читает «${it.title}»?", false))
    }
}
