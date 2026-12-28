package kz.team.bookdiary.data

import kz.team.bookdiary.data.db.BookCacheDao
import kz.team.bookdiary.data.db.CachedBookEntity
import kz.team.bookdiary.data.db.CachedSearchEntity
import kz.team.bookdiary.model.Book

/** Сохранённые результаты поиска. */
interface BookCache {
    /** null — по этому запросу ничего не сохранено. */
    suspend fun latest(prefix: String): SavedSearch?
    suspend fun find(query: String): SavedSearch?
    suspend fun save(query: String, books: List<Book>)
    suspend fun description(id: String): String?
    suspend fun saveDescription(id: String, text: String)
    suspend fun all(): List<Book>

    /** Удаляет то, что старше [days] дней. Возвращает число удалённых книг. */
    suspend fun deleteOlderThan(days: Int): Int
}

data class SavedSearch(val books: List<Book>, val savedAt: Long)

class RoomBookCache(
    private val dao: BookCacheDao,
    private val now: () -> Long = System::currentTimeMillis,
) : BookCache {
    override suspend fun latest(prefix: String) = dao.latest(prefix)?.let { find(it) }

    override suspend fun find(query: String): SavedSearch? {
        val savedAt = dao.savedAt(query) ?: return null
        return SavedSearch(dao.find(query).map { it.book }, savedAt)
    }

    override suspend fun save(query: String, books: List<Book>) =
        dao.save(CachedSearchEntity(query, now()), books.map(::CachedBookEntity))

    override suspend fun description(id: String) = dao.description(id)
    override suspend fun saveDescription(id: String, text: String) = dao.saveDescription(id, text)
    override suspend fun all() = dao.all().map { it.book }
    override suspend fun deleteOlderThan(days: Int) = dao.deleteOlderThan(now() - days * DAY_MS)

    private companion object {
        const val DAY_MS = 24 * 60 * 60 * 1000L
    }
}
