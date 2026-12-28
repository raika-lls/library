package kz.team.bookdiary

import com.google.gson.Gson
import kz.team.bookdiary.data.FriendsResponse
import kz.team.bookdiary.model.AppData
import kz.team.bookdiary.model.Friendship
import kz.team.bookdiary.model.Person
import kz.team.bookdiary.model.Relation
import org.junit.Assert.*
import org.junit.Test

class FriendshipTest {
    @Test fun requestBecomesFriendshipOnlyAfterAccept() {
        var aisha = AppData()
        var dana = AppData()
        fun forAisha() = Friendship.relation("aisha", aisha, "dana", dana)
        fun forDana() = Friendship.relation("dana", dana, "aisha", aisha)
        assertEquals(Relation.NONE, forAisha())

        aisha = Friendship.add(aisha, "dana")
        assertEquals(Relation.SENT, forAisha())
        assertEquals(Relation.RECEIVED, forDana())

        dana = Friendship.add(dana, "aisha")
        assertEquals(Relation.FRIEND, forAisha())
        assertEquals(Relation.FRIEND, forDana())

        aisha = Friendship.remove(aisha, "dana")
        dana = Friendship.remove(dana, "aisha")
        assertEquals(Relation.NONE, forDana())
    }

    @Test fun serverAnswerWithMissingFieldsDoesNotCrash() {
        val json = """{"friends":[{"id":"dana","name":"Дана"},{"name":"no-id"}],"received":null}"""
        val answer = Gson().fromJson(json, FriendsResponse::class.java)
        assertEquals(mapOf("dana" to Relation.FRIEND), answer.relations())
        assertEquals(listOf("Дана"), answer.people().map { it.name })
    }

    @Test fun phoneAccountHasNoNickname() {
        assertNull(Person("+77011234567", AppData()).nick)
        assertNull(Person("id-1f0c", AppData()).nick)
        assertEquals("aisha", Person("aisha", AppData()).nick)
    }
}
