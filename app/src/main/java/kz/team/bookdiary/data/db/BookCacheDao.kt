package kz.team.bookdiary.data.db

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert

/** Результаты поиска, сохранённые на телефоне: по ним поиск работает без интернета. */
@Dao
interface BookCacheDao {
    @Query("SELECT `query` FROM cached_searches WHERE instr(`query`, :prefix) = 1 " +
        "ORDER BY savedAt DESC, rowid DESC LIMIT 1")
    suspend fun latest(prefix: String): String?

    @Query("SELECT savedAt FROM cached_searches WHERE `query` = :query")
    suspend fun savedAt(query: String): Long?

    @Query(
        "SELECT cached_books.* FROM cached_books " +
            "JOIN search_results ON search_results.bookId = cached_books.id " +
            "WHERE search_results.`query` = :query ORDER BY search_results.position",
    )
    suspend fun find(query: String): List<CachedBookEntity>

    @Query("SELECT * FROM cached_books")
    suspend fun all(): List<CachedBookEntity>

    @Query("SELECT * FROM cached_books WHERE id IN (:ids)")
    suspend fun byIds(ids: List<String>): List<CachedBookEntity>

    @Query("SELECT description FROM cached_books WHERE id = :id")
    suspend fun description(id: String): String?

    @Query("UPDATE cached_books SET description = :text WHERE id = :id")
    suspend fun saveDescription(id: String, text: String)

    @Upsert suspend fun saveSearch(search: CachedSearchEntity)
    @Upsert suspend fun saveBooks(books: List<CachedBookEntity>)
    @Upsert suspend fun saveResults(results: List<SearchResultEntity>)

    @Query("DELETE FROM search_results WHERE `query` = :query")
    suspend fun deleteResults(query: String)

    @Query("DELETE FROM cached_searches WHERE savedAt < :time")
    suspend fun deleteSearchesBefore(time: Long): Int

    @Query("DELETE FROM cached_books WHERE id NOT IN (SELECT bookId FROM search_results)")
    suspend fun deleteUnusedBooks(): Int

    @Transaction
    suspend fun save(search: CachedSearchEntity, books: List<CachedBookEntity>) {
        // В ответе поиска описаний нет: уже скачанные не теряем
        val known = byIds(books.map { it.book.id }).associate { it.book.id to it.book.description }
        saveSearch(search)
        saveBooks(books.map { CachedBookEntity(it.book.copy(description = it.book.description ?: known[it.book.id])) })
        deleteResults(search.query)
        saveResults(books.mapIndexed { i, it -> SearchResultEntity(search.query, it.book.id, i) })
    }

    /** Удаляет старые запросы и книги, на которые больше никто не ссылается. */
    @Transaction
    suspend fun deleteOlderThan(time: Long): Int {
        deleteSearchesBefore(time) // строки search_results удалит CASCADE
        return deleteUnusedBooks()
    }
}
