package kz.team.bookdiary

import android.os.ParcelFileDescriptor
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test

class FlowTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private fun tap(text: String) = rule.onNodeWithText(text).performClick()
    private fun scrollTap(text: String) = rule.onNodeWithText(text).performScrollTo().performClick()
    private fun see(text: String) = rule.onNodeWithText(text).assertExists()
    private fun back() = rule.onNodeWithContentDescription("Назад").performClick()
    private fun waitFor(text: String) = rule.waitUntil(30_000) {
        rule.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    }

    private fun shot(name: String) {
        rule.waitForIdle()
        Thread.sleep(1500)
        val out = InstrumentationRegistry.getInstrumentation().uiAutomation
            .executeShellCommand("screencap -p /data/local/tmp/shots/$name.png")
        ParcelFileDescriptor.AutoCloseInputStream(out).use { it.readBytes() }
    }

    private fun enter(name: String, password: String) {
        rule.onNodeWithText("Имя пользователя").performTextReplacement(name)
        rule.onNodeWithText("Пароль").performTextReplacement(password)
    }

    @Test
    fun everyButtonAndTransition() {
        shot("01-login")
        tap("Регистрация")
        enter("aisha", "secret123")
        rule.onNodeWithText("Повторите пароль").performTextInput("secret123")
        scrollTap("Создать аккаунт")
        waitFor("Искать книги")
        shot("02-main")

        // открыть книгу и читать
        rule.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasText("📖 Читать прямо сейчас"))
        rule.onAllNodesWithText("Қара сөздер").onFirst().performScrollTo()
        shot("02b-books")
        rule.onAllNodesWithText("Қара сөздер").onFirst().performClick()
        see("О книге")
        shot("03-details")
        scrollTap("📖 Читать офлайн")
        waitFor("1 / ")
        tap("›"); tap("›"); waitFor("3 / ")
        tap("A+")
        shot("04-reader")
        back()
        scrollTap("Прочитал")
        back()
        waitFor("Искать книги")

        tap("Уголок"); see("Мой уютный уголок ♡")
        rule.onNodeWithContentDescription("Украсить уголок").performClick()
        see("Магазин украшений")
        shot("05-shop")
        rule.onNodeWithText("40").performClick()
        back()
        rule.onNodeWithContentDescription("Добавить книгу").performScrollTo()
        shot("06-corner")
        rule.onNodeWithContentDescription("Добавить книгу").performClick()
        see("Найти книгу")
        shot("07-search")
        rule.onNodeWithText("Добавить свою", substring = true).performScrollTo().performClick()
        waitFor("Своя книга")
        shot("08-add")
        back()
        tap("Полки"); see("Мои полки"); shot("09-shelves")
        tap("Награды"); see("Мои награды"); shot("10-awards")

        // выход, неверный пароль, повторный вход: данные на месте
        tap("Уголок")
        scrollTap("Выйти")
        see("Войти")
        enter("aisha", "wrong-password")
        scrollTap("Войти")
        waitFor("Неверное имя или пароль")
        enter("Aisha", "secret123")
        scrollTap("Войти")
        waitFor("Искать книги")
        rule.onAllNodesWithText("40").onFirst().assertExists()
        rule.activityRule.scenario.recreate()
        waitFor("Искать книги")
    }
}
