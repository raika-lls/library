package kz.team.bookdiary

import kz.team.bookdiary.model.Auth
import kz.team.bookdiary.model.Catalog
import kz.team.bookdiary.model.bookPages
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class AuthAndBooksTest {
    @Test fun passwordIsNotStoredAndIsVerified() {
        val stored = Auth.hash("secret123")
        assertFalse(stored.contains("secret123"))
        assertTrue(Auth.verify("secret123", stored))
        assertFalse(Auth.verify("secret124", stored))
        assertFalse(Auth.verify("secret123", "broken"))
    }

    @Test fun registrationFormIsChecked() {
        assertNotNull(Auth.check("ab", "secret123"))
        assertNotNull(Auth.check("aisha", "123"))
        assertNotNull(Auth.check("aisha", "secret123", "other123"))
        assertNull(Auth.check("aisha", "secret123", "secret123"))
    }

    @Test fun everyReadableBookHasItsText() {
        val readable = Catalog.books.filter { Catalog.hasText(it.id) }
        assertEquals(9, readable.size)
        readable.forEach { book ->
            val file = File("src/main/assets/${Catalog.textAsset(book.id)}")
            assertTrue(book.title, file.length() > 50_000)
            assertTrue(bookPages(file.readText()).size > 30)
        }
        assertEquals(Catalog.books.size, Catalog.books.map { it.id }.toSet().size)
    }
}
