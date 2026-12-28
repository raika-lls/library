package kz.team.bookdiary.data

import coil.annotation.ExperimentalCoilApi
import coil.disk.DiskCache
import coil.intercept.Interceptor
import coil.request.ErrorResult
import coil.request.ImageResult
import coil.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/** Копируем оригинал после успешного декодирования, а не миниатюру с экрана. */
@OptIn(ExperimentalCoilApi::class)
class OfflineCovers(private val directory: File, private val cache: DiskCache) : Interceptor {
    // URL создаются в Catalog и OpenLibrary. Не используем произвольные пути из сети.
    private val pattern = Regex("https://covers[.]openlibrary[.]org/b/(id|isbn)/([0-9Xx]+-[SML])[.]jpg(?:[?]default=false)?")

    internal fun destination(url: String): File? {
        val (kind, key) = pattern.matchEntire(url)?.destructured ?: return null
        return File(directory, "$kind-$key.jpg")
    }

    override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
        val request = chain.request
        val file = destination(request.data.toString()) ?: return chain.proceed(request)
        if (withContext(Dispatchers.IO) { file.isFile }) {
            val local = chain.proceed(request.newBuilder().data(file).build())
            if (local !is ErrorResult) return local
            withContext(Dispatchers.IO) { file.delete() }
        }
        val result = chain.proceed(request)
        val key = (result as? SuccessResult)?.diskCacheKey ?: return result
        withContext(Dispatchers.IO) { persist(key, file) }
        return result
    }

    internal fun persist(key: String, file: File) {
        try {
            cache.openSnapshot(key)?.use { snapshot ->
                directory.mkdirs()
                val temp = File.createTempFile("cover-", ".tmp", directory)
                try {
                    snapshot.data.toFile().inputStream().use { input ->
                        temp.outputStream().use { output -> input.copyTo(output) }
                    }
                    if (temp.length() > 0) temp.renameTo(file)
                } finally {
                    temp.delete()
                }
            }
        } catch (_: IOException) {
            // Если закончилось место, уже загруженную картинку всё равно показываем.
        }
    }
}
