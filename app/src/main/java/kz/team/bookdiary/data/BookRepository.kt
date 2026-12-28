package kz.team.bookdiary.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withTimeout
import kz.team.bookdiary.model.Book
import kz.team.bookdiary.model.BookSource

/** Книги из интернета. ViewModel знает только этот интерфейс, поэтому в тестах сеть не нужна. */
interface BookRepository {
    /** Книги, найденные в этом запуске: id → книга. */
    val found: StateFlow<Map<String, Book>>

    suspend fun search(title: String, author: String, subject: String): List<Book>
    suspend fun description(id: String): String
    fun clear()
}

class OnlineBookRepository(private val source: BookSource) : BookRepository {
    private val _found = MutableStateFlow<Map<String, Book>>(emptyMap())
    override val found: StateFlow<Map<String, Book>> = _found.asStateFlow()

    // У OkHttp есть таймауты на соединение и чтение, withTimeout ограничивает запрос целиком (лекция 10)
    override suspend fun search(title: String, author: String, subject: String): List<Book> {
        val books = withTimeout(TIMEOUT_MS) { source.search(title, author, subject) }
        _found.update { old -> old + books.associateBy { it.id } }
        return books
    }

    override suspend fun description(id: String): String {
        val text = withTimeout(TIMEOUT_MS) { source.description(id) } ?: "Описания пока нет"
        _found.update { old -> old[id]?.let { old + (id to it.copy(description = text)) } ?: old }
        return text
    }

    override fun clear() { _found.value = emptyMap() }

    companion object {
        const val TIMEOUT_MS = 25_000L
    }
}
