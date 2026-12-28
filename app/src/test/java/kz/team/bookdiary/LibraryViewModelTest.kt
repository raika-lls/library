package kz.team.bookdiary

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kz.team.bookdiary.data.LocalUserRepository
import kz.team.bookdiary.data.OnlineBookRepository
import kz.team.bookdiary.model.Book
import kz.team.bookdiary.model.Shelf
import kz.team.bookdiary.model.booksOn
import kz.team.bookdiary.ui.LibraryEvent
import kz.team.bookdiary.ui.LibraryViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import java.net.UnknownHostException

@OptIn(ExperimentalCoroutinesApi::class)
class LibraryViewModelTest {
    @get:Rule val main = MainDispatcherRule()

    private val abai = Book("OL1W", "Абай жолы", "Мұхтар Әуезов", 1942, 700)
    private val source = FakeSource().apply { answer = { listOf(abai) } }
    private val storage = FakeStorage()
    private val books = OnlineBookRepository(source)
    private val vm = LibraryViewModel(LocalUserRepository(storage, main.dispatcher), books)

    @Test
    fun finishedBookIsSavedAndRewarded() = runTest {
        books.search("Абай", "", "")

        vm.moveToShelf("OL1W", Shelf.DONE)

        assertEquals(listOf(abai), storage.load().booksOn(Shelf.DONE))
        assertEquals(80, storage.load().coins) // 50 за книгу + 30 за первую прочитанную
    }

    @Test
    fun descriptionDoesNotEraseProgressMadeWhileLoading() = runTest {
        books.search("Абай", "", "")
        vm.moveToShelf("OL1W", Shelf.READING)
        source.delayMs = 1_000
        source.descriptionAnswer = { "Роман-эпопея" }

        vm.loadDescription("OL1W")
        advanceTimeBy(500)
        vm.savePosition("OL1W", page = 12, total = 350)
        advanceUntilIdle()

        assertEquals(abai.copy(pages = 350, description = "Роман-эпопея"), vm.book("OL1W"))
    }

    @Test
    fun failedDescriptionCanBeRetried() = runTest {
        books.search("Абай", "", "")
        source.descriptionAnswer = { throw UnknownHostException() }
        vm.loadDescription("OL1W")
        advanceUntilIdle()
        assertEquals(setOf("OL1W"), vm.failed.value)
        assertNull(vm.book("OL1W")?.description)

        source.descriptionAnswer = { null } // сервер ответил, но описания у книги нет
        vm.loadDescription("OL1W")
        advanceUntilIdle()
        assertEquals(emptySet<String>(), vm.failed.value)
        assertEquals("Описания пока нет", vm.book("OL1W")?.description)
    }

    @Test
    fun ownBookSendsOneEventAndStandsOnShelf() = runTest {
        val events = mutableListOf<LibraryEvent>()
        backgroundScope.launch { vm.events.toList(events) }
        runCurrent()

        vm.addOwnBook("  Менің кітабым ", "", "", cover = null, file = null)
        advanceUntilIdle()
        runCurrent() // advanceUntilIdle не ждёт backgroundScope

        val book = vm.data.value.booksOn(Shelf.READING).single()
        assertEquals("Менің кітабым", book.title)
        assertEquals("Автор неизвестен", book.author)
        assertEquals(listOf<LibraryEvent>(LibraryEvent.BookAdded(book.id)), events)
    }
}
