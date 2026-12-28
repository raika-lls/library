package kz.team.bookdiary

import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kz.team.bookdiary.data.OfflineBookRepository
import kz.team.bookdiary.model.Catalog
import kz.team.bookdiary.ui.ChatState
import kz.team.bookdiary.ui.ChatViewModel
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModelTest {
    @get:Rule val main = MainDispatcherRule()

    private val book = Catalog.books.first()
    private val users = testUsers(FakeStorage(), main)

    // by lazy: state запускается сразу при создании, поэтому Main уже должен быть подменён
    private val vm by lazy {
        ChatViewModel(SavedStateHandle(mapOf("id" to book.id)), users, OfflineBookRepository(FakeSource(), FakeCache()))
    }

    @Test
    fun messageIsSentOnlyAfterJoining() = runTest {
        // stateIn(WhileSubscribed) работает, только пока экран подписан
        backgroundScope.launch { vm.state.collect {} }
        runCurrent()
        assertEquals(ChatState(title = book.title), vm.state.value)

        vm.send("Привет")
        runCurrent()
        assertEquals(0, vm.state.value.messages.size)

        vm.join()
        vm.send("  Привет ")
        runCurrent()
        assertEquals(true, vm.state.value.joined)
        assertEquals(listOf("Привет"), vm.state.value.messages.map { it.text })
    }
}
