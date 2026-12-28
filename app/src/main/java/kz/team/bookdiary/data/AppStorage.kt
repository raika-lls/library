package kz.team.bookdiary.data

import android.net.Uri
import kz.team.bookdiary.model.AppData

/** Контракт хранилища: ViewModel не знает, где лежат данные (сейчас SharedPreferences, позже Room). */
interface AppStorage {
    /** Кто вошёл сейчас (null — никто). */
    val user: String?

    fun load(): AppData
    fun save(data: AppData)

    /** Возвращают текст ошибки или null. */
    fun register(name: String, password: String): String?
    fun login(name: String, password: String): String?
    fun logout()

    /** Копируют выбранный файл внутрь приложения; null — не получилось. */
    fun copyBookFile(uri: Uri): Pair<String, String>?
    fun copyCover(uri: Uri): String?
    fun copySticker(uri: Uri): String?
}
