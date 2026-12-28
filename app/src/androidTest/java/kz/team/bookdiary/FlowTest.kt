package kz.team.bookdiary

import android.Manifest
import android.app.NotificationManager
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import org.junit.After
import org.junit.Rule
import org.junit.Test

/** Проходит всё приложение на эмуляторе: каждая кнопка и каждый переход. */
class FlowTest {
    @get:Rule val permission: GrantPermissionRule =
        if (Build.VERSION.SDK_INT >= 33) GrantPermissionRule.grant(Manifest.permission.POST_NOTIFICATIONS) else GrantPermissionRule.grant()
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
        shell("screencap -p /data/local/tmp/shots/$name.png")
    }

    private fun shell(command: String) {
        val out = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)
        ParcelFileDescriptor.AutoCloseInputStream(out).use { it.readBytes() }
    }

    private fun enter(name: String, password: String) {
        rule.onNodeWithText("Никнейм или номер телефона").performTextReplacement(name)
        rule.onNodeWithText("Пароль").performTextReplacement(password)
    }

    @After
    fun logout() = rule.activity.runOnUiThread { (rule.activity.application as BookDiaryApp).container.users.logout() }

    @Test
    fun everyButtonAndTransition() {
        shot("01-login")
        tap("Регистрация")
        enter("aisha", "123456")
        rule.onNodeWithText("Повторите пароль").performScrollTo().performTextInput("123456")
        scrollTap("Создать аккаунт")
        waitFor("Пароль не подходит")
        enter("aisha", "Kitap2026!")
        rule.onNodeWithText("Повторите пароль").performScrollTo().performTextReplacement("Kitap2026!")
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

        // группа книги: номер книги приходит в ChatViewModel из маршрута
        scrollTap("💬 Группа этой книги")
        tap("Присоединиться к обсуждению")
        rule.onNode(hasSetTextAction()).performTextInput("Сәлем!")
        tap("➤")
        waitFor("Сәлем!")
        shot("03b-chat")
        back()

        scrollTap("📖 Читать офлайн")
        waitFor("1 / ")
        tap("›"); tap("›"); waitFor("3 / ")
        tap("A+")
        shot("04-reader")
        back()
        scrollTap("Прочитал")
        rule.onNodeWithContentDescription("Оценка 5").performScrollTo().performClick()
        rule.onNodeWithText("Что понравилось?").performScrollTo().performTextInput("Очень мудрая книга")
        scrollTap("Сохранить отзыв")
        see("Обновить отзыв")
        back()
        waitFor("Искать книги")

        tap("Профиль"); see("@aisha")
        scrollTap("Изменить профиль")
        rule.onNodeWithText("О себе").performTextInput("Люблю классику и чай")
        tap("Сохранить")
        see("Люблю классику и чай")
        rule.onNode(hasText("Отзывы") and hasClickAction()).performScrollTo().performClick()
        see("Очень мудрая книга")
        shot("05a-reviews")
        rule.onNode(hasText("Уголок") and hasClickAction()).performScrollTo().performClick()
        rule.onNodeWithContentDescription("Украсить уголок").performScrollTo().performClick()
        see("Магазин украшений")
        shot("05-shop")
        rule.onNodeWithText("40").performClick()
        back()
        rule.onRoot().performTouchInput { swipeUp() }
        rule.waitForIdle()
        shot("06-corner")
        rule.onNodeWithContentDescription("Тёмная тема").performScrollTo().performClick()
        shot("06b-corner-dark")
        tap("Главная")
        shot("06c-main-dark")
        tap("Профиль")
        rule.onNodeWithContentDescription("Светлая тема").performScrollTo().performClick()
        rule.onNodeWithContentDescription("Добавить книгу").performScrollTo().performClick()
        see("Найти книгу")
        shot("07-search")
        rule.onNodeWithText("Добавить свою", substring = true).performClick()
        waitFor("Своя книга")
        shot("08-add")
        back()
        tap("Полки"); see("Мои полки")
        rule.onNodeWithContentDescription("Напоминать о чтении", substring = true).performClick()
        waitFor("Проверить напоминание")
        shot("09-shelves")
        tap("Проверить напоминание")
        val notifications = rule.activity.getSystemService(NotificationManager::class.java)
        rule.waitUntil(30_000) { notifications.activeNotifications.isNotEmpty() }
        shell("cmd statusbar expand-notifications")
        shot("09b-reminder")
        shell("cmd statusbar collapse")
        tap("Награды"); see("Мои награды"); shot("10-awards")

        // выход, неверный пароль, повторный вход: данные на месте
        tap("Профиль")
        scrollTap("Выйти")
        see("Войти")
        enter("aisha", "Wrong2026!")
        scrollTap("Войти")
        waitFor("Неверный логин или пароль")
        enter("Aisha", "Kitap2026!")
        scrollTap("Войти")
        waitFor("Искать книги")
        // 50 за книгу + 30 за первую книгу + 20 за первое сообщение − 40 за цветок
        rule.onAllNodesWithText("60").onFirst().assertExists()
        rule.activityRule.scenario.recreate()
        waitFor("Искать книги")
    }
}
