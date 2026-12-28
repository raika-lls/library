package kz.team.bookdiary

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kz.team.bookdiary.data.LocalUserRepository
import kz.team.bookdiary.model.AppData
import kz.team.bookdiary.ui.AuthViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AuthViewModelTest {
    @get:Rule val main = MainDispatcherRule()

    private val users = LocalUserRepository(FakeStorage(user = null), main.dispatcher)
    private val vm = AuthViewModel(users)

    @Test
    fun loginBlocksButtonUntilAnswer() = runTest {
        vm.login("aisha", "secret123")
        assertTrue(vm.busy.value)

        advanceUntilIdle()
        assertFalse(vm.busy.value)
        assertEquals("aisha", vm.user.value)
        assertNull(vm.error.value)
    }

    @Test
    fun wrongPasswordShowsErrorAndDoesNotLogIn() = runTest {
        vm.login("aisha", "wrong-password")
        advanceUntilIdle()

        assertEquals("Неверный логин или пароль", vm.error.value)
        assertNull(vm.user.value)
    }

    @Test
    fun differentPasswordsAreRejectedBeforeStorage() = runTest {
        vm.register("dana", "Kitap2026!", "Kitap2027!")

        assertEquals("Пароли не совпадают", vm.error.value)
        assertFalse(vm.busy.value)
    }

    @Test
    fun eachUserHasOwnDataAfterLogout() = runTest {
        vm.login("aisha", "secret123")
        advanceUntilIdle()
        users.update { it.copy(coins = 80) }

        vm.logout()
        assertEquals(AppData(), users.data.value)

        vm.register("dana", "Kitap2026!", "Kitap2026!")
        advanceUntilIdle()
        assertEquals(0, users.data.value.coins)

        vm.logout()
        vm.login("aisha", "secret123")
        advanceUntilIdle()
        assertEquals(80, users.data.value.coins)
    }
}
