package kz.team.bookdiary

import android.app.Application
import kz.team.bookdiary.data.AppStorage
import kz.team.bookdiary.data.RoomStorage
import kz.team.bookdiary.data.RoomBookCache
import kz.team.bookdiary.data.db.AppDatabase
import kz.team.bookdiary.data.OfflineCovers
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache

/** Caches downloaded covers so previously opened images remain available offline. */
class BookDiaryApp : Application(), ImageLoaderFactory {
    private val database by lazy { AppDatabase.open(this) }
    val storage: AppStorage by lazy { RoomStorage(this, database) }
    val searchCache by lazy { RoomBookCache(database.cache()) }

    override fun newImageLoader(): ImageLoader {
        val cache = DiskCache.Builder()
            .directory(cacheDir.resolve("book_covers"))
            .maxSizePercent(0.02)
            .build()
        return ImageLoader.Builder(this)
            .diskCache(cache)
            .components { add(OfflineCovers(filesDir.resolve("covers"), cache)) }
            .build()
    }
}
