package kz.team.bookdiary.model

/** Контракт поиска: ViewModel не знает, откуда приходят книги. */
interface BookSource {
    suspend fun search(title: String, author: String, subject: String = ""): List<Book>
    suspend fun description(bookId: String): String?
}
