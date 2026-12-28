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

    @Test fun oldShortHashStillWorksAndIsMarkedForUpdate() {
        // Хеш, созданный прошлой версией: 20 000 повторов, без числа в начале
        val old = "000102030405060708090a0b0c0d0e0f:1dd07bb78f2ff18e8fa69c4c49c5b52a8451f9a728c588915aec71c6b162314f"
        assertTrue(Auth.verify("secret123", old))
        assertTrue(Auth.isOutdated(old))
        assertFalse(Auth.isOutdated(Auth.hash("secret123")))
    }

    @Test fun weakPasswordsAreRejected() {
        listOf("Ab1!", "abcdefg1!", "ABCDEFG1!", "Abcdefgh!", "Abcdefg12", "Abc def1!", "Qwerty12!", "Aisha2026!")
            .forEach { assertNotNull(it, Auth.checkRegistration("aisha", it, it)) }
        assertNotNull(Auth.checkRegistration("aisha", "Kitap2026!", "Kitap2027!"))
        assertNull(Auth.checkRegistration("aisha", "Kitap2026!", "Kitap2026!"))
    }

    @Test fun nicknameAndPhoneAreChecked() {
        assertNotNull(Auth.loginError("ab"))
        assertNotNull(Auth.loginError("1abc"))
        assertNotNull(Auth.loginError("8701"))
        assertNull(Auth.loginError("aisha_01"))
        assertNull(Auth.loginError("Айым"))
        assertEquals("+77011234567", Auth.key("8 701 123-45-67"))
        assertEquals("+77011234567", Auth.key("+7 (701) 123 45 67"))
        assertNull(Auth.checkLogin("aisha", "old123"))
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
