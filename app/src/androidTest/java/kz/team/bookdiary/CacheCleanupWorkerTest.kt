package kz.team.bookdiary

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.ListenableWorker
import androidx.work.testing.TestListenableWorkerBuilder
import kotlinx.coroutines.runBlocking
import kz.team.bookdiary.data.CacheCleanupWorker
import kz.team.bookdiary.data.RoomBookCache
import kz.team.bookdiary.model.Book
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CacheCleanupWorkerTest {
    private val app = ApplicationProvider.getApplicationContext<BookDiaryApp>()

    @Test fun workerDeletesOnlyOldSearches() = runBlocking {
        val weekAgo = System.currentTimeMillis() - 8 * 24 * 60 * 60 * 1000L
        RoomBookCache(app.container.db.cache()) { weekAgo }.save("old", listOf(Book("old", "Старая", "Автор", 0, 0)))
        app.container.cache.save("new", listOf(Book("new", "Новая", "Автор", 0, 0)))

        val result = TestListenableWorkerBuilder<CacheCleanupWorker>(app).build().doWork()

        assertEquals(ListenableWorker.Result.success(), result)
        assertNull(app.container.cache.find("old"))
        assertNotNull(app.container.cache.find("new"))
    }
}
