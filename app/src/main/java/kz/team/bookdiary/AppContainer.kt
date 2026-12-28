package kz.team.bookdiary

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kz.team.bookdiary.data.BookCache
import kz.team.bookdiary.data.BookRepository
import kz.team.bookdiary.data.CacheCleanupWorker
import kz.team.bookdiary.data.LocalUserRepository
import kz.team.bookdiary.data.OfflineBookRepository
import kz.team.bookdiary.data.OpenLibrarySource
import kz.team.bookdiary.data.RoomBookCache
import kz.team.bookdiary.data.RoomStorage
import kz.team.bookdiary.data.UserRepository
import kz.team.bookdiary.data.db.AppDatabase
import kz.team.bookdiary.reminder.ReminderScheduler
import kz.team.bookdiary.reminder.WorkReminderScheduler

/** Ручное внедрение зависимостей (лекция 15): общие объекты создаются здесь один раз. */
class AppContainer(private val context: Context) {
    // SupervisorJob: ошибка одной задачи не останавливает остальные (лекция 10)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    internal val db = AppDatabase.open(context)
    private val offlineBooks by lazy { OfflineBookRepository(OpenLibrarySource(), cache) }

    val cache: BookCache = RoomBookCache(db.cache())
    val users: UserRepository = LocalUserRepository(RoomStorage(context, db), scope)
    val books: BookRepository get() = offlineBooks
    val reminders: ReminderScheduler = WorkReminderScheduler(context)

    /** Расписание следует за настройкой пользователя: вход, выход и переключатель обрабатываются одинаково. */
    fun start() {
        combine(users.ready, users.data) { ready, data -> if (ready) data.reminderOn == true else null }
            .filterNotNull()
            .distinctUntilChanged()
            .onEach { on -> if (on) reminders.schedule() else reminders.cancel() }
            .launchIn(scope)
        scope.launch { offlineBooks.restore() }
        CacheCleanupWorker.schedule(context)
    }
}
