package kz.team.bookdiary.data

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kz.team.bookdiary.BookDiaryApp
import java.util.concurrent.TimeUnit

/** Раз в день удаляет результаты поиска старше недели, чтобы база не росла (лекция 8). */
class CacheCleanupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        (applicationContext as BookDiaryApp).container.cache.deleteOlderThan(KEEP_DAYS)
        return Result.success()
    }

    companion object {
        const val KEEP_DAYS = 7

        fun schedule(context: Context) {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "cache_cleanup",
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<CacheCleanupWorker>(1, TimeUnit.DAYS).build(),
            )
        }
    }
}
