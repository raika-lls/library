package kz.team.bookdiary.data

import com.google.gson.JsonElement
import com.google.gson.annotations.SerializedName
import kz.team.bookdiary.model.Book
import kz.team.bookdiary.model.BookSource
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

data class SearchResponse(val docs: List<BookDto>?)

data class BookDto(
    val key: String?,
    val title: String?,
    @SerializedName("author_name") val authors: List<String>?,
    @SerializedName("cover_i") val coverId: Long?,
    @SerializedName("first_publish_year") val year: Int?,
    @SerializedName("ratings_average") val rating: Double?,
    @SerializedName("number_of_pages_median") val pages: Int?,
)

data class WorkDto(val description: JsonElement?)

/** Превращает ответ сервера в нашу модель. Запись без ключа или названия пропускается. */
fun BookDto.toBook(): Book? {
    val id = key?.substringAfterLast('/') ?: return null
    return Book(
        id = id,
        title = title ?: return null,
        author = authors?.joinToString() ?: "Автор неизвестен",
        year = year ?: 0,
        pages = pages ?: 0,
        coverUrl = coverId?.let { "https://covers.openlibrary.org/b/id/$it-L.jpg" },
        rating = rating,
    )
}

/** Описание приходит либо строкой, либо объектом с полем value. */
fun WorkDto.text(): String? {
    val d = description ?: return null
    return when {
        d.isJsonPrimitive -> d.asString
        d.isJsonObject -> d.asJsonObject.get("value")?.asString
        else -> null
    }
}

interface OpenLibraryApi {
    @GET("search.json")
    suspend fun search(
        @Query("title") title: String?,
        @Query("author") author: String?,
        @Query("subject") subject: String?,
        @Query("limit") limit: Int = 30,
        @Query("fields") fields: String =
            "key,title,author_name,cover_i,first_publish_year,ratings_average,number_of_pages_median",
    ): SearchResponse

    @GET("works/{id}.json")
    suspend fun work(@Path("id") id: String): WorkDto
}

class OpenLibrarySource : BookSource {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            chain.proceed(chain.request().newBuilder().header("User-Agent", "BookDiary/1.0").build())
        }
        .build()

    private val api = Retrofit.Builder()
        .baseUrl("https://openlibrary.org/")
        .client(client)
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(OpenLibraryApi::class.java)

    override suspend fun search(title: String, author: String, subject: String): List<Book> =
        api.search(title.trim().ifEmpty { null }, author.trim().ifEmpty { null }, subject.ifEmpty { null })
            .docs.orEmpty().mapNotNull { it.toBook() }.distinctBy { it.id }

    override suspend fun description(bookId: String): String? = api.work(bookId).text()
}
