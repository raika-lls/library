package kz.team.bookdiary.data.db

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * База данных приложения. SQLite хранит таблицы в файле bookdiary.db,
 * а Room проверяет SQL при сборке и превращает строки таблиц в объекты Kotlin.
 * При изменении таблиц нужно увеличить version и добавить Migration, схемы лежат в app/schemas.
 */
@Database(
    version = 3,
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3)],
    entities = [
        UserEntity::class, FriendEntity::class, BookEntity::class, ProgressEntity::class, ReviewEntity::class,
        MessageEntity::class, DecorationEntity::class, AchievementEntity::class, StickerEntity::class,
        ProfileEntity::class, CachedSearchEntity::class, CachedBookEntity::class, SearchResultEntity::class,
    ],
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun users(): UserDao
    abstract fun profiles(): ProfileDao
    abstract fun cache(): BookCacheDao

    companion object {
        fun open(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "bookdiary.db").build()
    }
}
