package kz.team.bookdiary

import android.content.Context
import coil.annotation.ExperimentalCoilApi
import coil.disk.DiskCache
import java.io.File
import kz.team.bookdiary.data.OfflineCovers
import kz.team.bookdiary.model.Person
import kz.team.bookdiary.model.Review
import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.gson.Gson
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.io.IOException
import kz.team.bookdiary.data.LibraryRepository
import kz.team.bookdiary.model.BookSource
import kz.team.bookdiary.data.DeviceFiles
import kz.team.bookdiary.data.RoomBookCache
import kz.team.bookdiary.data.RoomStorage
import kz.team.bookdiary.data.db.AppDatabase
import kz.team.bookdiary.model.AppData
import kz.team.bookdiary.model.Auth
import kz.team.bookdiary.model.Book
import kz.team.bookdiary.model.Shelf
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Room на настоящем SQLite: проверяет SQL-запросы, внешние ключи и перенос старых данных. */
@RunWith(AndroidJUnit4::class)
class DatabaseTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val prefs = context.getSharedPreferences("database_test", Context.MODE_PRIVATE)
    private lateinit var db: AppDatabase
    private val abai = Book("OL1W", "Абай жолы", "Мұхтар Әуезов", 1942, 700)
    private val data = AppData(
        coins = 77,
        friends = setOf("dana"),
        reminderOn = true,
        reminderHour = 14,
        reminderMinute = 35,
        books = mapOf("OL1W" to abai),
        shelves = mapOf("OL1W" to Shelf.READING),
        pagesRead = mapOf("OL1W" to 12),
        favorites = setOf("OL1W"),
        owned = setOf("cat"),
    )

    @get:Rule val migrations =
        MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), AppDatabase::class.java)

    @Before fun open() {
        prefs.edit().clear().commit()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
    }

    @After fun close() = db.close()

    private fun storage() = RoomStorage(db, prefs, DeviceFiles(context))

    @Test fun dataSurvivesRestartAndIsSeparateForEachUser() = runBlocking {
        val storage = storage()
        assertNull(storage.register("Aisha", "Kitap2026!"))
        storage.update("aisha") { data }
        storage.register("dana", "Kitap2026!")

        val afterRestart = storage()
        assertEquals("dana", afterRestart.user)
        assertEquals(data, afterRestart.observe("aisha").first())
        assertEquals(AppData(), afterRestart.observe("dana").first())
        assertNotNull(afterRestart.register("AISHA", "Kitap2026!"))
        assertNotNull(afterRestart.login("aisha", "Wrong2026!"))
        assertNull(afterRestart.login("aisha", "Kitap2026!"))
    }

    @Test fun addMoveAndRemoveFromShelf() = runBlocking {
        val repo = LibraryRepository(storage(), RoomBookCache(db.cache()), offline)
        repo.register("aisha", "Kitap2026!")
        repo.saveToShelf("aisha", abai, Shelf.READING)
        assertEquals(listOf(abai), repo.getShelf("aisha", Shelf.READING).first())
        repo.saveToShelf("aisha", abai, Shelf.DONE)
        assertEquals(emptyList<Book>(), repo.getShelf("aisha", Shelf.READING).first())
        assertEquals(listOf(abai), repo.getShelf("aisha", Shelf.DONE).first())
        repo.delete("aisha", abai.id)
        assertNull(db.users().load("aisha")!!.progress.singleOrNull()?.shelf)
        assertEquals(emptyList<Book>(), repo.getShelf("aisha", Shelf.DONE).first())
    }

    private val offline = object : BookSource {
        override suspend fun search(title: String, author: String, subject: String): List<Book> =
            throw IOException()
        override suspend fun description(bookId: String): String? = null
    }

    @Test fun offlineSearchIsIsolatedByAccount() = runBlocking {
        val online = object : BookSource by offline {
            override suspend fun search(title: String, author: String, subject: String) = listOf(abai)
        }
        LibraryRepository(storage(), RoomBookCache(db.cache()), online)
            .searchBooks("aisha", "абай", "", "")
        val repo = LibraryRepository(storage(), RoomBookCache(db.cache()), offline)
        assertNull(repo.lastSearch("dana"))
        assertEquals(listOf(abai), repo.lastSearch("aisha")?.books)
        val result = repo.searchBooks("aisha", "другой запрос", "", "")
        assertEquals(true, result.offline)
        assertEquals(listOf(abai), result.books)
    }

    @Test fun descriptionComesFromRoomEvenAfterAnotherSearch() = runBlocking {
        var calls = 0
        val source = object : BookSource by offline {
            override suspend fun description(bookId: String): String {
                calls++
                return "Роман-эпопея"
            }
        }
        val cache = RoomBookCache(db.cache())
        cache.save("first", listOf(abai))
        val repo = LibraryRepository(storage(), cache, source)
        assertEquals("Роман-эпопея", repo.description(abai.id, online = true))
        cache.save("second", listOf(abai.copy(id = "OL2W")))
        val reopened = LibraryRepository(storage(), RoomBookCache(db.cache()), source)
        assertEquals("Роман-эпопея", reopened.description(abai.id, online = false))
        assertEquals("Роман-эпопея", reopened.description(abai.id, online = true))
        assertEquals(1, calls)
    }

    @Test fun offlineMissSkipsNetworkAndReconnectRefreshesData() = runBlocking {
        var calls = 0
        val source = object : BookSource {
            override suspend fun search(title: String, author: String, subject: String): List<Book> {
                calls++
                return listOf(abai.copy(year = 1941 + calls))
            }
            override suspend fun description(bookId: String): String {
                calls++
                return "Online"
            }
        }
        val repo = LibraryRepository(storage(), RoomBookCache(db.cache()), source)
        suspend fun search(connected: Boolean) = repo.searchBooks("aisha", "абай", "", "", connected)
        // Кэш бос болса да, қосымша каталогындағы кітап табылады
        assertEquals(listOf("std-abai-way"), search(false).books.map { it.id })
        assertEquals(true, runCatching { repo.searchBooks("aisha", "zzqxv", "", "", false) }.exceptionOrNull() is IOException)
        assertEquals(0, calls)
        assertEquals(listOf(abai), search(true).books)
        assertEquals(listOf(abai), search(false).books)
        assertEquals(true, runCatching { repo.description(abai.id, false) }.exceptionOrNull() is IOException)
        assertEquals(1, calls)
        assertEquals(1943, search(true).books.single().year)
        assertEquals(1943, search(false).books.single().year)
        assertEquals("Online", repo.description(abai.id, true))
        assertEquals("Online", repo.description(abai.id, false))
        assertEquals(3, calls)
    }

    @Test fun invalidLegacyJsonIsKeptForRecovery() = runBlocking {
        prefs.edit().putString("password:aisha", "hash").putString("data:aisha", "{").commit()
        storage().prepare()
        assertNull(db.users().find("aisha"))
        assertEquals("{", prefs.getString("data:aisha", null))
        assertEquals("hash", prefs.getString("password:aisha", null))
    }

    @Test fun profilesSurviveReloadAndStayPrivateToTheirOwner() = runBlocking {
        val store = storage()
        store.register("aisha", "Kitap2026!")
        store.register("dana", "Kitap2026!")
        val public = data.copy(
            displayName = "Абай", bio = "Кітаптар", avatarPath = "https://example.org/avatar.jpg",
            reviews = mapOf(abai.id to Review(5, "Ұнады", true)),
            books = mapOf(abai.id to abai.copy(filePath = "/private/book.txt")),
        )
        store.saveProfiles("aisha", listOf(Person("reader", public)))
        val saved = storage().profiles("aisha").first().getValue("reader")
        assertEquals(public.displayName, saved.displayName)
        assertEquals(public.bio, saved.bio)
        assertEquals(public.avatarPath, saved.avatarPath)
        assertEquals(public.reviews, saved.reviews)
        assertEquals(public.shelves, saved.shelves)
        assertEquals(abai, saved.books[abai.id])
        assertEquals(0, saved.coins)
        assertFalse(storage().profiles("dana").first().containsKey("reader"))
        store.saveProfiles("aisha", listOf(Person("reader", AppData(displayName = "Updated"))))
        assertEquals("Updated", store.profiles("aisha").first()["reader"]?.displayName)
        db.openHelper.writableDatabase.execSQL("DELETE FROM users WHERE name = 'aisha'")
        assertEquals(0, db.profiles().observe("aisha").first().size)
    }

    @OptIn(ExperimentalCoilApi::class)
    @Test fun permanentCoverSurvivesCoilCacheClear() {
        val directory = File(context.filesDir, "test-covers")
        val cache = DiskCache.Builder().directory(File(context.cacheDir, "test-coil")).maxSizeBytes(1000000).build()
        val covers = OfflineCovers(directory, cache)
        val key = "https://covers.openlibrary.org/b/id/123-L.jpg"
        val file = requireNotNull(covers.destination(key))
        try {
            file.delete()
            val editor = requireNotNull(cache.openEditor(key))
            editor.metadata.toFile().writeText("test")
            editor.data.toFile().writeText("original")
            editor.commit()
            covers.persist(key, file)
            cache.clear()
            assertEquals("original", file.readText())
            assertNull(covers.destination("https://covers.openlibrary.org/b/id/../secret"))
            assertNull(covers.destination("file:///private/book.jpg"))
        } finally {
            file.delete()
            cache.clear()
        }
    }

    @Test fun parallelChangesAreNotLost() = runBlocking {
        val storage = storage()
        storage.register("aisha", "Kitap2026!")
        List(20) { async { storage.update("aisha") { it.copy(coins = it.coins + 1) } } }.awaitAll()
        assertEquals(20, storage.observe("aisha").first()?.coins)
    }

    @Test fun removedThingsAreDeletedFromTables() = runBlocking {
        val storage = storage()
        storage.register("aisha", "Kitap2026!")
        storage.update("aisha") { data }
        storage.update("aisha") { AppData(coins = 5) }
        assertEquals(AppData(coins = 5), storage.observe("aisha").first())
    }

    @Test fun deletingUserDeletesAllHisRows() = runBlocking {
        val storage = storage()
        storage.register("aisha", "Kitap2026!")
        storage.update("aisha") { data }
        db.openHelper.writableDatabase.execSQL("DELETE FROM users")
        for (table in listOf("books", "book_progress", "decorations")) {
            db.query("SELECT COUNT(*) FROM $table", null).use {
                it.moveToFirst()
                assertEquals(table, 0, it.getInt(0))
            }
        }
    }

    @Test fun oldAccountsMoveFromSharedPreferences() = runBlocking {
        prefs.edit().putString("user", "aisha").putString("password:aisha", Auth.hash("Kitap2026!"))
            .putString("data:aisha", Gson().toJson(data)).commit()

        val storage = storage()
        storage.prepare()

        assertEquals("aisha", storage.user)
        assertEquals(data, storage.observe("aisha").first())
        assertNull(storage.login("aisha", "Kitap2026!"))
        assertFalse(prefs.contains("data:aisha"))
        assertFalse(prefs.contains("password:aisha"))
        storage.update("aisha") { it.copy(coins = 101) }
        storage.prepare()
        assertEquals(101, storage.observe("aisha").first()?.coins)
    }

    @Test fun cacheKeepsOrderAndDescriptionAndForgetsOldSearches() = runBlocking {
        val day = 24 * 60 * 60 * 1000L
        var now = 0L
        val cache = RoomBookCache(db.cache()) { now }
        val second = abai.copy(id = "OL0W", title = "Қара сөздер")
        cache.save("абай||", listOf(abai, second))
        cache.saveDescription("OL1W", "Роман-эпопея")

        now = 5 * day
        cache.save("роман||", listOf(abai))
        assertEquals(listOf("OL1W", "OL0W"), cache.find("абай||")?.books?.map { it.id })
        assertEquals("Роман-эпопея", cache.find("роман||")?.books?.single()?.description)

        now = 8 * day // первому запросу 8 дней, второму 3
        assertEquals(1, cache.deleteOlderThan(7))
        assertNull(cache.find("абай||"))
        assertEquals(listOf("OL1W"), cache.all().map { it.id })
    }

    /** База в настоящем файле: закрываем её, как при выходе из приложения, и открываем заново. */
    @Test fun dataIsReadBackFromTheFileOnDisk() = runBlocking {
        val name = "disk_test.db"
        context.deleteDatabase(name)
        fun disk() = Room.databaseBuilder(context, AppDatabase::class.java, name).build()
        try {
            val first = disk()
            RoomStorage(first, prefs, DeviceFiles(context)).run {
                register("aisha", "Kitap2026!")
                update("aisha") { data }
            }
            first.close()
            val second = disk()
            assertEquals(data, RoomStorage(second, prefs, DeviceFiles(context)).observe("aisha").first())
            second.close()
        } finally {
            context.deleteDatabase(name)
        }
    }

    /** Обновление приложения со старой версией базы не должно терять аккаунт. */
    @Test fun oldDatabaseVersionsAreUpgradedWithoutLoss() = runBlocking {
        val name = "migration_test.db"
        for (version in 1..2) {
            context.deleteDatabase(name)
            migrations.createDatabase(name, version).use {
                it.execSQL("INSERT INTO users (name, passwordHash, coins, shelfColor, language) VALUES ('aisha', 'hash', 77, 0, 'ru')")
                it.execSQL("INSERT INTO books (userName, id, title, author, year, pages) VALUES ('aisha', 'OL1W', 'Абай жолы', 'Мұхтар Әуезов', 1942, 700)")
                it.execSQL("INSERT INTO book_progress (userName, bookId, position, shelf, page, favorite, rewarded, joinedChat) VALUES ('aisha', 'OL1W', 0, 'READING', 12, 1, 0, 0)")
            }
            val upgraded = Room.databaseBuilder(context, AppDatabase::class.java, name).build()
            try {
                val saved = RoomStorage(upgraded, prefs, DeviceFiles(context)).observe("aisha").first()!!
                assertEquals(77, saved.coins)
                assertEquals(abai, saved.books["OL1W"])
                assertEquals(Shelf.READING, saved.shelves["OL1W"])
                assertEquals(12, saved.pagesRead["OL1W"])
            } finally {
                upgraded.close()
                context.deleteDatabase(name)
            }
        }
    }
}
