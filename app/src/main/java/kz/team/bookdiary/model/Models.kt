package kz.team.bookdiary.model

data class Book(
    val id: String,
    val title: String,
    val author: String,
    val year: Int,
    val pages: Int,
    val coverUrl: String? = null,
    val rating: Double? = null,
    val description: String? = null,
    val genre: String? = null,
    val filePath: String? = null,
    val fileName: String? = null,
)

enum class Shelf(val title: String) { READING("Читаю"), DONE("Прочитал") }
data class Decoration(val id: String, val emoji: String, val name: String, val price: Int)
data class Message(val author: String, val text: String, val mine: Boolean)
data class Achievement(val id: String, val title: String, val reward: Int)

data class Review(val rating: Int, val text: String, val recommend: Boolean)

/** User preferences and reading progress are stored locally on the device. */
data class AppData(
    val coins: Int = 0,
    val books: Map<String, Book> = emptyMap(),
    val favorites: Set<String> = emptySet(),
    val shelves: Map<String, Shelf> = emptyMap(),
    val pagesRead: Map<String, Int> = emptyMap(),
    val rewardedBooks: Set<String> = emptySet(),
    val achievements: Set<String> = emptySet(),
    val owned: Set<String> = emptySet(),
    val placed: Set<String> = emptySet(),
    val joinedChats: Set<String> = emptySet(),
    val chats: Map<String, List<Message>> = emptyMap(),
    val stickerPaths: List<String>? = emptyList(),
    val shelfColor: Int? = 0,
    val language: String? = "ru",
    val displayName: String? = null,
    val bio: String? = null,
    val avatarPath: String? = null,
    val reviews: Map<String, Review>? = emptyMap(),
    val reminderOn: Boolean? = false,
    /** null — как в настройках телефона. */
    val darkTheme: Boolean? = null,
)

/** Книга по id: сначала своя, затем найденная в интернете, затем из готового каталога. */
fun AppData.book(id: String, found: Map<String, Book> = emptyMap()): Book? = books[id] ?: found[id] ?: Catalog.find(id)

fun AppData.booksOn(shelf: Shelf): List<Book> = shelves.filterValues { it == shelf }.keys.mapNotNull { books[it] }
