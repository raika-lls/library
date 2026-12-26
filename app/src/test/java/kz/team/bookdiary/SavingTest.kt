package kz.team.bookdiary

import com.google.gson.Gson
import kz.team.bookdiary.model.*
import org.junit.Assert.assertEquals
import org.junit.Test

class SavingTest {
    @Test
    fun dataSurvivesSavingAsJson() {
        val book = Book("my-1", "Тест", "Автор", 0, 0)
        var data = Rules.moveToShelf(AppData(books = mapOf(book.id to book)), book.id, Shelf.DONE)
        data = Rules.send(data.copy(joinedChats = setOf(book.id)), book.id, "Привет")

        val restored = Gson().fromJson(Gson().toJson(data), AppData::class.java)

        assertEquals(data, restored)
    }
}
