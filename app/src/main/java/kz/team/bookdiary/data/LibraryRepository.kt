package kz.team.bookdiary.data

import com.google.gson.Gson
import kotlinx.coroutines.flow.map
import kz.team.bookdiary.model.AppData
import kz.team.bookdiary.model.Book
import kz.team.bookdiary.model.BookSource
import kz.team.bookdiary.model.Rules
import kz.team.bookdiary.model.Shelf
import retrofit2.HttpException
import java.io.IOException

data class SearchResult(val books: List<Book>, val offline: Boolean)

class LibraryRepository(
    private val storage: AppStorage,
    private val cache: BookCache,
    private val source: BookSource,
) : AppStorage by storage {
    fun getShelf(user: String, shelf: Shelf) = observe(user).map { data ->
        data?.shelves?.filterValues { it == shelf }?.keys?.mapNotNull { data.books[it] }.orEmpty()
    }

    suspend fun saveToShelf(user: String, book: Book, shelf: Shelf) = update(user) {
        Rules.moveToShelf(it.copy(books = it.books + (book.id to book)), book.id, shelf)
    }

    suspend fun delete(user: String, id: String) = update(user) { Rules.remove(it, id) }

    // Длина исключает пересечение имён с разделителями внутри логина.
    private fun prefix(user: String) = "${user.length}:$user:"

    suspend fun lastSearch(user: String) = cache.latest(prefix(user))

    suspend fun searchBooks(user: String, title: String, author: String, subject: String, online: Boolean = true): SearchResult {
        val key = prefix(user) + Gson().toJson(listOf(title.trim(), author.trim(), subject))
        suspend fun saved() = (cache.find(key) ?: lastSearch(user))?.let {
            SearchResult(it.books, offline = true)
        }
        if (!online) return saved() ?: throw IOException("Offline")
        val books = try {
            source.search(title, author, subject).distinctBy { it.id }
        } catch (error: Exception) {
            if (error !is IOException && error !is HttpException) throw error
            return saved() ?: throw error
        }
        if (books.isNotEmpty()) cache.save(key, books)
        return SearchResult(books, offline = false)
    }

    suspend fun description(id: String, online: Boolean): String? {
        cache.description(id)?.let { return it }
        if (!online) throw IOException("Offline")
        return source.description(id)?.also { cache.saveDescription(id, it) }
    }
}
