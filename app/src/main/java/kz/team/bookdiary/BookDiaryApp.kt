package kz.team.bookdiary

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache

/** Caches downloaded covers so previously opened images remain available offline. */
class BookDiaryApp : Application(), ImageLoaderFactory {
    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .diskCache {
            DiskCache.Builder()
                .directory(cacheDir.resolve("book_covers"))
                .maxSizePercent(0.02)
                .build()
        }
        .build()
}
