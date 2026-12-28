package kz.team.bookdiary

import android.app.Activity
import android.app.Instrumentation
import android.content.ContentValues
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.espresso.Espresso
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kz.team.bookdiary.model.AppData
import kz.team.bookdiary.model.Book
import kz.team.bookdiary.model.Shelf
import kz.team.bookdiary.ui.AppViewModel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.File

/** Нажимает кнопки, которых нет в FlowTest, и после каждой проверяет, что записалось в Room. */
class ButtonsTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app get() = rule.activity.application as BookDiaryApp
    private val vm by lazy { ViewModelProvider(rule.activity)[AppViewModel::class.java] }
    private val user = "buttons${System.currentTimeMillis()}"
    private val created = mutableListOf<Uri>()

    // Вместо системных окон (галерея, выбор файла, «Бөлісу») сразу возвращаем готовый ответ
    private var picked: Uri? = null
    private val opened = mutableListOf<String?>()
    private val monitor = object : Instrumentation.ActivityMonitor() {
        override fun onStartActivity(intent: Intent): Instrumentation.ActivityResult? {
            if (intent.component?.packageName == app.packageName) return null
            opened += intent.action
            return Instrumentation.ActivityResult(Activity.RESULT_OK, Intent().setData(picked))
        }
    }

    private fun tap(text: String) = rule.onNodeWithText(text).performClick()
    private fun scrollTap(text: String) = rule.onNodeWithText(text).performScrollTo().performClick()
    private fun tapIcon(description: String) = rule.onNodeWithContentDescription(description).performClick()
    private fun back() = tapIcon("Артқа")
    private fun waitFor(text: String) = rule.waitUntil(30_000) {
        rule.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    }

    /** Читает данные из Room, а не с экрана. */
    private fun stored(): AppData = runBlocking { app.storage.observe(user).first()!! }
    private fun waitStored(what: String, check: (AppData) -> Boolean) {
        runCatching { rule.waitUntil(10_000) { check(stored()) } }
            .onFailure { throw AssertionError("В Room не записалось: $what. Сейчас: ${stored()}") }
        rule.waitForIdle()
    }

    private fun put(change: (AppData) -> AppData) {
        runBlocking { app.storage.update(user, change) }
        rule.waitUntil(10_000) { vm.data.value == stored() }
        rule.waitForIdle()
    }

    private fun file(name: String, mime: String, write: (java.io.OutputStream) -> Unit): Uri {
        val table = if (mime.startsWith("image/")) MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        else MediaStore.Downloads.EXTERNAL_CONTENT_URI
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
        }
        val uri = app.contentResolver.insert(table, values)!!
        created += uri
        app.contentResolver.openOutputStream(uri)!!.use(write)
        return uri
    }

    private fun image() = file("$user.png", "image/png") {
        Bitmap.createBitmap(40, 40, Bitmap.Config.ARGB_8888).apply { eraseColor(0xFFCC3355.toInt()) }
            .compress(Bitmap.CompressFormat.PNG, 100, it)
    }

    @Before fun login() {
        shell("pm grant ${app.packageName} android.permission.POST_NOTIFICATIONS")
        rule.waitUntil(30_000) { !vm.authBusy.value }
        rule.runOnIdle {
            if (vm.user.value != null) vm.logout()
            vm.register(user, "Kitap2026!", "Kitap2026!")
        }
        waitFor("Кітап, автор іздеу")
        instrumentation.addMonitor(monitor)
    }

    @After fun clean() {
        instrumentation.removeMonitor(monitor)
        created.forEach { app.contentResolver.delete(it, null, null) }
        rule.activity.runOnUiThread { vm.logout() }
    }

    private fun shell(command: String) {
        val out = instrumentation.uiAutomation.executeShellCommand(command)
        ParcelFileDescriptor.AutoCloseInputStream(out).use { it.readBytes() }
    }

    /** Книга с числом страниц, но без текста: у неё на странице есть ползунок. */
    private fun openShelfBook() {
        val book = Book("my-paper", "Қағаз кітап", "Автор", 2000, 200)
        put { it.copy(books = it.books + (book.id to book), shelves = it.shelves + (book.id to Shelf.READING)) }
        tap("Сөрелер")
        rule.onNodeWithText("Қағаз кітап").performScrollTo().performClick()
        waitFor("200 беттің")
    }

    @Test fun bookPageButtons() {
        openShelfBook()
        tapIcon("Таңдаулыға")
        waitStored("избранное") { "my-paper" in it.favorites }
        tapIcon("Таңдаулыға")
        waitStored("снятое избранное") { "my-paper" !in it.favorites }

        rule.onNode(SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsActions.SetProgress))
            .performScrollTo().performTouchInput { click(center) }
        waitStored("страница") { (it.pagesRead["my-paper"] ?: 0) in 80..120 }

        scrollTap("Бөлісу")
        rule.waitForIdle()
        assertEquals(listOf(Intent.ACTION_CHOOSER), opened.toList())

        rule.onNodeWithContentDescription("Баға 4").performScrollTo().performClick()
        rule.onNode(isToggleable()).performScrollTo().performClick()
        scrollTap("Пікірді сақтау")
        waitStored("отзыв") { it.reviews?.get("my-paper")?.let { r -> r.rating == 4 && r.recommend } == true }
        scrollTap("Өшіру")
        waitStored("удаление отзыва") { it.reviews.orEmpty().isEmpty() }

        scrollTap("Оқыдым")
        waitStored("полка «Оқыдым»") { it.shelves["my-paper"] == Shelf.DONE && it.coins == 80 }
        scrollTap("Оқып жүрмін")
        waitStored("полка «Оқып жүрмін»") { it.shelves["my-paper"] == Shelf.READING && it.coins == 80 }
        scrollTap("Сөреден алу")
        waitStored("снятие с полки") { "my-paper" !in it.shelves }
    }

    @Test fun homeSearchAndReaderButtons() {
        tap("Таңдаулылар")
        waitFor("Жүрекшені басып")
        rule.onNodeWithText("Барлығы").performClick()
        rule.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasText("📖 Қазір оқуға болады"))
        rule.onNodeWithContentDescription("Таңдаулыға: Қара сөздер").performScrollTo().performClick()
        waitStored("избранное на главной") { "std-kara-soz" in it.favorites }

        rule.onAllNodesWithText("Қара сөздер").onFirst().performClick()
        scrollTap("📖 Офлайн оқу")
        waitFor("1 / ")
        tap("›")
        waitStored("вторая страница") { it.pagesRead["std-kara-soz"] == 2 }
        tap("‹")
        waitStored("первая страница") { it.pagesRead["std-kara-soz"] == 1 }
        tap("A+")
        tap("A−")
        rule.onNode(SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsActions.SetProgress))
            .performTouchInput { click(center) }
        waitStored("страница с ползунка") { (it.pagesRead["std-kara-soz"] ?: 0) > 5 }
        val page = stored().pagesRead.getValue("std-kara-soz")
        back()
        scrollTap("📖 Офлайн оқу")
        waitFor("$page / ") // книга открылась там, где остановились
        back()
        back()

        rule.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasText("Кітап, автор іздеу…"))
        tap("Кітап, автор іздеу…")
        rule.onNodeWithText("📖 Атауы").performTextInput("Abai")
        tap("Тазалау")
        rule.onNodeWithText("Abai").assertDoesNotExist()
        rule.onNodeWithText("Фэнтези", substring = true).performClick()
        rule.waitUntil(60_000) { rule.onAllNodesWithText("Фэнтези", substring = true).fetchSemanticsNodes().isEmpty() }
    }

    @Test fun profileShopAndShelfButtons() {
        put { it.copy(coins = 500) }
        tap("Профиль")
        picked = image()
        tap("Профильді өзгерту")
        tap("Аватар таңдау")
        waitStored("аватар") { it.avatarPath != null }
        rule.onNodeWithText("Аты").performTextReplacement("Айша")
        tap("Сақтау")
        waitStored("имя") { it.displayName == "Айша" }
        tap("Профильді өзгерту")
        tap("Бас тарту")

        tap("Реңк")
        rule.onAllNodes(hasClickAction() and hasAnyAncestor(isDialog()))[2].performClick()
        waitStored("цвет полки") { it.shelfColor == 2 }
        rule.onNodeWithText("＋ Стикер қосу").performScrollTo().performClick()
        waitStored("стикер") { it.stickerPaths?.size == 1 }
        assertTrue(File(stored().stickerPaths!!.single()).length() > 0)
        rule.onNodeWithText("×", substring = true).performScrollTo().performClick()
        waitStored("удаление стикера") { it.stickerPaths.orEmpty().isEmpty() }

        rule.onNodeWithContentDescription("Бұрышты безендіру").performScrollTo().performClick()
        tap("30")
        waitStored("покупка") { it.coins == 470 && "candle" in it.placed }
        tap("Алу")
        waitStored("украшение убрано") { "candle" in it.owned && "candle" !in it.placed }
        tap("Қою")
        waitStored("украшение возвращено") { "candle" in it.placed }
        back()

        tap("Сөрелер")
        tapIcon("Еске салу")
        waitStored("напоминание") { it.reminderOn == true }
        rule.onNodeWithText("Уақыты", substring = true).performClick()
        tap("Бас тарту")
        tap("Тексеру")
        val notifications = app.getSystemService(android.app.NotificationManager::class.java)
        rule.waitUntil(30_000) { notifications.activeNotifications.isNotEmpty() }
        tapIcon("Еске салу")
        waitStored("напоминание выключено") { it.reminderOn == false }
    }

    @Test fun ownBookIsAddedAndOpened() {
        picked = file("$user.txt", "text/plain") { it.write("Менің кітабымның мәтіні".toByteArray()) }
        tap("Кітап, автор іздеу…")
        rule.onNodeWithText("Өзіңіз қосыңыз", substring = true).performClick()
        rule.onNodeWithText("Кітап атауы *").performScrollTo().performTextInput("Өз кітабым")
        Espresso.closeSoftKeyboard()
        scrollTap("＋ Кітап файлын таңдау")
        waitFor("Файл тіркелді")
        scrollTap("Кітапханаға қосу")
        waitStored("своя книга") { data -> data.books.values.any { it.title == "Өз кітабым" && it.filePath != null } }
        waitFor("📖 Офлайн оқу")
        scrollTap("📖 Офлайн оқу")
        waitFor("Менің кітабымның мәтіні")
    }

    /** Клавиатура не должна закрывать поле отзыва, а поворот — результаты поиска. */
    @Test fun keyboardAndLandscape() {
        openShelfBook()
        rule.onNodeWithText("Не ұнады?").performScrollTo().performClick()
        Thread.sleep(2500)
        shell("screencap -p /data/local/tmp/shots/16-review-keyboard.png")
        Espresso.closeSoftKeyboard()
        back()
        tap("Басты")
        tap("Кітап, автор іздеу…")
        try {
            instrumentation.uiAutomation.setRotation(android.app.UiAutomation.ROTATION_FREEZE_90)
            waitFor("Тазалау")
            Thread.sleep(2500)
            shell("screencap -p /data/local/tmp/shots/17-search-landscape.png")
        } finally {
            instrumentation.uiAutomation.setRotation(android.app.UiAutomation.ROTATION_FREEZE_0)
            instrumentation.uiAutomation.setRotation(android.app.UiAutomation.ROTATION_UNFREEZE)
        }
        waitFor("Тазалау")
    }
}
