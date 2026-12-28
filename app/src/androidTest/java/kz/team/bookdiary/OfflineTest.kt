package kz.team.bookdiary

import android.os.ParcelFileDescriptor
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.espresso.Espresso
import androidx.test.platform.app.InstrumentationRegistry
import kz.team.bookdiary.ui.AppViewModel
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
        rule.onNodeWithText("📖 Название").performTextReplacement(title)
        rule.onNodeWithText("Найти").performClick()
        rule.waitUntil(60_000) {
            listOf("Abai", "Повторить").any {
                rule.onAllNodes(hasText(it, substring = true) and !hasSetTextAction()).fetchSemanticsNodes().isNotEmpty()
            }
        }
    }

    @Before fun login() = rule.activity.runOnUiThread {
        vm.register("offline", "Kitap2026!", "Kitap2026!")
    }

    @After fun clean() {
        shell("cmd connectivity airplane-mode disable")
        rule.activity.runOnUiThread { vm.logout() }
    }

    @Test
    fun searchInAirplaneModeShowsErrorAndRetry() {
        rule.waitUntil(30_000) { rule.onAllNodesWithText("Поиск").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Поиск").performClick()
        search("Abai")
        rule.onNodeWithText("Повторить").assertDoesNotExist()
        Thread.sleep(10_000) // обложки приходят позже текста
        shot("13-online")

        shell("cmd connectivity airplane-mode enable")
        Thread.sleep(3000)
        rule.onNodeWithText("📖 Название").performTextReplacement("Dostoevsky")
        rule.onNodeWithText("Найти").performClick()
        rule.waitUntil(60_000) {
            rule.onAllNodesWithText("Нет соединения с интернетом").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithText("Повторить").assertExists()
        shot("15-offline-error")
    }
}
