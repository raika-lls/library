package kz.team.bookdiary.data

import com.google.gson.Gson
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kz.team.bookdiary.model.AppData
import kz.team.bookdiary.model.Book
import kz.team.bookdiary.model.BookSource
import kz.team.bookdiary.model.Catalog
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
        // Желі жоқта: дәл осы іздеу → телефондағы сәйкес кітаптар → соңғы іздеу
        suspend fun saved(): SearchResult? {
            val books = cache.find(key)?.books
                ?: onPhone(user, title, author, subject).ifEmpty { null }
                ?: lastSearch(user)?.books
            return books?.let { SearchResult(it, offline = true) }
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

    /** Қосымша каталогы, пайдаланушының өз кітаптары және алдын ала сақталған жанрлар ішінен іздейді. */
    private suspend fun onPhone(user: String, title: String, author: String, subject: String): List<Book> {
        val own = observe(user).first()?.books?.values.orEmpty()
        if (subject.isNotEmpty()) {
            return cache.find(genreKey(subject))?.books
                ?: (own + Catalog.books).filter { it.genre in genres[subject].orEmpty() }.distinctBy { it.id }
        }
        val t = title.trim()
        val a = author.trim()
        if (t.isEmpty() && a.isEmpty()) return emptyList()
        val saved = genres.keys.flatMap { cache.find(genreKey(it))?.books.orEmpty() }
        return (own + Catalog.books + saved).distinctBy { it.id }
            .filter { it.title.contains(t, ignoreCase = true) && it.author.contains(a, ignoreCase = true) }
    }

    /** Интернет бар кезде жанрларды алдын ала сақтайды: кейін желі өшсе де, жанр батырмалары жұмыс істейді. */
    suspend fun saveGenres(now: Long = System.currentTimeMillis(), pauseMs: Long = 1000) {
        for (subject in genres.keys) {
            val savedAt = cache.find(genreKey(subject))?.savedAt
            if (savedAt != null && now - savedAt < WEEK_MS) continue
            val books = try {
                source.search("", "", subject)
            } catch (error: Exception) {
                if (error !is IOException && error !is HttpException) throw error
                return // желі нашар: келесі қосылғанда жалғасады
            }
            if (books.isNotEmpty()) cache.save(genreKey(subject), books)
            delay(pauseMs) // серверге бірден көп сұраныс жібермейміз
        }
    }

    private companion object {
        const val WEEK_MS = 7 * 24 * 60 * 60 * 1000L

        // Логин кілті саннан басталады, сондықтан жанр кілтімен шатаспайды
        fun genreKey(subject: String) = "genre:$subject"

        /** OpenLibrary жанры → қосымша каталогындағы жанрлар. */
        val genres = mapOf(
            "fantasy" to setOf("Фэнтези"),
            "romance" to setOf("Романдар", "Роман", "Махаббат романы"),
            "detective" to setOf("Детектив"),
            "science fiction" to setOf("Фантастика"),
            "classics" to setOf("Классика", "Қазақ әдебиеті"),
            "children" to setOf("Балаларға", "Балалар әдебиеті"),
        )
    }

    suspend fun description(id: String, online: Boolean): String? {
        cache.description(id)?.let { return it }
        if (!online) throw IOException("Offline")
        return source.description(id)?.also { cache.saveDescription(id, it) }
    }
}
