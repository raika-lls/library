package kz.team.bookdiary

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.gson.Gson
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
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
        books = mapOf("OL1W" to abai),
        shelves = mapOf("OL1W" to Shelf.READING),
        pagesRead = mapOf("OL1W" to 12),
        favorites = setOf("OL1W"),
        owned = setOf("cat"),
    )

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
}
