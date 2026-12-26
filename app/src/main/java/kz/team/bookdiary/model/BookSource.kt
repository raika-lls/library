package kz.team.bookdiary.model

import kotlinx.coroutines.delay

/** Контракт поиска. Участник 2 заменит DemoBookSource на Retrofit. */
interface BookSource {
    suspend fun search(title: String, author: String): List<Book>
}

class DemoBookSource : BookSource {
    override suspend fun search(title: String, author: String): List<Book> {
        delay(700) // чтобы был виден индикатор загрузки
        if (title.trim().equals("ошибка", ignoreCase = true)) error("Нет соединения с сервером")
        return books.filter {
            it.title.contains(title.trim(), ignoreCase = true) &&
                it.author.contains(author.trim(), ignoreCase = true)
        }
    }

    companion object {
        val books = listOf(
            Book("1", "Путь Абая", "Мухтар Ауэзов", 1942, 640),
            Book("2", "Кочевники", "Ильяс Есенберлин", 1971, 560),
            Book("3", "Маленький принц", "Антуан де Сент-Экзюпери", 1943, 96),
            Book("4", "Мастер и Маргарита", "Михаил Булгаков", 1967, 480),
            Book("5", "Преступление и наказание", "Фёдор Достоевский", 1866, 672),
            Book("6", "Гордость и предубеждение", "Джейн Остин", 1813, 416),
            Book("7", "1984", "Джордж Оруэлл", 1949, 320),
            Book("8", "Анна Каренина", "Лев Толстой", 1878, 864),
        )
    }
}
