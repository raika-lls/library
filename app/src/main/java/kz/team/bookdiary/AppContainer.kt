package kz.team.bookdiary

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kz.team.bookdiary.data.BookRepository
import kz.team.bookdiary.data.LocalUserRepository
import kz.team.bookdiary.data.OnlineBookRepository
import kz.team.bookdiary.data.OpenLibrarySource
import kz.team.bookdiary.data.Storage
import kz.team.bookdiary.data.UserRepository
import kz.team.bookdiary.reminder.ReminderScheduler
import kz.team.bookdiary.reminder.WorkReminderScheduler

/** Ручное внедрение зависимостей (лекция 15): общие объекты создаются здесь один раз. */
class AppContainer(context: Context) {
    // SupervisorJob: ошибка одной задачи не останавливает остальные (лекция 10)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val users: UserRepository = LocalUserRepository(Storage(context))
    val books: BookRepository = OnlineBookRepository(OpenLibrarySource())
    val reminders: ReminderScheduler = WorkReminderScheduler(context)

    /** Расписание следует за настройкой пользователя: вход, выход и переключатель обрабатываются одинаково. */
    fun start() {
        users.data
            .map { it.reminderOn == true }
            .distinctUntilChanged()
            .onEach { on -> if (on) reminders.schedule() else reminders.cancel() }
            .launchIn(scope)
    }
}
