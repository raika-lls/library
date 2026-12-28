package kz.team.bookdiary.ui

import androidx.lifecycle.ViewModel
import kz.team.bookdiary.data.UserRepository
import kz.team.bookdiary.reminder.ReminderScheduler

/** Меняет только настройку; расписание по ней обновляет AppContainer. */
class ReminderViewModel(
    private val users: UserRepository,
    private val reminders: ReminderScheduler,
) : ViewModel() {
    val data = users.data

    fun setEnabled(on: Boolean) = users.update { it.copy(reminderOn = on) }
    fun test() = reminders.runNow()
}
