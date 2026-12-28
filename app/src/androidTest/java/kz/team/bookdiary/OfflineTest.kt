package kz.team.bookdiary

import android.os.ParcelFileDescriptor
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** Настоящий поиск в OpenLibrary, затем режим полёта: сохранённый запрос открывается, новый показывает ошибку. */
class OfflineTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val users by lazy { (rule.activity.application as BookDiaryApp).container.users }

    private fun shell(command: String) {
        val out = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)
        ParcelFileDescriptor.AutoCloseInputStream(out).use { it.readBytes() }
    }

    private fun shot(name: String) {
        rule.waitForIdle()
        Thread.sleep(2500)
        shell("screencap -p /data/local/tmp/shots/$name.png")
    }

    private fun search(title: String) {
        rule.onNodeWithText("📖 Название").performTextReplacement(title)
        rule.onNodeWithText("Найти").performClick()
        rule.waitUntil(60_000) {
            listOf("Abai", "сохранённые книги", "Повторить").any {
                rule.onAllNodes(hasText(it, substring = true) and !hasSetTextAction()).fetchSemanticsNodes().isNotEmpty()
            }
        }
    }

    private fun see(text: String) = rule.onNodeWithText(text, substring = true).assertExists()

    @Before fun login() = runBlocking {
        users.register("offline", "Kitap2026!") ?: return@runBlocking
        users.login("offline", "Kitap2026!")
        Unit
    }

    @After fun clean() {
        shell("cmd connectivity airplane-mode disable")
        rule.activity.runOnUiThread { users.logout() }
    }

    @Test
    fun savedSearchWorksInAirplaneMode() {
        rule.waitUntil(30_000) { rule.onAllNodesWithText("Поиск").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Поиск").performClick()
        search("Abai")
        rule.onNodeWithText("Повторить").assertDoesNotExist()
        Thread.sleep(10_000) // обложки приходят позже текста
        shot("13-online")

        shell("cmd connectivity airplane-mode enable")
        Thread.sleep(3000)
        rule.onNodeWithText("Найти").performClick()
        rule.waitUntil(30_000) {
            rule.onAllNodesWithText("Показаны сохранённые книги", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        shot("14-offline-saved")

        search("Dostoevsky")
        see("Нет соединения с интернетом")
        shot("15-offline-error")
    }
}
