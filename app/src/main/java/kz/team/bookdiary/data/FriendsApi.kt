package kz.team.bookdiary.data

import kz.team.bookdiary.model.AppData
import kz.team.bookdiary.model.Person
import kz.team.bookdiary.model.Relation
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

/** Серверге жіберілетін профиль. Пароль ешқашан жіберілмейді. */
data class ProfileDto(val login: String, val name: String, val bio: String?)

data class PersonDto(val id: String?, val name: String?, val bio: String?)

data class PeopleResponse(val people: List<PersonDto>?)

data class FriendsResponse(val friends: List<PersonDto>?, val received: List<PersonDto>?, val sent: List<PersonDto>?) {
    fun people(): List<Person> = (friends.orEmpty() + received.orEmpty() + sent.orEmpty()).mapNotNull { it.toPerson() }

    fun relations(): Map<String, Relation> = buildMap {
        sent.orEmpty().forEach { person -> person.id?.let { put(it, Relation.SENT) } }
        received.orEmpty().forEach { person -> person.id?.let { put(it, Relation.RECEIVED) } }
        friends.orEmpty().forEach { person -> person.id?.let { put(it, Relation.FRIEND) } }
    }
}

/** id жоқ жазба өткізіп жіберіледі. */
fun PersonDto.toPerson(): Person? = id?.let { Person(it, AppData(displayName = name, bio = bio)) }

/** Ортақ сервердің API-і. Сервердің өзі жобадағы server/server.py файлында. */
interface FriendsApi {
    @PUT("me")
    suspend fun saveProfile(@Header("Authorization") token: String, @Body profile: ProfileDto): PersonDto

    @GET("users")
    suspend fun search(@Header("Authorization") token: String, @Query("query") query: String): PeopleResponse

    @GET("friends")
    suspend fun friends(@Header("Authorization") token: String): FriendsResponse

    @POST("friends/{id}")
    suspend fun send(@Header("Authorization") token: String, @Path("id") id: String): FriendsResponse

    @POST("friends/{id}/accept")
    suspend fun accept(@Header("Authorization") token: String, @Path("id") id: String): FriendsResponse

    @DELETE("friends/{id}")
    suspend fun remove(@Header("Authorization") token: String, @Path("id") id: String): FriendsResponse

    companion object {
        fun create(url: String): FriendsApi = Retrofit.Builder()
            .baseUrl(if (url.endsWith("/")) url else "$url/")
            .client(
                OkHttpClient.Builder()
                    .connectTimeout(10, TimeUnit.SECONDS)
                    .readTimeout(15, TimeUnit.SECONDS)
                    .build(),
            )
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(FriendsApi::class.java)
    }
}
