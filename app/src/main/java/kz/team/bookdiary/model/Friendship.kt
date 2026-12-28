package kz.team.bookdiary.model

/** Екі оқырманның арасы: заявка жоқ, жіберілген, келген немесе екеуі дос. */
enum class Relation { NONE, SENT, RECEIVED, FRIEND }

/** Достық ережелері: таза функциялар, телефонсыз тексеріледі. */
object Friendship {
    /**
     * Бір телефондағы аккаунттар үшін жеке кесте керек емес: әркімнің friends тізімі — оның жіберген заявкалары.
     * Екі жақ та бірін-бірі қосса, олар дос.
     */
    fun relation(me: String, mine: AppData, id: String, theirs: AppData?): Relation {
        val sent = id in mine.friends.orEmpty()
        val received = me in theirs?.friends.orEmpty()
        return when {
            sent && received -> Relation.FRIEND
            sent -> Relation.SENT
            received -> Relation.RECEIVED
            else -> Relation.NONE
        }
    }

    fun relations(me: String, mine: AppData, people: Map<String, AppData>): Map<String, Relation> =
        people.mapValues { (id, theirs) -> relation(me, mine, id, theirs) }

    fun add(data: AppData, id: String) = data.copy(friends = data.friends.orEmpty() + id)
    fun remove(data: AppData, id: String) = data.copy(friends = data.friends.orEmpty() - id)
}
