package kz.team.bookdiary.data.db

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import kz.team.bookdiary.model.Book
import kz.team.bookdiary.model.Shelf

// Личные таблицы. Во всех есть userName: у каждого пользователя свои строки.
// CASCADE: если удалить пользователя, SQLite сам удалит его книги, отзывы и сообщения.

/** Аккаунт и настройки. Пароль хранится только в виде хеша. */
@Entity(tableName = "users")
data class UserEntity(
    @PrimaryKey val name: String,
    val passwordHash: String,
    val coins: Int = 0,
    val shelfColor: Int = 0,
    val language: String = "ru",
    val displayName: String? = null,
    val bio: String? = null,
    val avatarPath: String? = null,
    @ColumnInfo(defaultValue = "0") val reminderOn: Boolean = false,
    @ColumnInfo(defaultValue = "20") val reminderHour: Int = 20,
    @ColumnInfo(defaultValue = "0") val reminderMinute: Int = 0,
)

/** Книга, которую пользователь добавил, отметил или начал читать. */
@Entity(
    tableName = "books",
    primaryKeys = ["userName", "id"],
    foreignKeys = [ForeignKey(UserEntity::class, ["name"], ["userName"], ForeignKey.CASCADE)],
)
data class BookEntity(val userName: String, @Embedded val book: Book)

/** Что пользователь сделал с книгой: полка, страница, избранное, награда, группа. */
@Entity(
    tableName = "book_progress",
    primaryKeys = ["userName", "bookId"],
    foreignKeys = [ForeignKey(UserEntity::class, ["name"], ["userName"], ForeignKey.CASCADE)],
)
data class ProgressEntity(
    val userName: String,
    val bookId: String,
    /** Порядок, в котором книги стоят на полке. */
    val position: Int,
    val shelf: Shelf?,
    val page: Int?,
    val favorite: Boolean,
    val rewarded: Boolean,
    val joinedChat: Boolean,
)

@Entity(
    tableName = "reviews",
    primaryKeys = ["userName", "bookId"],
    foreignKeys = [ForeignKey(UserEntity::class, ["name"], ["userName"], ForeignKey.CASCADE)],
)
data class ReviewEntity(
    val userName: String,
    val bookId: String,
    val position: Int,
    val rating: Int,
    val text: String,
    val recommend: Boolean,
)

@Entity(
    tableName = "messages",
    primaryKeys = ["userName", "bookId", "position"],
    foreignKeys = [ForeignKey(UserEntity::class, ["name"], ["userName"], ForeignKey.CASCADE)],
)
data class MessageEntity(
    val userName: String,
    val bookId: String,
    val position: Int,
    val author: String,
    val text: String,
    val mine: Boolean,
)

/** Купленное украшение; placed — стоит ли оно сейчас в уголке. */
@Entity(
    tableName = "decorations",
    primaryKeys = ["userName", "itemId"],
    foreignKeys = [ForeignKey(UserEntity::class, ["name"], ["userName"], ForeignKey.CASCADE)],
)
data class DecorationEntity(val userName: String, val itemId: String, val placed: Boolean)

@Entity(
    tableName = "achievements",
    primaryKeys = ["userName", "achievementId"],
    foreignKeys = [ForeignKey(UserEntity::class, ["name"], ["userName"], ForeignKey.CASCADE)],
)
data class AchievementEntity(val userName: String, val achievementId: String)

@Entity(
    tableName = "stickers",
    primaryKeys = ["userName", "path"],
    foreignKeys = [ForeignKey(UserEntity::class, ["name"], ["userName"], ForeignKey.CASCADE)],
)
data class StickerEntity(val userName: String, val path: String, val position: Int)

@Entity(
    tableName = "friends",
    primaryKeys = ["userName", "friendId"],
    foreignKeys = [ForeignKey(UserEntity::class, ["name"], ["userName"], ForeignKey.CASCADE)],
)
data class FriendEntity(val userName: String, val friendId: String)

/** Пользователь и все его строки из других таблиц: Room собирает их одним запросом. */
data class UserWithData(
    @Embedded val user: UserEntity,
    @Relation(parentColumn = "name", entityColumn = "userName") val books: List<BookEntity>,
    @Relation(parentColumn = "name", entityColumn = "userName") val progress: List<ProgressEntity>,
    @Relation(parentColumn = "name", entityColumn = "userName") val reviews: List<ReviewEntity>,
    @Relation(parentColumn = "name", entityColumn = "userName") val messages: List<MessageEntity>,
    @Relation(parentColumn = "name", entityColumn = "userName") val decorations: List<DecorationEntity>,
    @Relation(parentColumn = "name", entityColumn = "userName") val achievements: List<AchievementEntity>,
    @Relation(parentColumn = "name", entityColumn = "userName") val stickers: List<StickerEntity>,
    @Relation(parentColumn = "name", entityColumn = "userName") val friends: List<FriendEntity> = emptyList(),
)

// Кэш поиска: общий для всех, его в любой момент можно удалить и скачать заново.

@Entity(tableName = "cached_searches")
data class CachedSearchEntity(@PrimaryKey val query: String, val savedAt: Long)

@Entity(tableName = "cached_books", primaryKeys = ["id"])
data class CachedBookEntity(@Embedded val book: Book)

/** Связь «многие ко многим»: одна книга может найтись по разным запросам. */
@Entity(
    tableName = "search_results",
    primaryKeys = ["query", "bookId"],
    foreignKeys = [
        ForeignKey(CachedSearchEntity::class, ["query"], ["query"], ForeignKey.CASCADE),
        ForeignKey(CachedBookEntity::class, ["id"], ["bookId"], ForeignKey.CASCADE),
    ],
    indices = [Index("bookId")],
)
data class SearchResultEntity(val query: String, val bookId: String, val position: Int)
