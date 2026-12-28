package kz.team.bookdiary.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.google.gson.Gson
import kz.team.bookdiary.model.AppData
import kz.team.bookdiary.model.Auth
import java.io.File

class Storage(private val context: Context) {
    private val prefs = context.getSharedPreferences("bookdiary", Context.MODE_PRIVATE)
    private val gson = Gson()

    /** Кто вошёл сейчас (null — никто). */
    var user: String? = prefs.getString("user", null)
        private set

    /** У каждого пользователя свои полки, коины и уголок. */
    fun load(): AppData = user?.let { read("data:$it") } ?: AppData()

    fun otherAccounts(): List<String> =
        prefs.all.keys.filter { it.startsWith("password:") }.map { it.removePrefix("password:") }.filter { it != user }.sorted()

    fun dataOf(name: String): AppData = read("data:$name") ?: AppData()

    fun save(data: AppData) {
        val name = user ?: return
        prefs.edit().putString("data:$name", gson.toJson(data)).apply()
    }

    private fun read(key: String): AppData? = prefs.getString(key, null)
        ?.let { runCatching { gson.fromJson(it, AppData::class.java) }.getOrNull() }

    /** Возвращает текст ошибки или null. */
    fun register(name: String, password: String): String? {
        val id = Auth.key(name)
        if (prefs.contains("password:$id")) return "Бұл никнейм немесе нөмір тіркелген"
        val edit = prefs.edit().putString("password:$id", Auth.hash(password)).putString("user", id)
        // Первый аккаунт получает то, что было в приложении до появления входа
        prefs.getString("data", null)?.let { edit.putString("data:$id", it).remove("data") }
        edit.apply()
        user = id
        return null
    }

    fun login(name: String, password: String): String? {
        val id = Auth.key(name)
        val stored = prefs.getString("password:$id", null)
        if (stored == null || !Auth.verify(password, stored)) return "Логин немесе құпиясөз қате"
        prefs.edit().putString("user", id).apply()
        user = id
        return null
    }

    fun logout() {
        prefs.edit().remove("user").apply()
        user = null
    }

    /** Copies supported ebook files into private app storage for offline reading. */
    fun copyBookFile(uri: Uri): Pair<String, String>? = runCatching {
        val name = context.contentResolver
            .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null } ?: "book"
        val mime = context.contentResolver.getType(uri).orEmpty()
        val extension = when {
            mime == "application/pdf" || name.endsWith(".pdf", true) -> "pdf"
            mime == "text/plain" || name.endsWith(".txt", true) -> "txt"
            mime == "application/epub+zip" || name.endsWith(".epub", true) -> "epub"
            else -> return null
        }
        val file = File(context.filesDir, "book_${System.currentTimeMillis()}.$extension")
        context.contentResolver.openInputStream(uri)!!.use { input ->
            file.outputStream().use { input.copyTo(it) }
        }
        file.absolutePath to name
    }.getOrNull()

    fun copyCover(uri: Uri): String? = copyToPrivateFile(uri, "cover")?.let { Uri.fromFile(it).toString() }

    fun copySticker(uri: Uri): String? = copyToPrivateFile(uri, "sticker")?.absolutePath

    private fun copyToPrivateFile(uri: Uri, prefix: String): File? = runCatching {
        val mime = context.contentResolver.getType(uri).orEmpty()
        if (!mime.startsWith("image/")) return null
        val file = File(context.filesDir, "${prefix}_${System.currentTimeMillis()}")
        context.contentResolver.openInputStream(uri)!!.use { input ->
            file.outputStream().use { input.copyTo(it) }
        }
        file
    }.getOrNull()
}
