package kz.team.bookdiary.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kz.team.bookdiary.model.Book
import kz.team.bookdiary.model.BookSource

/** Найденные книги. Если сеть не ответила, [problem] говорит почему, а книги взяты из базы. */
data class FoundBooks(val books: List<Book>, val problem: NetworkError? = null)

/** Книги из интернета. ViewModel знает только этот интерфейс, поэтому в тестах сеть не нужна. */
interface BookRepository {
    /** Все известные найденные книги: id → книга. */
    val found: StateFlow<Map<String, Book>>

    suspend fun search(title: String, author: String, subject: String): ApiResult<FoundBooks>
    suspend fun description(id: String): ApiResult<String>
}

/** Сначала сеть, её ответ сохраняется в Room; если сети нет, берётся сохранённый ответ (лекция 13). */
class OfflineBookRepository(
    private val source: BookSource,
    private val cache: BookCache,
) : BookRepository {
    private val _found = MutableStateFlow<Map<String, Book>>(emptyMap())
    override val found: StateFlow<Map<String, Book>> = _found.asStateFlow()

    /** При запуске поднимает сохранённые книги: карточка откроется и после закрытия приложения. */
    suspend fun restore() {
        val saved = cache.all().associateBy { it.id }
        _found.update { saved + it }
    }

    override suspend fun search(title: String, author: String, subject: String): ApiResult<FoundBooks> {
        val query = listOf(title, author, subject).joinToString("|") { it.trim().lowercase() }
        return when (val answer = safeApiCall(TIMEOUT_MS) { source.search(title, author, subject) }) {
            is ApiResult.Ok -> {
                val books = answer.value
                if (books.isNotEmpty()) cache.save(query, books)
                remember(books)
                ApiResult.Ok(FoundBooks(books))
            }
            is ApiResult.Failed -> {
                val saved = cache.find(query) ?: return answer
                remember(saved.books)
                ApiResult.Ok(FoundBooks(saved.books, answer.error))
            }
        }
    }

    override suspend fun description(id: String): ApiResult<String> {
        val answer = safeApiCall(TIMEOUT_MS) { source.description(id) ?: "Описания пока нет" }
        if (answer is ApiResult.Ok) {
            cache.saveDescription(id, answer.value)
            _found.update { old -> old[id]?.let { old + (id to it.copy(description = answer.value)) } ?: old }
        }
        return answer
    }

    private fun remember(books: List<Book>) = _found.update { old ->
        old + books.associate { it.id to it.copy(description = it.description ?: old[it.id]?.description) }
    }

    companion object {
        const val TIMEOUT_MS = 25_000L
    }
}
