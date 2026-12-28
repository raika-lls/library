package kz.team.bookdiary

import kz.team.bookdiary.model.AppData
import kz.team.bookdiary.model.Book
import kz.team.bookdiary.model.Shelf
import kz.team.bookdiary.reminder.delayUntil
import kz.team.bookdiary.reminder.reminderText
import kz.team.bookdiary.ui.ReminderViewModel
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.time.Duration
import java.time.LocalDateTime

class ReminderTest {
    @get:Rule val main = MainDispatcherRule()

    private val book = Book("my-1", "Абай жолы", "Мұхтар Әуезов", 1942, 700)
    private val reading = AppData(books = mapOf("my-1" to book), shelves = mapOf("my-1" to Shelf.READING))

    @Test
    fun reminderWaitsUntilNearestEvening() {
        assertEquals(Duration.ofHours(2), delayUntil(LocalDateTime.of(2026, 12, 28, 18, 0)))
        assertEquals(Duration.ofHours(23), delayUntil(LocalDateTime.of(2026, 12, 28, 21, 0)))
        assertEquals(Duration.ofDays(1), delayUntil(LocalDateTime.of(2026, 12, 28, 20, 0)))
    }

    @Test
    fun textNamesBookAndPage() {
        assertEquals("Выберите книгу и начните читать", reminderText(AppData()))
        assertEquals("«Абай жолы»", reminderText(reading))
        assertEquals("«Абай жолы»: страница 12 из 700", reminderText(reading.copy(pagesRead = mapOf("my-1" to 12))))
    }

    @Test
    fun switchIsSavedAndButtonRunsReminderOnce() {
        val storage = FakeStorage()
        val reminders = FakeReminders()
        val vm = ReminderViewModel(testUsers(storage, main), reminders)

        vm.setEnabled(true)
        vm.test()

        assertEquals(true, storage.load().reminderOn)
        assertEquals(1, reminders.tests)
    }
}
