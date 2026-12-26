package kz.team.bookdiary

import kz.team.bookdiary.model.decodeText
import kz.team.bookdiary.model.splitPages
import org.junit.Assert.assertEquals
import org.junit.Test

class TextPagesTest {
    @Test
    fun longTextIsSplitWithoutBreakingWords() {
        assertEquals(listOf("раз два", "три"), splitPages("раз два три", 8))
    }

    @Test
    fun oldRussianEncodingIsRead() {
        assertEquals("книга", decodeText("книга".toByteArray(charset("windows-1251"))))
    }
}
