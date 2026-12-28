package kz.team.bookdiary.data

import android.net.Uri
import kotlinx.coroutines.flow.Flow
import kz.team.bookdiary.model.AppData
import kz.team.bookdiary.model.Person

/** Копирует выбранный файл внутрь приложения; null — не получилось. */
interface FileStore {
    fun copyBookFile(uri: Uri): Pair<String, String>?
    fun copyCover(uri: Uri): String?
    fun copySticker(uri: Uri): String?
}

/** Контракт хранилища: тот, кто им пользуется, не знает, что внутри Room. */
interface AppStorage : FileStore {
    /** Кто вошёл сейчас (null — никто). */
    val user: String?

    /** Вызывается один раз при запуске, до первого чтения. */
    suspend fun prepare()

    /** Данные пользователя: новое значение приходит после каждой записи; null — такого пользователя нет. */
    fun observe(name: String): Flow<AppData?>
    fun profiles(owner: String): Flow<Map<String, AppData>>
    suspend fun saveProfiles(owner: String, people: List<Person>)
    suspend fun update(name: String, change: (AppData) -> AppData)

    /** Возвращают текст ошибки или null. */
    suspend fun register(name: String, password: String): String?
    suspend fun login(name: String, password: String): String?
    fun logout()
}
