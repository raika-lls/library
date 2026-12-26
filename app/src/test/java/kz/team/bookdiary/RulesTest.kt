package kz.team.bookdiary

import kz.team.bookdiary.model.AppData
import kz.team.bookdiary.model.Rules
import kz.team.bookdiary.model.Shelf
import org.junit.Assert.assertEquals
import org.junit.Test

class RulesTest {
    @Test
    fun coinsForOneBookAreGivenOnce() {
        val first = Rules.moveToShelf(AppData(), "1", Shelf.DONE)
        val back = Rules.moveToShelf(first, "1", Shelf.READING)
        val again = Rules.moveToShelf(back, "1", Shelf.DONE)
        // 50 за книгу и 30 за первое достижение
        assertEquals(80, first.coins)
        assertEquals(80, again.coins)
    }

    @Test
    fun cannotBuyWithoutCoins() {
        val result = Rules.buy(AppData(coins = 10), Rules.decorations.first())
        assertEquals(10, result.coins)
        assertEquals(emptySet<String>(), result.owned)
    }
}
