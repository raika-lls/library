package kz.team.bookdiary

import android.app.Application
import android.content.pm.ApplicationInfo
import android.os.StrictMode
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache

/** Хранит контейнер зависимостей; кэширует обложки, чтобы они были видны без интернета. */
class BookDiaryApp : Application(), ImageLoaderFactory {
    val container by lazy { AppContainer(this) }

    override fun onCreate() {
        super.onCreate()
        // Только в debug: пишет в Logcat, если главный поток ходит в сеть или на диск (лекция 14)
        if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) {
            StrictMode.setThreadPolicy(StrictMode.ThreadPolicy.Builder().detectAll().penaltyLog().build())
        }
        container.start()
    }

    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .diskCache {
            DiskCache.Builder()
                .directory(cacheDir.resolve("book_covers"))
                .maxSizePercent(0.02)
                .build()
        }
        .build()
}
