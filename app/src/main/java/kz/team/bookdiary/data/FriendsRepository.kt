package kz.team.bookdiary.data

import android.content.SharedPreferences
import com.google.gson.Gson
import kz.team.bookdiary.model.AppData
import kz.team.bookdiary.model.Person
import java.util.UUID

/** Ортақ сервердегі достар. Әр сұраныс жаңартылған тізімді қайтарады, соңғысы интернетсіз көруге сақталады. */
class FriendsRepository(private val api: FriendsApi, private val prefs: SharedPreferences) {
    private val gson = Gson()

    /** Серверде аккаунтты осы құпия кілт қорғайды. Ол бір рет жасалып, тек осы телефонда сақталады. */
    private fun auth(user: String): String {
        val token = prefs.getString("friendsToken:$user", null)
            ?: (UUID.randomUUID().toString() + UUID.randomUUID())
                .also { prefs.edit().putString("friendsToken:$user", it).apply() }
        return "Bearer $token"
    }

    fun saved(user: String): FriendsResponse? = prefs.getString("friendsList:$user", null)
        ?.let { runCatching { gson.fromJson(it, FriendsResponse::class.java) }.getOrNull() }

    /** Профиль серверде жаңарады, содан кейін тізім алынады. */
    suspend fun refresh(user: String, data: AppData): FriendsResponse {
        api.saveProfile(auth(user), ProfileDto(user, Person(user, data).name, data.bio))
        return keep(user, api.friends(auth(user)))
    }

    suspend fun search(user: String, query: String): List<Person> =
        api.search(auth(user), query).people.orEmpty().mapNotNull { it.toPerson() }

    suspend fun send(user: String, id: String) = keep(user, api.send(auth(user), id))
    suspend fun accept(user: String, id: String) = keep(user, api.accept(auth(user), id))

    /** Қабылдамау, заявканы қайтару немесе достардан өшіру. */
    suspend fun remove(user: String, id: String) = keep(user, api.remove(auth(user), id))

    private fun keep(user: String, list: FriendsResponse): FriendsResponse {
        prefs.edit().putString("friendsList:$user", gson.toJson(list)).apply()
        return list
    }
}
