package kz.team.bookdiary.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface UserDao {
    /** Flow: после любой записи в эти таблицы Room сам присылает новое значение (лекция 13). */
    @Transaction
    @Query("SELECT * FROM users WHERE name = :name")
    fun observe(name: String): Flow<UserWithData?>

    @Transaction
    @Query("SELECT * FROM users WHERE name = :name")
    suspend fun load(name: String): UserWithData?

    @Query("SELECT * FROM users WHERE name = :name")
    suspend fun find(name: String): UserEntity?

    @Transaction
    @Query("SELECT * FROM users WHERE name != :name ORDER BY name")
    suspend fun others(name: String): List<UserWithData>

    @Insert suspend fun insert(user: UserEntity)
    @Update suspend fun update(user: UserEntity)

    @Delete suspend fun deleteFriends(rows: List<FriendEntity>)
    @Upsert suspend fun saveFriends(rows: List<FriendEntity>)
    @Delete suspend fun deleteBooks(rows: List<BookEntity>)
    @Upsert suspend fun saveBooks(rows: List<BookEntity>)
    @Delete suspend fun deleteProgress(rows: List<ProgressEntity>)
    @Upsert suspend fun saveProgress(rows: List<ProgressEntity>)
    @Delete suspend fun deleteReviews(rows: List<ReviewEntity>)
    @Upsert suspend fun saveReviews(rows: List<ReviewEntity>)
    @Delete suspend fun deleteMessages(rows: List<MessageEntity>)
    @Upsert suspend fun saveMessages(rows: List<MessageEntity>)
    @Delete suspend fun deleteDecorations(rows: List<DecorationEntity>)
    @Upsert suspend fun saveDecorations(rows: List<DecorationEntity>)
    @Delete suspend fun deleteAchievements(rows: List<AchievementEntity>)
    @Upsert suspend fun saveAchievements(rows: List<AchievementEntity>)
    @Delete suspend fun deleteStickers(rows: List<StickerEntity>)
    @Upsert suspend fun saveStickers(rows: List<StickerEntity>)

    /** Записывает только изменившиеся строки. Транзакция: сохранится либо всё, либо ничего. */
    @Transaction
    suspend fun replace(old: UserWithData, fresh: UserWithData) {
        if (old.user != fresh.user) update(fresh.user)
        change(old.friends, fresh.friends, ::deleteFriends, ::saveFriends)
        change(old.books, fresh.books, ::deleteBooks, ::saveBooks)
        change(old.progress, fresh.progress, ::deleteProgress, ::saveProgress)
        change(old.reviews, fresh.reviews, ::deleteReviews, ::saveReviews)
        change(old.messages, fresh.messages, ::deleteMessages, ::saveMessages)
        change(old.decorations, fresh.decorations, ::deleteDecorations, ::saveDecorations)
        change(old.achievements, fresh.achievements, ::deleteAchievements, ::saveAchievements)
        change(old.stickers, fresh.stickers, ::deleteStickers, ::saveStickers)
    }
}

private suspend fun <T> change(
    old: List<T>,
    fresh: List<T>,
    delete: suspend (List<T>) -> Unit,
    save: suspend (List<T>) -> Unit,
) {
    val gone = old - fresh.toSet()
    val added = fresh - old.toSet()
    if (gone.isNotEmpty()) delete(gone)
    if (added.isNotEmpty()) save(added)
}
