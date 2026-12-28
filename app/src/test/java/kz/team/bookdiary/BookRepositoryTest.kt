package kz.team.bookdiary

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kz.team.bookdiary.data.ApiResult
import kz.team.bookdiary.data.FoundBooks
import kz.team.bookdiary.data.NetworkError
import kz.team.bookdiary.data.OfflineBookRepository
import kz.team.bookdiary.data.safeApiCall
import kz.team.bookdiary.model.Book
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class BookRepositoryTest {
    private val abai = Book("OL1W", "Абай жолы", "Мұхтар Әуезов", 1942, 700)
    private val source = FakeSource().apply { answer = { listOf(abai) } }
    private val cache = FakeCache()
    private val books = OfflineBookRepository(source, cache)

    @Test
    fun answerIsSavedAndUsedWithoutInternet() = runTest {
        assertEquals(ApiResult.Ok(FoundBooks(listOf(abai))), books.search("Абай", "", ""))

        source.answer = { throw UnknownHostException() }
        // Регистр и пробелы не важны: это тот же запрос
        assertEquals(
            ApiResult.Ok(FoundBooks(listOf(abai), NetworkError.NoInternet)),
            books.search(" абай ", "", ""),
        )
    }

    @Test
    fun unknownQueryWithoutInternetIsError() = runTest {
        source.answer = { throw UnknownHostException() }
        assertEquals(ApiResult.Failed(NetworkError.NoInternet), books.search("Абай", "", ""))
    }

    @Test
    fun restoredBooksAreKnownAfterRestart() = runTest {
        books.search("Абай", "", "")
        val afterRestart = OfflineBookRepository(source, cache)
        afterRestart.restore()
        assertEquals(mapOf("OL1W" to abai), afterRestart.found.value)
    }

    @Test
    fun newSearchKeepsLoadedDescription() = runTest {
        source.descriptionAnswer = { "Роман-эпопея" }
        books.search("Абай", "", "")
        books.description("OL1W")
        books.search("Абай", "", "")
        assertEquals("Роман-эпопея", books.found.value["OL1W"]?.description)
    }

    @Test
    fun everyExceptionHasItsError() = runTest {
        suspend fun errorOf(e: Exception) = (safeApiCall(1_000) { throw e } as ApiResult.Failed).error
        fun http(code: Int) = HttpException(Response.error<Any>(code, "".toResponseBody()))

        assertEquals(NetworkError.NoInternet, errorOf(IOException()))
        assertEquals(NetworkError.Timeout, errorOf(SocketTimeoutException()))
        assertEquals(NetworkError.TooManyRequests, errorOf(http(429)))
        assertEquals(NetworkError.Server(500), errorOf(http(500)))
        assertEquals(NetworkError.BadAnswer, errorOf(IllegalStateException()))
        // Отмена — не ошибка сети: она должна пройти дальше
        assertTrue(runCatching { errorOf(CancellationException()) }.exceptionOrNull() is CancellationException)
    }
}
