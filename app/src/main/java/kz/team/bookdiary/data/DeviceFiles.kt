package kz.team.bookdiary.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File

/** Файлы книг и картинки лежат в личной папке приложения, а в базе хранится только путь к ним. */
class DeviceFiles(private val context: Context) : FileStore {
    /** Copies supported ebook files into private app storage for offline reading. */
    override fun copyBookFile(uri: Uri): Pair<String, String>? = runCatching {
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

    override fun copyCover(uri: Uri): String? = copyToPrivateFile(uri, "cover")?.let { Uri.fromFile(it).toString() }

    override fun copySticker(uri: Uri): String? = copyToPrivateFile(uri, "sticker")?.absolutePath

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
