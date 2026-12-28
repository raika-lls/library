package kz.team.bookdiary.data

import android.net.Uri
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kz.team.bookdiary.model.AppData

/**
 * Аккаунт и данные пользователя — единственный источник правды для всех экранов.
 * Экран читает только из базы: действие меняет Room, а Room через Flow обновляет data.
 * Все ViewModel читают один и тот же data, поэтому экраны не расходятся между собой.
 */
interface UserRepository {
    /** Кто вошёл сейчас (null — никто). */
    val user: StateFlow<String?>
    val data: StateFlow<AppData>

    /** false, пока база ещё не прочитана: экран в это время показывает заставку. */
    val ready: StateFlow<Boolean>

    /** Возвращают текст ошибки или null. */
    suspend fun register(name: String, password: String): String?
    suspend fun login(name: String, password: String): String?
    fun logout()

    /** Записывает изменение в базу; новое значение [data] приходит уже из неё. */
    fun update(change: (AppData) -> AppData)

    /** Копируют выбранный файл внутрь приложения; null — не получилось. */
    suspend fun importBook(uri: Uri): Pair<String, String>?
    suspend fun importCover(uri: Uri): String?
    suspend fun importSticker(uri: Uri): String?
}

class LocalUserRepository(
    private val storage: AppStorage,
    private val scope: CoroutineScope,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : UserRepository {
    // Изменяемые потоки закрыты (private), наружу отдаётся только StateFlow
    private val _user = MutableStateFlow<String?>(null)
    override val user: StateFlow<String?> = _user.asStateFlow()

    private val _data = MutableStateFlow(AppData())
    override val data: StateFlow<AppData> = _data.asStateFlow()

    private val _ready = MutableStateFlow(false)
    override val ready: StateFlow<Boolean> = _ready.asStateFlow()

    private val session = MutableStateFlow(storage.user)

    init {
        scope.launch {
            withContext(io) { storage.prepare() }
            // collectLatest: сменился пользователь — старая подписка на базу отменяется
            session.collectLatest { name ->
                if (name == null) show(null, AppData())
                else storage.observe(name).collect { data -> if (data == null) logout() else show(name, data) }
            }
        }
    }

    private fun show(name: String?, data: AppData) {
        _data.value = data // раньше имени: экран не успеет показать чужие или пустые данные
        _user.value = name
        _ready.value = true
    }

    override suspend fun register(name: String, password: String) = enter { storage.register(name, password) }
    override suspend fun login(name: String, password: String) = enter { storage.login(name, password) }

    private suspend fun enter(action: suspend () -> String?): String? {
        // Хеширование пароля идёт не на главном потоке
        val error = withContext(io) { action() }
        if (error == null) session.value = storage.user
        return error
    }

    override fun logout() {
        storage.logout()
        session.value = null
    }

    override fun update(change: (AppData) -> AppData) {
        val name = _user.value ?: return
        scope.launch { storage.update(name, change) }
    }

    override suspend fun importBook(uri: Uri) = withContext(io) { storage.copyBookFile(uri) }
    override suspend fun importCover(uri: Uri) = withContext(io) { storage.copyCover(uri) }
    override suspend fun importSticker(uri: Uri) = withContext(io) { storage.copySticker(uri) }
}
