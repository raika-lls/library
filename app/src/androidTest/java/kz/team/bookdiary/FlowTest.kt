package kz.team.bookdiary

import android.os.ParcelFileDescriptor
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import kz.team.bookdiary.ui.AppViewModel
import org.junit.After
import org.junit.Rule
import org.junit.Test

/** Проходит всё приложение на эмуляторе: каждая кнопка и каждый переход. */
class FlowTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private fun tap(text: String) = rule.onNodeWithText(text).performClick()
    private fun scrollTap(text: String) = rule.onNodeWithText(text).performScrollTo().performClick()
    /** Экран обновляется только после записи в Room, поэтому текст сначала ждём. */
    private fun see(text: String) {
        runCatching { rule.waitUntil(10_000) { rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() } }
        rule.onNodeWithText(text).assertExists()
    }
    private fun back() = rule.onNodeWithContentDescription("Артқа").performClick()
    private fun waitFor(text: String) = rule.waitUntil(30_000) {
        rule.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    }

    private fun shot(name: String) {
        rule.waitForIdle()
        Thread.sleep(1500)
        shell("screencap -p /data/local/tmp/shots/$name.png")
    }

    private fun shell(command: String) {
        val out = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)
        ParcelFileDescriptor.AutoCloseInputStream(out).use { it.readBytes() }
    }

    private fun enter(name: String, password: String) {
        rule.onNodeWithText("Никнейм немесе телефон нөмірі").performTextReplacement(name)
        rule.onNodeWithText("Құпиясөз").performTextReplacement(password)
    }

    @After
    fun logout() = rule.activity.runOnUiThread { ViewModelProvider(rule.activity)[AppViewModel::class.java].logout() }

    @Test
    fun everyButtonAndTransition() {
        shot("01-login")
        tap("Тіркелу")
        enter("aisha", "123456")
        rule.onNodeWithText("Құпиясөзді қайталаңыз").performScrollTo().performTextInput("123456")
        scrollTap("Аккаунт ашу")
        waitFor("Құпиясөз жарамайды")
        enter("aisha", "Kitap2026!")
        rule.onNodeWithText("Құпиясөзді қайталаңыз").performScrollTo().performTextReplacement("Kitap2026!")
        scrollTap("Аккаунт ашу")
        waitFor("Кітап, автор іздеу")
        shot("02-main")

        // открыть книгу и читать
        rule.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasText("📖 Қазір оқуға болады"))
        rule.onAllNodesWithText("Қара сөздер").onFirst().performScrollTo()
        shot("02b-books")
        rule.onAllNodesWithText("Қара сөздер").onFirst().performClick()
        see("Кітап туралы")
        shot("03-details")

        // группа книги
        scrollTap("💬 Осы кітаптың тобы")
        tap("Талқылауға қосылу")
        // Поле ввода появляется только после записи в Room
        rule.waitUntil(30_000) { rule.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }
        rule.onNode(hasSetTextAction()).performTextInput("Сәлем!")
        tap("➤")
        waitFor("Сәлем!")
        shot("03b-chat")
        back()

        scrollTap("📖 Офлайн оқу")
        waitFor("1 / ")
        tap("›"); tap("›"); waitFor("3 / ")
        tap("A+")
        shot("04-reader")
        back()
        scrollTap("Оқыдым")
        rule.onNodeWithContentDescription("Баға 5").performScrollTo().performClick()
        rule.onNodeWithText("Не ұнады?").performScrollTo().performTextInput("Очень мудрая книга")
        scrollTap("Пікірді сақтау")
        see("Пікірді жаңарту")
        back()
        waitFor("Кітап, автор іздеу")

        tap("Профиль"); see("@aisha")
        scrollTap("Профильді өзгерту")
        rule.onNodeWithText("Өзім туралы").performTextInput("Люблю классику и чай")
        tap("Сақтау")
        see("Люблю классику и чай")
        rule.onNode(hasText("Пікірлер") and hasClickAction()).performScrollTo().performClick()
        see("Очень мудрая книга")
        shot("05a-reviews")
        rule.onNode(hasText("Бұрыш") and hasClickAction()).performScrollTo().performClick()
        rule.onNodeWithContentDescription("Бұрышты безендіру").performScrollTo().performClick()
        see("Әшекейлер дүкені")
        shot("05-shop")
        rule.onNodeWithText("40").performClick()
        back()
        rule.onRoot().performTouchInput { swipeUp() }
        rule.waitForIdle()
        shot("06-corner")
        rule.onNodeWithContentDescription("Кітап қосу").performScrollTo().performClick()
        see("Кітап іздеу")
        shot("07-search")
        rule.onNodeWithText("Өзіңіз қосыңыз", substring = true).performClick()
        waitFor("Кітап қосу")
        shot("08-add")
        back()
        back()
        tap("Сөрелер"); see("Сөрелерім")
        shell("pm grant kz.team.bookdiary android.permission.POST_NOTIFICATIONS")
        rule.onNodeWithContentDescription("Еске салу").performClick()
        see("Тексеру")
        tap("Уақыты: 20:00")
        see("Еске салу уақыты")
        shot("09a-time")
        tap("Сақтау")
        shot("09-shelves")
        tap("Марапаттар"); see("Марапаттарым"); shot("10-awards")

        // выход, неверный пароль, повторный вход: данные на месте
        tap("Профиль")
        scrollTap("Шығу")
        see("Жүйеге кіру")
        tap("Тіркелу")
        enter("dana", "Kitap2026!")
        rule.onNodeWithText("Құпиясөзді қайталаңыз").performScrollTo().performTextInput("Kitap2026!")
        scrollTap("Аккаунт ашу")
        waitFor("Кітап, автор іздеу")
        tap("Достар")
        rule.onNode(hasSetTextAction()).performTextInput("ais")
        see("aisha")
        tap("Қосу")
        waitFor("Қайтару") // заявка жіберілді, aisha әлі қабылдаған жоқ
        shot("14-friends")
        tap("aisha")
        see("Дос парақшасы")
        see("Люблю классику и чай")
        shot("14a-friend")
        rule.onNode(hasText("Пікірлері") and hasClickAction()).performScrollTo().performClick()
        see("Очень мудрая книга")
        shot("14b-friend-reviews")
        back()
        tap("Профиль")
        scrollTap("Шығу")
        enter("aisha", "Wrong2026!")
        scrollTap("Жүйеге кіру")
        waitFor("Логин немесе құпиясөз қате")
        enter("Aisha", "Kitap2026!")
        scrollTap("Жүйеге кіру")
        waitFor("Кітап, автор іздеу")
        // 50 за книгу + 30 за первую книгу + 20 за первое сообщение − 40 за цветок
        rule.onAllNodesWithText("60").onFirst().assertExists()
        rule.activityRule.scenario.recreate()
        waitFor("Кітап, автор іздеу")
    }
}
