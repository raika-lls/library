package kz.team.bookdiary.data

import android.net.Uri
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import kz.team.bookdiary.model.AppData

/**
 * Аккаунт и данные пользователя — единственный источник правды для всех экранов.
 * Все ViewModel читают один и тот же data, поэтому экраны не расходятся между собой.
 */
interface UserRepository {
    /** Кто вошёл сейчас (null — никто). */
    val user: StateFlow<String?>
    val data: StateFlow<AppData>

    /** Возвращают текст ошибки или null. */
    suspend fun register(name: String, password: String): String?
    suspend fun login(name: String, password: String): String?
    fun logout()

    /** Меняет данные и сразу сохраняет их. */
    fun update(change: (AppData) -> AppData)

    /** Копируют выбранный файл внутрь приложения; null — не получилось. */
    suspend fun importBook(uri: Uri): Pair<String, String>?
    suspend fun importCover(uri: Uri): String?
    suspend fun importSticker(uri: Uri): String?
}

class LocalUserRepository(
    private val storage: AppStorage,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : UserRepository {
    // Изменяемый поток закрыт (private), наружу отдаётся только StateFlow
    private val _user = MutableStateFlow(storage.user)
    override val user: StateFlow<String?> = _user.asStateFlow()

    private val _data = MutableStateFlow(storage.load())
    override val data: StateFlow<AppData> = _data.asStateFlow()

    override suspend fun register(name: String, password: String) = enter { storage.register(name, password) }
    override suspend fun login(name: String, password: String) = enter { storage.login(name, password) }

    private suspend fun enter(action: () -> String?): String? {
        // Хеширование пароля идёт не на главном потоке
        val error = withContext(io) { action() }
        if (error == null) {
            _data.value = storage.load()
            _user.value = storage.user
        }
        return error
    }

    override fun logout() {
        storage.logout()
        _user.value = null
        _data.value = AppData()
    }

    override fun update(change: (AppData) -> AppData) {
        _data.update(change)
        storage.save(_data.value)
    }

    override suspend fun importBook(uri: Uri) = withContext(io) { storage.copyBookFile(uri) }
    override suspend fun importCover(uri: Uri) = withContext(io) { storage.copyCover(uri) }
    override suspend fun importSticker(uri: Uri) = withContext(io) { storage.copySticker(uri) }
}
