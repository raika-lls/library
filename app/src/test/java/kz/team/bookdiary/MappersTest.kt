package kz.team.bookdiary

import kz.team.bookdiary.data.db.UserEntity
import kz.team.bookdiary.data.db.toAppData
import kz.team.bookdiary.data.db.toRows
import kz.team.bookdiary.model.AppData
import kz.team.bookdiary.model.Book
import kz.team.bookdiary.model.Message
import kz.team.bookdiary.model.Review
import kz.team.bookdiary.model.Shelf
import org.junit.Assert.assertEquals
import org.junit.Test

/** Данные со всеми полями: если добавить поле и забыть про таблицу, тест упадёт. */
val fullData = AppData(
    coins = 77,
    books = listOf("b", "a").associateWith { Book(it, "Книга $it", "Автор", 1942, 300, "url", 4.5, "О книге", "Роман", "/f.pdf", "f.pdf") },
    favorites = setOf("a", "only-favorite"),
    shelves = mapOf("b" to Shelf.READING, "a" to Shelf.DONE),
    pagesRead = mapOf("b" to 12),
    rewardedBooks = setOf("a"),
    achievements = setOf("first_book"),
    owned = setOf("plant", "cat"),
    placed = setOf("cat"),
    joinedChats = setOf("a"),
    chats = mapOf("a" to listOf(Message("Вы", "Сәлем!", true), Message("Дана", "Қалайсың?", false))),
    stickerPaths = listOf("/2.png", "/1.png"),
    shelfColor = 3,
    language = "kk",
    displayName = "Айша",
    bio = "Люблю чай",
    avatarPath = "/a.png",
    reviews = mapOf("a" to Review(5, "Мудрая книга", true)),
    reminderOn = true,
    darkTheme = true,
)

class MappersTest {
    @Test
    fun nothingIsLostBetweenModelAndTables() {
        val restored = fullData.toRows(UserEntity("aisha", "hash")).toAppData()
        assertEquals(fullData, restored)
        // Порядок книг на полке тоже сохраняется
        assertEquals(listOf("b", "a"), restored.shelves.keys.toList())
    }
}
