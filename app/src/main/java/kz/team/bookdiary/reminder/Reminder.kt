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
import kz.team.bookdiary.MainActivity
import kz.team.bookdiary.R
import kz.team.bookdiary.BookDiaryApp
import kotlinx.coroutines.flow.first
import kz.team.bookdiary.model.AppData
import kz.team.bookdiary.model.Shelf
import java.time.Duration
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

/** Сколько ждать до ближайших [hour]:[minute]. */
fun delayUntil(now: LocalDateTime, hour: Int, minute: Int): Duration {
    val today = now.toLocalDate().atTime(hour, minute)
    return Duration.between(now, if (today.isAfter(now)) today else today.plusDays(1))
}

/** Текст уведомления: книга, которую читают, и страница, на которой остановились. */
fun reminderText(data: AppData): String {
    val id = data.shelves.entries.firstOrNull { it.value == Shelf.READING }?.key
    val book = data.books[id] ?: return "Кітап таңдап, оқуды баста"
    val page = data.pagesRead[id] ?: 0
    return if (page == 0 || book.pages == 0) "«${book.title}»" else "«${book.title}»: ${book.pages} беттің $page-бетіндесің"
}

/** Показывает уведомление. WorkManager запустит его, даже если приложение закрыто. */
class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext
        val storage = (app as BookDiaryApp).storage
        storage.prepare()
        val user = storage.user ?: return Result.success()
        val data = storage.observe(user).first() ?: return Result.success()
        val manager = app.getSystemService(NotificationManager::class.java)
        if (storage.user != user || !manager.areNotificationsEnabled()) return Result.success()

        manager.createNotificationChannel(
            NotificationChannel("reading", "Оқуды еске салу", NotificationManager.IMPORTANCE_DEFAULT),
        )
        val open = PendingIntent.getActivity(app, 0, Intent(app, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        manager.notify(
            1,
            NotificationCompat.Builder(app, "reading")
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle("Кітап оқитын уақыт")
                .setContentText(reminderText(data))
                .setContentIntent(open)
                .setAutoCancel(true)
                .build(),
        )
        return Result.success()
    }
}

object Reminders {
    private const val DAILY = "reading_reminder"

    /** Включает или выключает ежедневный запуск по настройкам пользователя. */
    fun apply(context: Context, data: AppData) {
        val work = WorkManager.getInstance(context)
        if (data.reminderOn != true) {
            work.cancelUniqueWork(DAILY)
            return
        }
        val delay = delayUntil(LocalDateTime.now(), data.reminderHour ?: 20, data.reminderMinute ?: 0)
        val request = PeriodicWorkRequestBuilder<ReminderWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(delay.toMillis(), TimeUnit.MILLISECONDS)
            .build()
        // Время могли поменять, поэтому старое расписание заменяется
        work.enqueueUniquePeriodicWork(DAILY, ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE, request)
    }

    /** Разовый запуск: кнопка «Тексеру». */
    fun test(context: Context) {
        WorkManager.getInstance(context).enqueueUniqueWork(
            "reading_reminder_test", ExistingWorkPolicy.REPLACE, OneTimeWorkRequestBuilder<ReminderWorker>().build(),
        )
    }
}
