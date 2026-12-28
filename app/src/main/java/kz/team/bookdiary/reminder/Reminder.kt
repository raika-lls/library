package kz.team.bookdiary.reminder

import kz.team.bookdiary.model.AppData
import kz.team.bookdiary.model.Shelf
import kz.team.bookdiary.model.booksOn
import java.time.Duration
import java.time.LocalDateTime

/** Во сколько приходит ежедневное напоминание. */
const val REMINDER_HOUR = 20

/** Контракт расписания: ViewModel не знает про WorkManager. */
interface ReminderScheduler {
    fun schedule()
    fun cancel()

    /** Разовый запуск: кнопка «Проверить». */
    fun runNow()
}

/** Сколько ждать до ближайших [hour]:00. Чистая функция, поэтому её легко проверить тестом. */
fun delayUntil(now: LocalDateTime, hour: Int = REMINDER_HOUR): Duration {
    val today = now.toLocalDate().atTime(hour, 0)
    return Duration.between(now, if (today.isAfter(now)) today else today.plusDays(1))
}

/** Текст уведомления: книга с полки «Читаю» и страница, на которой остановились. */
fun reminderText(data: AppData): String {
    val kk = data.language == "kk"
    val book = data.booksOn(Shelf.READING).firstOrNull()
        ?: return if (kk) "Кітап таңдап, оқуды баста" else "Выберите книгу и начните читать"
    val page = data.pagesRead[book.id] ?: 0
    return when {
        page == 0 || book.pages == 0 -> "«${book.title}»"
        kk -> "«${book.title}»: ${book.pages} беттің $page-бетіндесің"
        else -> "«${book.title}»: страница $page из ${book.pages}"
    }
}
