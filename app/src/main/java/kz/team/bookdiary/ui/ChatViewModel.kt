package kz.team.bookdiary.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kz.team.bookdiary.data.BookRepository
import kz.team.bookdiary.data.UserRepository
import kz.team.bookdiary.model.AppData
import kz.team.bookdiary.model.Book
import kz.team.bookdiary.model.Message
import kz.team.bookdiary.model.Rules
import kz.team.bookdiary.model.book

data class ChatState(
    val title: String = "",
    val messages: List<Message> = emptyList(),
    val joined: Boolean = false,
)

/** Группа одной книги. Номер книги приходит из маршрута chat/{id} через SavedStateHandle. */
class ChatViewModel(
    savedState: SavedStateHandle,
    private val users: UserRepository,
    private val books: BookRepository,
) : ViewModel() {
    private val bookId: String = savedState["id"] ?: ""

    /** Один StateFlow на весь экран: собирается из данных пользователя и найденных книг. */
    val state: StateFlow<ChatState> = combine(users.data, books.found, ::chatState)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), chatState(users.data.value, books.found.value))

    private fun chatState(data: AppData, found: Map<String, Book>) = ChatState(
        title = data.book(bookId, found)?.title.orEmpty(),
        messages = data.chats[bookId].orEmpty(),
        joined = bookId in data.joinedChats,
    )

    fun join() {
        val book = users.data.value.book(bookId, books.found.value) ?: return
        users.update { it.copy(books = it.books + (bookId to book), joinedChats = it.joinedChats + bookId) }
    }

    fun send(text: String) = users.update { Rules.send(it, bookId, text) }
}
