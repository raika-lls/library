package kz.team.bookdiary

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kz.team.bookdiary.data.OfflineBookRepository
import kz.team.bookdiary.model.Book
import kz.team.bookdiary.ui.SearchState
import kz.team.bookdiary.ui.SearchViewModel
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/** Поиск без телефона и без интернета: вместо сети FakeSource. */
@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelTest {
    @get:Rule val main = MainDispatcherRule()

    private val source = FakeSource()
    private val cache = FakeCache()
    private val books = OfflineBookRepository(source, cache)
    private val users = testUsers(FakeStorage(), main)
    private val abai = Book("OL1W", "Абай жолы", "Мұхтар Әуезов", 1942, 700)

    private fun viewModel() = SearchViewModel(books, users)

    @Test
    fun successShowsLoadingThenBooks() = runTest {
        source.delayMs = 1_000
        source.answer = { listOf(abai) }
        val vm = viewModel()

        vm.onTitleChange("Абай")
        vm.search()
        runCurrent()
        assertEquals(SearchState.Loading, vm.searchState.value)

        advanceUntilIdle()
        assertEquals(SearchState.Success(listOf(abai)), vm.searchState.value)
        assertEquals(abai, books.found.value["OL1W"])
    }

    @Test
    fun emptyAnswerShowsEmpty() = runTest {
        source.answer = { emptyList() }
        val vm = viewModel()

        vm.onTitleChange("нет такой книги")
        vm.search()
        advanceUntilIdle()

        assertEquals(SearchState.Empty, vm.searchState.value)
    }

    @Test
    fun noInternetShowsErrorAndRetryRepeatsRequest() = runTest {
        source.answer = { throw UnknownHostException() }
        val vm = viewModel()

        vm.onTitleChange("Абай")
        vm.search()
        advanceUntilIdle()
        assertEquals(SearchState.Error("Нет соединения с интернетом"), vm.searchState.value)

        // Интернет появился, пользователь нажал «Повторить»
        source.answer = { listOf(abai) }
        vm.retry()
        advanceUntilIdle()
        assertEquals(SearchState.Success(listOf(abai)), vm.searchState.value)
        assertEquals(listOf("Абай||", "Абай||"), source.requests)
    }

    @Test
    fun timeoutShowsErrorInsteadOfEndlessLoading() = runTest {
        source.delayMs = 20_000
        source.answer = { throw SocketTimeoutException() }
        val vm = viewModel()

        vm.onTitleChange("Абай")
        vm.search()
        advanceTimeBy(19_999)
        assertEquals(SearchState.Loading, vm.searchState.value)

        advanceUntilIdle()
        assertEquals(SearchState.Error("Сервер слишком долго не отвечает"), vm.searchState.value)
    }

    @Test
    fun silentServerIsStoppedByWithTimeout() = runTest {
        source.delayMs = 10 * 60_000
        val vm = viewModel()

        vm.onTitleChange("Абай")
        vm.search()
        advanceTimeBy(OfflineBookRepository.TIMEOUT_MS + 1)

        assertEquals(SearchState.Error("Сервер слишком долго не отвечает"), vm.searchState.value)
    }

    @Test
    fun serverErrorShowsItsCode() = runTest {
        source.answer = { throw HttpException(Response.error<Any>(503, "".toResponseBody())) }
        val vm = viewModel()

        vm.onTitleChange("Абай")
        vm.search()
        advanceUntilIdle()

        assertEquals(SearchState.Error("Сервер не отвечает (код 503)"), vm.searchState.value)
    }

    @Test
    fun typingSendsOneRequestAfterPause() = runTest {
        val vm = viewModel()
        runCurrent()

        for (text in listOf("А", "Аб", "Аба", "Абай")) {
            vm.onTitleChange(text)
            advanceTimeBy(300) // печатает быстрее, чем debounce 700 мс
        }
        assertEquals(emptyList<String>(), source.requests)

        advanceUntilIdle()
        assertEquals(listOf("Абай||"), source.requests)
    }

    @Test
    fun newSearchCancelsOldOne() = runTest {
        source.delayMs = 1_000
        source.answer = { title -> listOf(abai.copy(id = title)) }
        val vm = viewModel()

        vm.onTitleChange("старый")
        vm.search()
        advanceTimeBy(500)
        vm.onTitleChange("новый")
        vm.search()
        advanceUntilIdle()

        assertEquals(SearchState.Success(listOf(abai.copy(id = "новый"))), vm.searchState.value)
        assertEquals(setOf("новый"), books.found.value.keys)
    }

    @Test
    fun logoutClearsSearch() = runTest {
        source.answer = { listOf(abai) }
        val vm = viewModel()
        vm.onTitleChange("Абай")
        vm.search()
        advanceUntilIdle()

        users.logout()
        advanceUntilIdle()

        assertEquals("", vm.title.value)
        assertEquals(SearchState.Idle, vm.searchState.value)
    }

    @Test
    fun savedBooksAreShownWithWarningWhenOffline() = runTest {
        source.answer = { listOf(abai) }
        val vm = viewModel()
        vm.onTitleChange("Абай")
        vm.search()
        advanceUntilIdle()

        source.answer = { throw UnknownHostException() }
        vm.retry()
        advanceUntilIdle()

        assertEquals(
            SearchState.Success(listOf(abai), "Нет соединения с интернетом. Показаны сохранённые книги"),
            vm.searchState.value,
        )
    }
}
