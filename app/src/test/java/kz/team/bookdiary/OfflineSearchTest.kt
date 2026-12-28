package kz.team.bookdiary

import android.net.Uri
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kz.team.bookdiary.data.AppStorage
import kz.team.bookdiary.data.BookCache
import kz.team.bookdiary.data.LibraryRepository
import kz.team.bookdiary.data.SavedSearch
import kz.team.bookdiary.model.AppData
import kz.team.bookdiary.model.Book
import kz.team.bookdiary.model.BookSource
import kz.team.bookdiary.model.Person
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException

private class MemoryStorage(private val data: AppData) : AppStorage {
    override val user = "aisha"
    override suspend fun prepare() = Unit
    override fun observe(name: String) = flowOf(data)
    override fun profiles(owner: String) = flowOf(emptyMap<String, AppData>())
    override suspend fun saveProfiles(owner: String, people: List<Person>) = Unit
    override suspend fun update(name: String, change: (AppData) -> AppData) = Unit
    override suspend fun register(name: String, password: String): String? = null
    override suspend fun login(name: String, password: String): String? = null
    override fun logout() = Unit
    override fun copyBookFile(uri: Uri): Pair<String, String>? = null
    override fun copyCover(uri: Uri): String? = null
    override fun copySticker(uri: Uri): String? = null
}

private class MemoryCache : BookCache {
    val saved = linkedMapOf<String, SavedSearch>()
    override suspend fun latest(prefix: String) = saved.entries.lastOrNull { it.key.startsWith(prefix) }?.value
    override suspend fun find(query: String) = saved[query]
    override suspend fun save(query: String, books: List<Book>) { saved[query] = SavedSearch(books, 1000) }
    override suspend fun description(id: String): String? = null
    override suspend fun saveDescription(id: String, text: String) = Unit
    override suspend fun all() = saved.values.flatMap { it.books }
    override suspend fun deleteOlderThan(days: Int) = 0
}

/** Интернет жоқ кездегі іздеу. Телефон да, желі де керек емес. */
class OfflineSearchTest {
    private val dune = Book("OL1W", "Dune", "Frank Herbert", 1965, 600)
    private val own = Book("my-1", "Менің кітабым", "Мен", 0, 0)
    private var calls = 0
    private val source = object : BookSource {
        override suspend fun search(title: String, author: String, subject: String): List<Book> {
            calls++
            return listOf(dune)
        }
        override suspend fun description(bookId: String): String? = null
    }
    private val repository = LibraryRepository(MemoryStorage(AppData(books = mapOf(own.id to own))), MemoryCache(), source)

    private suspend fun offline(title: String = "", author: String = "", subject: String = "") =
        repository.searchBooks("aisha", title, author, subject, online = false)

    @Test fun catalogOwnBooksAndGenresWorkFromFirstLaunch() = runBlocking {
        assertEquals("std-abai-way", offline("абай жолы").books.single().id)
        assertEquals(listOf(own), offline("менің кітабым").books)
        assertTrue(offline(subject = "classics").books.isNotEmpty())
        assertTrue(offline("абай").offline)
        assertEquals(0, calls)
    }

    @Test fun savedGenresAreUsedOffline() = runBlocking {
        repository.saveGenres(now = 2000, pauseMs = 0)
        repository.saveGenres(now = 3000, pauseMs = 0)
        assertEquals(6, calls)
        assertEquals(listOf(dune), offline(subject = "detective").books)
        assertEquals(listOf(dune), offline("dune", "herbert").books)
        assertNull("жанрлар соңғы іздеу болып көрінбейді", repository.lastSearch("aisha"))
    }

    @Test fun errorAppearsOnlyWhenPhoneHasNothing() = runBlocking {
        assertTrue(runCatching { offline("zzqxv") }.exceptionOrNull() is IOException)
        repository.searchBooks("aisha", "Dune", "", "", online = true)
        assertEquals(listOf(dune), offline("zzqxv").books)
    }
}
