package kz.team.bookdiary

import android.net.Uri
import kotlinx.coroutines.delay
import kz.team.bookdiary.data.AppStorage
import kz.team.bookdiary.model.AppData
import kz.team.bookdiary.model.Book
import kz.team.bookdiary.model.BookSource
import kz.team.bookdiary.reminder.ReminderScheduler

/** Поддельный интернет: тест сам решает, что «ответит сервер», и видит, какие запросы пришли. */
class FakeSource : BookSource {
    /** Время ответа в миллисекундах (виртуальное: тест на самом деле не ждёт). */
    var delayMs = 0L
    var answer: (title: String) -> List<Book> = { emptyList() }
    var descriptionAnswer: () -> String? = { null }
    val requests = mutableListOf<String>()

    override suspend fun search(title: String, author: String, subject: String): List<Book> {
        requests += "$title|$author|$subject"
        delay(delayMs)
        return answer(title)
    }

    override suspend fun description(bookId: String): String? {
        delay(delayMs)
        return descriptionAnswer()
    }
}

/** Поддельное хранилище: аккаунты и данные лежат в памяти вместо телефона. */
class FakeStorage(override var user: String? = "aisha") : AppStorage {
    private val passwords = mutableMapOf("aisha" to "secret123")
    private val saved = mutableMapOf<String, AppData>()

    override fun load() = saved[user] ?: AppData()
    override fun save(data: AppData) { user?.let { saved[it] = data } }

    override fun register(name: String, password: String): String? {
        if (name in passwords) return "Такое имя уже занято"
        passwords[name] = password
        user = name
        return null
    }

    override fun login(name: String, password: String): String? {
        if (passwords[name] != password) return "Неверный логин или пароль"
        user = name
        return null
    }

    override fun logout() { user = null }
    override fun copyBookFile(uri: Uri): Pair<String, String>? = null
    override fun copyCover(uri: Uri): String? = null
    override fun copySticker(uri: Uri): String? = null
}

class FakeReminders : ReminderScheduler {
    var tests = 0
    override fun schedule() = Unit
    override fun cancel() = Unit
    override fun runNow() { tests++ }
}
