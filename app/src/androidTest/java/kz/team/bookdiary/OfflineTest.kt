package kz.team.bookdiary

import android.os.ParcelFileDescriptor
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.espresso.Espresso
import androidx.test.platform.app.InstrumentationRegistry
import kz.team.bookdiary.ui.AppViewModel
import kz.team.bookdiary.ui.SearchState
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** Настоящий поиск в OpenLibrary, затем режим полёта: приложение не падает и предлагает повторить. */
class OfflineTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val vm by lazy { ViewModelProvider(rule.activity)[AppViewModel::class.java] }

    private fun shell(command: String) {
        val out = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)
        ParcelFileDescriptor.AutoCloseInputStream(out).use { it.readBytes() }
    }

    private fun shot(name: String) {
        Espresso.closeSoftKeyboard()
        rule.waitForIdle()
        Thread.sleep(2500)
        shell("screencap -p /data/local/tmp/shots/$name.png")
    }

    private fun search(title: String) {
        rule.onNodeWithText("📖 Атауы").performTextReplacement(title)
        rule.onNodeWithText("Табу").performClick()
        rule.waitUntil(60_000) {
            listOf("Abai", "Қайталау").any {
                rule.onAllNodes(hasText(it, substring = true) and !hasSetTextAction()).fetchSemanticsNodes().isNotEmpty()
            }
        }
    }

    @Before fun login() {
        rule.waitUntil(30_000) { !vm.authBusy.value }
        rule.runOnIdle {
            if (vm.user.value != null) vm.logout()
            vm.register("offline${System.currentTimeMillis()}", "Kitap2026!", "Kitap2026!")
        }
    }

    @After fun clean() {
        shell("cmd connectivity airplane-mode disable")
        rule.activity.runOnUiThread { vm.logout() }
    }

    @Test
    fun airplaneModeShowsCacheAndReconnectRepeatsActiveSearch() {
        rule.waitUntil(30_000) { rule.onAllNodesWithText("Кітап, автор іздеу…").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Кітап, автор іздеу…").performClick()
        search("Abai")
        rule.onNodeWithText("Қайталау").assertDoesNotExist()
        Thread.sleep(10_000) // обложки приходят позже текста
        shot("13-online")

        shell("cmd connectivity airplane-mode enable")
        rule.waitUntil(30_000) { !vm.online.value }
        rule.onNodeWithText("📖 Атауы").performTextReplacement("Dostoevsky")
        rule.onNodeWithText("Табу").performClick()
        rule.waitUntil(60_000) {
            rule.onAllNodesWithText("Интернет байланысы жоқ").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithText("Қайталау").assertExists()
        rule.onNodeWithText("Сақталған іздеу нәтижелері").assertExists()
        shot("15-offline-error")

        shell("cmd connectivity airplane-mode disable")
        rule.waitUntil(60_000) {
            vm.online.value && (vm.searchState.value as? SearchState.Success)?.offline == false
        }
        rule.onNodeWithText("Сақталған іздеу нәтижелері").assertDoesNotExist()
    }
}
