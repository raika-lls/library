package kz.team.bookdiary

import android.net.Uri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kz.team.bookdiary.data.AppStorage
import kz.team.bookdiary.data.BookCache
import kz.team.bookdiary.data.LocalUserRepository
import kz.team.bookdiary.data.SavedSearch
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

/** Поддельное хранилище: аккаунты и данные лежат в памяти вместо базы. */
class FakeStorage(override var user: String? = "aisha") : AppStorage {
    private val passwords = mutableMapOf("aisha" to "secret123")
    private val saved = MutableStateFlow(mapOf("aisha" to AppData()))

    /** Что сейчас лежит «в базе». */
    fun load(): AppData = saved.value[user] ?: AppData()

    override suspend fun prepare() = Unit
    override fun observe(name: String): Flow<AppData?> = saved.map { it[name] }
    override suspend fun update(name: String, change: (AppData) -> AppData) =
        saved.update { it + (name to change(it[name] ?: AppData())) }

    override suspend fun register(name: String, password: String): String? {
        if (name in passwords) return "Такое имя уже занято"
        passwords[name] = password
        saved.update { it + (name to AppData()) }
        user = name
        return null
    }

    override suspend fun login(name: String, password: String): String? {
        if (passwords[name] != password) return "Неверный логин или пароль"
        user = name
        return null
    }

    override fun logout() { user = null }
    override fun copyBookFile(uri: Uri): Pair<String, String>? = null
    override fun copyCover(uri: Uri): String? = null
    override fun copySticker(uri: Uri): String? = null
}

/** Поддельный кэш поиска. */
class FakeCache : BookCache {
    val saved = mutableMapOf<String, List<Book>>()
    override suspend fun find(query: String) = saved[query]?.let { SavedSearch(it, savedAt = 0) }
    override suspend fun save(query: String, books: List<Book>) { saved[query] = books }
    override suspend fun saveDescription(id: String, text: String) {
        saved.replaceAll { _, books -> books.map { if (it.id == id) it.copy(description = text) else it } }
    }
    override suspend fun all() = saved.values.flatten()
    override suspend fun deleteOlderThan(days: Int) = 0
}

/** Репозиторий выполняет записи сразу, без ожидания: так тест читается по порядку. */
@OptIn(ExperimentalCoroutinesApi::class)
fun testUsers(storage: AppStorage, main: MainDispatcherRule) = LocalUserRepository(
    storage, CoroutineScope(UnconfinedTestDispatcher(main.dispatcher.scheduler)), main.dispatcher,
).also { main.dispatcher.scheduler.runCurrent() }

class FakeReminders : ReminderScheduler {
    var tests = 0
    override fun schedule() = Unit
    override fun cancel() = Unit
    override fun runNow() { tests++ }
}
