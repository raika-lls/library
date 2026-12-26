package kz.team.bookdiary

import kz.team.bookdiary.data.BookDto
import kz.team.bookdiary.data.toBook
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OpenLibraryTest {
    @Test
    fun missingFieldsDoNotCrash() {
        val book = BookDto("/works/OL1W", "Test", null, null, null, null, null).toBook()!!
        assertEquals("OL1W", book.id)
        assertEquals("Автор неизвестен", book.author)
        assertNull(book.coverUrl)
    }

    @Test
    fun bookWithoutTitleIsSkipped() {
        assertNull(BookDto("/works/OL2W", null, null, null, null, null, null).toBook())
    }
}
