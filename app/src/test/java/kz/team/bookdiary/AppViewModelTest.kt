package kz.team.bookdiary

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kz.team.bookdiary.model.Book
import kz.team.bookdiary.model.Shelf
import kz.team.bookdiary.ui.AppViewModel
import kz.team.bookdiary.ui.SearchState
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/** Тесты AppViewModel без телефона и без интернета: вместо них FakeStorage и FakeSource. */
@OptIn(ExperimentalCoroutinesApi::class)
class AppViewModelTest {
    private val source = FakeSource()
    private val storage = FakeStorage()
    private val abai = Book("OL1W", "Абай жолы", "Мұхтар Әуезов", 1942, 700)

    // viewModelScope работает на Dispatchers.Main, а в обычном тесте его нет — подставляем тестовый
    @Before
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = AppViewModel(source, storage)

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
        assertEquals(abai, vm.book("OL1W"))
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
        assertEquals(SearchState.Error("Нет соединения с интернетом"), vm.searchState.value)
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
        assertEquals(setOf("новый"), vm.found.value.keys)
    }

    @Test
    fun finishedBookIsSavedToStorage() = runTest {
        source.answer = { listOf(abai) }
        val vm = viewModel()
        vm.onTitleChange("Абай")
        vm.search()
        advanceUntilIdle()

        vm.moveToShelf("OL1W", Shelf.DONE)
        advanceUntilIdle()

        assertEquals(Shelf.DONE, storage.load().shelves["OL1W"])
        assertEquals(80, storage.load().coins) // 50 за книгу + 30 за первую прочитанную
    }
}
