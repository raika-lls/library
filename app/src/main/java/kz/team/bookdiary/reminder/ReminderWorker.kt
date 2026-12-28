package kz.team.bookdiary.reminder

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.flow.first
import kz.team.bookdiary.BookDiaryApp
import kz.team.bookdiary.MainActivity
import kz.team.bookdiary.R
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

/** Показывает уведомление. WorkManager запустит его, даже если приложение закрыто (лекция 8). */
class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as BookDiaryApp
        val users = app.container.users
        users.ready.first { it } // приложение могло быть закрыто, ждём чтения базы
        val manager = app.getSystemService(NotificationManager::class.java)
        // Без входа напоминать не о чем, а без разрешения уведомление не покажется
        if (users.user.value == null || !manager.areNotificationsEnabled()) return Result.success()

        val data = users.data.value
        val kk = data.language == "kk"
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL, if (kk) "Оқуды еске салу" else "Напоминание о чтении", NotificationManager.IMPORTANCE_DEFAULT,
            ),
        )
        val open = PendingIntent.getActivity(
            app, 0, Intent(app, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        manager.notify(
            1,
            NotificationCompat.Builder(app, CHANNEL)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(if (kk) "Кітап оқитын уақыт" else "Время почитать")
                .setContentText(reminderText(data))
                .setContentIntent(open)
                .setAutoCancel(true)
                .build(),
        )
        return Result.success()
    }

    private companion object {
        const val CHANNEL = "reading"
    }
}

class WorkReminderScheduler(private val context: Context) : ReminderScheduler {
    override fun schedule() {
        val request = PeriodicWorkRequestBuilder<ReminderWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(delayUntil(LocalDateTime.now()).toMillis(), TimeUnit.MILLISECONDS)
            .build()
        // KEEP: при каждом запуске приложения расписание не сбивается
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(DAILY, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    override fun cancel() { WorkManager.getInstance(context).cancelUniqueWork(DAILY) }

    override fun runNow() {
        WorkManager.getInstance(context).enqueueUniqueWork(
            "reading_reminder_test", ExistingWorkPolicy.REPLACE, OneTimeWorkRequestBuilder<ReminderWorker>().build(),
        )
    }

    private companion object {
        const val DAILY = "reading_reminder"
    }
}
