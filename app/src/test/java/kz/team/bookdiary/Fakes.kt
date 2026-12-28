package kz.team.bookdiary

import android.net.Uri
import kotlinx.coroutines.delay
import kz.team.bookdiary.data.AppStorage
import kz.team.bookdiary.model.AppData
import kz.team.bookdiary.model.Book
import kz.team.bookdiary.model.BookSource

/** Поддельный интернет: тест сам решает, что «ответит сервер», и видит, какие запросы пришли. */
class FakeSource : BookSource {
    /** Время ответа в миллисекундах (виртуальное: тест на самом деле не ждёт). */
    var delayMs = 0L
    var answer: (title: String) -> List<Book> = { emptyList() }
    val requests = mutableListOf<String>()

    override suspend fun search(title: String, author: String, subject: String): List<Book> {
        requests += "$title|$author|$subject"
        delay(delayMs)
        return answer(title)
    }

    override suspend fun description(bookId: String): String? = null
}

/** Поддельное хранилище: держит данные в памяти вместо телефона. */
class FakeStorage(private var data: AppData = AppData()) : AppStorage {
    override var user: String? = "test"
        private set

    override fun load() = data
    override fun save(data: AppData) { this.data = data }
    override fun register(name: String, password: String): String? = null
    override fun login(name: String, password: String): String? = null
    override fun logout() { user = null }
    override fun copyBookFile(uri: Uri): Pair<String, String>? = null
    override fun copyCover(uri: Uri): String? = null
    override fun copySticker(uri: Uri): String? = null
}
