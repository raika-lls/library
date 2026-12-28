package kz.team.bookdiary.model

/** Правила коинов и достижений: чистые функции, их легко тестировать. */
object Rules {
    const val COINS_PER_BOOK = 50

    val achievements = listOf(
        Achievement("first_book", "Алғашқы оқылған кітап", 30),
        Achievement("three_books", "Үш кітап оқылды", 100),
        Achievement("first_message", "Чаттағы алғашқы хабарлама", 20),
    )

    val decorations = listOf(
        Decoration("plant", "🪴", "Гүл", 40),
        Decoration("candle", "🕯️", "Шырақ", 30),
        Decoration("tea", "☕", "Бір кесе шай", 50),
        Decoration("cat", "🐈", "Мысық", 120),
        Decoration("picture", "🖼️", "Сурет", 80),
        Decoration("bear", "🧸", "Аю", 70),
        Decoration("moon", "🌙", "Түнгі шам", 90),
        Decoration("radio", "📻", "Радио", 100),
    )

    fun moveToShelf(data: AppData, bookId: String, shelf: Shelf): AppData {
        var result = data.copy(shelves = data.shelves + (bookId to shelf))
        // Коины за книгу даются один раз, даже если переносить её туда-сюда
        if (shelf == Shelf.DONE && bookId !in data.rewardedBooks) {
            result = result.copy(
                coins = result.coins + COINS_PER_BOOK,
                rewardedBooks = result.rewardedBooks + bookId,
            )
        }
        return grantAchievements(result)
    }

    fun remove(data: AppData, bookId: String) = data.copy(shelves = data.shelves - bookId)

    fun toggleFavorite(data: AppData, book: Book): AppData =
        if (book.id in data.favorites) data.copy(favorites = data.favorites - book.id)
        else data.copy(favorites = data.favorites + book.id, books = data.books + (book.id to book))

    fun buy(data: AppData, item: Decoration): AppData {
        if (item.id in data.owned || data.coins < item.price) return data
        return data.copy(
            coins = data.coins - item.price,
            owned = data.owned + item.id,
            placed = data.placed + item.id,
        )
    }

    fun togglePlaced(data: AppData, id: String): AppData = when {
        id !in data.owned -> data
        id in data.placed -> data.copy(placed = data.placed - id)
        else -> data.copy(placed = data.placed + id)
    }

    fun send(data: AppData, bookId: String, text: String): AppData {
        if (text.isBlank() || bookId !in data.joinedChats) return data
        val messages = data.chats[bookId].orEmpty() + Message("Сіз", text.trim(), true)
        return grantAchievements(data.copy(chats = data.chats + (bookId to messages)))
    }

    private fun grantAchievements(data: AppData): AppData {
        val earned = buildSet {
            if (data.rewardedBooks.isNotEmpty()) add("first_book")
            if (data.rewardedBooks.size >= 3) add("three_books")
            if (data.chats.values.flatten().any { it.mine }) add("first_message")
        }
        val fresh = achievements.filter { it.id in earned && it.id !in data.achievements }
        return data.copy(
            coins = data.coins + fresh.sumOf { it.reward },
            achievements = data.achievements + fresh.map { it.id },
        )
    }

    /** Книга сохраняется вместе с отзывом, чтобы профиль мог показать её название. */
    fun saveReview(data: AppData, book: Book, review: Review): AppData = data.copy(
        books = data.books + (book.id to book),
        reviews = data.reviews.orEmpty() + (book.id to review),
    )
}
