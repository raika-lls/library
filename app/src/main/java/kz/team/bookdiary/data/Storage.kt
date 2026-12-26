package kz.team.bookdiary.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.google.gson.Gson
import kz.team.bookdiary.model.AppData
import java.io.File

/** Хранит полки, монеты и чаты в SharedPreferences, чтобы они не пропадали. */
class Storage(private val context: Context) {
    private val prefs = context.getSharedPreferences("bookdiary", Context.MODE_PRIVATE)
    private val gson = Gson()

    fun load(): AppData = prefs.getString("data", null)
        ?.let { runCatching { gson.fromJson(it, AppData::class.java) }.getOrNull() }
        ?: AppData()

    fun save(data: AppData) = prefs.edit().putString("data", gson.toJson(data)).apply()

    /** Копирует PDF или TXT в приложение. Возвращает путь и имя, либо null для других форматов. */
    fun copyBookFile(uri: Uri): Pair<String, String>? = runCatching {
        val name = context.contentResolver
            .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null } ?: "book"
        val pdf = context.contentResolver.getType(uri) == "application/pdf" || name.endsWith(".pdf", true)
        val txt = context.contentResolver.getType(uri) == "text/plain" || name.endsWith(".txt", true)
        if (!pdf && !txt) return null
        val file = File(context.filesDir, "book_${System.currentTimeMillis()}.${if (pdf) "pdf" else "txt"}")
        context.contentResolver.openInputStream(uri)!!.use { input ->
            file.outputStream().use { input.copyTo(it) }
        }
        file.absolutePath to name
    }.getOrNull()

    /** Копирует выбранную картинку в папку приложения и возвращает путь к копии. */
    fun copyCover(uri: Uri): String? = runCatching {
        val file = File(context.filesDir, "cover_${System.currentTimeMillis()}")
        context.contentResolver.openInputStream(uri)!!.use { input ->
            file.outputStream().use { input.copyTo(it) }
        }
        Uri.fromFile(file).toString()
    }.getOrNull()
}
