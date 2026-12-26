package kz.team.bookdiary.data

import android.content.Context
import android.net.Uri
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

    /** Копирует выбранную картинку в папку приложения и возвращает путь к копии. */
    fun copyCover(uri: Uri): String? = runCatching {
        val file = File(context.filesDir, "cover_${System.currentTimeMillis()}")
        context.contentResolver.openInputStream(uri)!!.use { input ->
            file.outputStream().use { input.copyTo(it) }
        }
        Uri.fromFile(file).toString()
    }.getOrNull()
}
