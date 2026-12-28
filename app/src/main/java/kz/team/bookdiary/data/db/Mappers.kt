package kz.team.bookdiary.data.db

import kz.team.bookdiary.model.AppData
import kz.team.bookdiary.model.Message
import kz.team.bookdiary.model.Review

/** Строки таблиц → одна модель, с которой работают экраны. */
fun UserWithData.toAppData(): AppData {
    val progress = progress.sortedBy { it.position }
    fun ids(filter: (ProgressEntity) -> Boolean) = progress.filter(filter).map { it.bookId }.toSet()
    return AppData(
        coins = user.coins,
        books = books.associate { it.book.id to it.book },
        favorites = ids { it.favorite },
        shelves = progress.mapNotNull { row -> row.shelf?.let { row.bookId to it } }.toMap(),
        pagesRead = progress.mapNotNull { row -> row.page?.let { row.bookId to it } }.toMap(),
        rewardedBooks = ids { it.rewarded },
        achievements = achievements.map { it.achievementId }.toSet(),
        owned = decorations.map { it.itemId }.toSet(),
        placed = decorations.filter { it.placed }.map { it.itemId }.toSet(),
        joinedChats = ids { it.joinedChat },
        chats = messages.sortedBy { it.position }
            .groupBy({ it.bookId }, { Message(it.author, it.text, it.mine) }),
        stickerPaths = stickers.sortedBy { it.position }.map { it.path },
        shelfColor = user.shelfColor,
        language = user.language,
        displayName = user.displayName,
        bio = user.bio,
        avatarPath = user.avatarPath,
        friends = friends.map { it.friendId }.toSet(),
        reminderOn = user.reminderOn,
        reminderHour = user.reminderHour,
        reminderMinute = user.reminderMinute,
        reviews = reviews.sortedBy { it.position }
            .associate { it.bookId to Review(it.rating, it.text, it.recommend) },
    )
}

/** Обратно: модель → строки таблиц. Имя и хеш пароля берутся из [user]. */
fun AppData.toRows(user: UserEntity): UserWithData {
    val name = user.name
    val marked = shelves.keys + favorites + pagesRead.keys + rewardedBooks + joinedChats
    return UserWithData(
        user = user.copy(
            coins = coins,
            shelfColor = shelfColor ?: 0,
            language = language ?: "ru",
            displayName = displayName,
            bio = bio,
            avatarPath = avatarPath,
            reminderOn = reminderOn ?: false,
            reminderHour = reminderHour ?: 20,
            reminderMinute = reminderMinute ?: 0,
        ),
        friends = friends.orEmpty().map { FriendEntity(name, it) },
        books = books.map { (id, book) -> BookEntity(name, book.copy(id = id)) },
        progress = marked.mapIndexed { i, id ->
            ProgressEntity(
                name, id, i, shelves[id], pagesRead[id],
                favorite = id in favorites, rewarded = id in rewardedBooks, joinedChat = id in joinedChats,
            )
        },
        reviews = reviews.orEmpty().entries.mapIndexed { i, (id, it) ->
            ReviewEntity(name, id, i, it.rating, it.text, it.recommend)
        },
        messages = chats.flatMap { (id, list) ->
            list.mapIndexed { i, it -> MessageEntity(name, id, i, it.author, it.text, it.mine) }
        },
        decorations = owned.map { DecorationEntity(name, it, it in placed) },
        achievements = achievements.map { AchievementEntity(name, it) },
        stickers = stickerPaths.orEmpty().distinct().mapIndexed { i, path -> StickerEntity(name, path, i) },
    )
}
