package kz.team.bookdiary

import android.util.Log
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.espresso.Espresso
import org.junit.Rule
import org.junit.Test

class FlowTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private fun tap(text: String) = rule.onNodeWithText(text).performClick()
    private fun scrollTap(text: String) = rule.onNodeWithText(text).performScrollTo().performClick()
    private fun see(text: String) = rule.onNodeWithText(text).assertExists()
    private fun back() = rule.onNodeWithContentDescription("Назад").performClick()

    @Test
    fun everyButtonAndTransition() {
        // вкладки
        tap("Поиск"); see("Найти книгу")
        tap("Полки"); see("Мои полки")
        tap("Награды"); see("Мои награды")
        tap("Уголок"); see("Мой уголок")

        // магазин и назад, затем вкладки после магазина
        rule.onNodeWithContentDescription("Украсить уголок").performClick(); see("Магазин украшений")
        back(); see("Мой уголок")

        // плюс и своя книга
        rule.onNodeWithContentDescription("Добавить книгу").performClick(); see("Найти книгу")
        tap("➕ Нет нужной книги? Добавить свою"); see("Своя книга")
        rule.onNodeWithText("Название").performTextInput("Тест")
        Espresso.closeSoftKeyboard()
        scrollTap("Поставить на полку")
        see("О книге")

        scrollTap("Прочитал")
        rule.waitForIdle()
        scrollTap("💬 Группа этой книги"); see("Группа книги")
        tap("Присоединиться к обсуждению")
        rule.onNode(hasSetTextAction()).performTextInput("Привет")
        tap("➤"); see("Привет")
        Espresso.closeSoftKeyboard()
        back(); see("О книге")
        scrollTap("Читаю"); scrollTap("Прочитал")
        scrollTap("Убрать с полки"); scrollTap("Прочитал")
        back(); see("Найти книгу")

        tap("Полки"); see("Прочитал (1)")
        tap("Награды"); see("Мои награды")
        tap("Уголок")
        see("🪙 100")
        rule.onNodeWithContentDescription("Украсить уголок").performClick()
        rule.onNodeWithText("🪙 30").performClick()
        see("Убрать"); rule.onAllNodesWithText("🪙 70").onFirst().assertExists()
        tap("Убрать"); tap("Поставить")

        // поворот / пересоздание: данные и экран на месте
        rule.activityRule.scenario.recreate()
        rule.onAllNodesWithText("🪙 70").onFirst().assertExists()
        back(); see("Мой уголок")

        // настоящий поиск: результат или понятная ошибка, без падения
        tap("Поиск")
        scrollTap("🧙 Фэнтези")
        rule.waitUntil(60_000) {
            rule.onAllNodes(hasText("⭐", substring = true) or hasText("Повторить") or hasText("🤷", substring = true))
                .fetchSemanticsNodes().isNotEmpty()
        }
        val rated = rule.onAllNodes(hasText("⭐", substring = true)).fetchSemanticsNodes()
        Log.i("QA", "SEARCH rated results: ${rated.size}")
        if (rated.isNotEmpty()) {
            rule.onAllNodes(hasText("⭐", substring = true))[0].performClick()
            see("О книге")
            rule.waitUntil(60_000) {
                rule.onAllNodes(hasText("Загружаю описание…")).fetchSemanticsNodes().isEmpty()
            }
            Log.i("QA", "SEARCH details opened")
            back()
        }
    }
}
