package kz.team.bookdiary.data.db

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/** Просмотренный профиль не является аккаунтом на этом устройстве или заявкой в друзья. */
@Entity(
    tableName = "cached_profiles",
    primaryKeys = ["owner", "profileId"],
    foreignKeys = [ForeignKey(UserEntity::class, ["name"], ["owner"], ForeignKey.CASCADE)],
)
data class ProfileEntity(
    val owner: String,
    val profileId: String,
    val displayName: String?,
    val bio: String?,
    val avatarUrl: String?,
    val libraryJson: String,
)

@Dao
interface ProfileDao {
    @Upsert suspend fun save(rows: List<ProfileEntity>)

    @Query("SELECT * FROM cached_profiles WHERE owner = :owner ORDER BY profileId")
    fun observe(owner: String): Flow<List<ProfileEntity>>
}
