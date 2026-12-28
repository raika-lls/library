package kz.team.bookdiary

import android.app.Application
import android.content.Context
import kz.team.bookdiary.data.AppStorage
import kz.team.bookdiary.data.FriendsApi
import kz.team.bookdiary.data.FriendsRepository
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

    /** null — сервер бапталмаған: достар осы телефондағы аккаунттар арасында ғана. */
    val friends: FriendsRepository? by lazy {
        BuildConfig.FRIENDS_API_URL.takeIf { it.isNotBlank() }
            ?.let { FriendsRepository(FriendsApi.create(it), getSharedPreferences("friends", Context.MODE_PRIVATE)) }
    }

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
