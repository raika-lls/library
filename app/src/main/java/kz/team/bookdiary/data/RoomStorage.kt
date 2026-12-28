package kz.team.bookdiary.data

import android.content.Context
import android.content.SharedPreferences
import androidx.room.withTransaction
import com.google.gson.Gson
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kz.team.bookdiary.data.db.AppDatabase
import kz.team.bookdiary.data.db.UserEntity
import kz.team.bookdiary.data.db.UserWithData
import kz.team.bookdiary.data.db.toAppData
import kz.team.bookdiary.data.db.toRows
import kz.team.bookdiary.model.AppData
import kz.team.bookdiary.model.Auth

/**
 * Аккаунты и данные пользователей в Room. В SharedPreferences остаётся только имя вошедшего.
 * Нечитаемые записи остаются в старом хранилище для восстановления.
 */
class RoomStorage(
    private val db: AppDatabase,
    private val prefs: SharedPreferences,
    files: FileStore,
) : AppStorage, FileStore by files {
    constructor(context: Context, db: AppDatabase) :
        this(db, context.getSharedPreferences("bookdiary", Context.MODE_PRIVATE), DeviceFiles(context))

    private val dao = db.users()

    override var user: String? = prefs.getString("user", null)
        private set

    override fun observe(name: String): Flow<AppData?> =
        dao.observe(name).map { it?.toAppData() }.distinctUntilChanged()

    override suspend fun others(name: String) =
        dao.others(name).associate { it.user.name to it.toAppData() }

    /** Чтение и запись в одной транзакции: два изменения подряд не затирают друг друга. */
    override suspend fun update(name: String, change: (AppData) -> AppData) = db.withTransaction {
        val old = dao.load(name) ?: return@withTransaction
        dao.replace(old, change(old.toAppData()).toRows(old.user))
    }

    override suspend fun register(name: String, password: String): String? {
        val id = Auth.key(name)
        if (prefs.contains("password:$id") || dao.find(id) != null) return "Бұл никнейм немесе нөмір тіркелген"
        // Первый аккаунт получает то, что было в приложении до появления входа
        val initial = oldData("data") ?: return "Ескі деректерді оқу мүмкін болмады"
        create(id, Auth.hash(password), initial)
        prefs.edit().remove("data").apply()
        enter(id)
        return null
    }

    override suspend fun login(name: String, password: String): String? {
        val id = Auth.key(name)
        val stored = dao.find(id)?.passwordHash
        if (stored == null || !Auth.verify(password, stored)) return "Логин немесе құпиясөз қате"
        enter(id)
        return null
    }

    override fun logout() {
        prefs.edit().remove("user").apply()
        user = null
    }

    private fun enter(id: String) {
        prefs.edit().putString("user", id).apply()
        user = id
    }

    private suspend fun create(name: String, hash: String, data: AppData) = db.withTransaction {
        val row = UserEntity(name, hash)
        dao.insert(row)
        dao.replace(EMPTY.copy(user = row), data.toRows(row))
    }

    /**
     * Раньше всё лежало в SharedPreferences одним JSON. При подключении Room
     * аккаунты переносятся в Room, а старая запись удаляется только после успешного переноса.
     */
    override suspend fun prepare() {
        val names = prefs.all.keys.filter { it.startsWith("password:") }.map { it.removePrefix("password:") }
        for (name in names) {
            val hash = prefs.getString("password:$name", null) ?: continue
            val data = oldData("data:$name") ?: continue
            val imported = db.withTransaction {
                val existing = dao.load(name)
                if (existing == null) {
                    create(name, hash, data)
                    true
                } else {
                    // При конфликте оставляем исходную копию, не перезаписывая Room.
                    existing.user.passwordHash == hash && existing.toAppData() == data
                }
            }
            if (imported) prefs.edit().remove("password:$name").remove("data:$name").apply()
        }
    }

    private fun oldData(key: String): AppData? {
        val json = prefs.getString(key, null) ?: return AppData()
        return runCatching {
            val data = Gson().fromJson(json, AppData::class.java)
            // Проверяем также структуру вложенных полей до начала записи.
            data.toRows(EMPTY.user).toAppData()
        }.getOrNull()
    }

    private companion object {
        val EMPTY = UserWithData(
            UserEntity("", ""), emptyList(), emptyList(), emptyList(),
            emptyList(), emptyList(), emptyList(), emptyList(),
        )
    }
}
