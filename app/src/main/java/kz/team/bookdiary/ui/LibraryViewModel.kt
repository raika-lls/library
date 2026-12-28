package kz.team.bookdiary.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kz.team.bookdiary.data.BookRepository
import kz.team.bookdiary.data.UserRepository
import kz.team.bookdiary.model.*

/** Разовые события: в отличие от состояния, после поворота экрана не повторяются (лекция 12). */
sealed interface LibraryEvent {
    data class BookAdded(val id: String) : LibraryEvent
    data object FileFailed : LibraryEvent
}

/** Книги пользователя: полки, чтение, избранное, награды и уголок. */
class LibraryViewModel(
    private val users: UserRepository,
    private val books: BookRepository,
) : ViewModel() {
    val data: StateFlow<AppData> = users.data
    val found: StateFlow<Map<String, Book>> = books.found

    private val _events = MutableSharedFlow<LibraryEvent>()
    val events: SharedFlow<LibraryEvent> = _events.asSharedFlow()

    // Книги, описание которых загрузить не получилось
    private val _failed = MutableStateFlow<Set<String>>(emptySet())
    val failed: StateFlow<Set<String>> = _failed.asStateFlow()

    fun book(id: String): Book? = data.value.book(id, found.value)

    fun loadDescription(id: String) {
        val book = book(id) ?: return
        if (book.description != null || !id.startsWith("OL")) return
        _failed.update { it - id }
        viewModelScope.launch {
            try {
                val text = books.description(id)
                // Берём книгу из свежих данных: пока шла загрузка, она могла измениться
                users.update { data ->
                    val saved = data.books[id] ?: return@update data
                    data.copy(books = data.books + (id to saved.copy(description = text)))
                }
            } catch (e: TimeoutCancellationException) {
                _failed.update { it + id }
            } catch (e: CancellationException) {
                throw e // отмену корутины нельзя проглатывать
            } catch (e: Exception) {
                _failed.update { it + id }
            }
        }
    }

    fun addOwnBook(title: String, author: String, description: String, cover: Uri?, file: Uri?) {
        viewModelScope.launch {
            val saved = file?.let { users.importBook(it) }
            if (file != null && saved == null) {
                _events.emit(LibraryEvent.FileFailed)
                return@launch
            }
            val book = Book(
                id = "my-${System.currentTimeMillis()}",
                title = title.trim(),
                author = author.trim().ifEmpty { "Автор неизвестен" },
                year = 0,
                pages = 0,
                coverUrl = cover?.let { users.importCover(it) },
                description = description.trim().ifEmpty { null },
                filePath = saved?.first,
                fileName = saved?.second,
            )
            users.update { Rules.moveToShelf(it.copy(books = it.books + (book.id to book)), book.id, Shelf.READING) }
            _events.emit(LibraryEvent.BookAdded(book.id))
        }
    }

    /** Запоминает, на какой странице остановились. */
    fun savePosition(id: String, page: Int, total: Int) {
        val book = book(id) ?: return
        users.update {
            it.copy(books = it.books + (id to book.copy(pages = total)), pagesRead = it.pagesRead + (id to page))
        }
    }

    /** Открыли книгу читать: она попадает на полку «Читаю», если ещё нигде не стоит. */
    fun startReading(id: String) {
        if (id !in data.value.shelves) moveToShelf(id, Shelf.READING)
    }

    fun toggleFavorite(id: String) {
        val book = book(id) ?: return
        users.update { Rules.toggleFavorite(it, book) }
    }

    fun moveToShelf(id: String, shelf: Shelf) {
        val book = book(id) ?: return
        users.update { Rules.moveToShelf(it.copy(books = it.books + (id to book)), id, shelf) }
    }

    fun remove(id: String) = users.update { Rules.remove(it, id) }
    fun setPages(id: String, pages: Int) = users.update { it.copy(pagesRead = it.pagesRead + (id to pages)) }
    fun buy(item: Decoration) = users.update { Rules.buy(it, item) }
    fun togglePlaced(id: String) = users.update { Rules.togglePlaced(it, id) }
    fun updateProfile(name: String, bio: String) = users.update {
        it.copy(displayName = name.trim().take(30).ifEmpty { null }, bio = bio.trim().take(150).ifEmpty { null })
    }

    fun setAvatar(uri: Uri) {
        viewModelScope.launch {
            val path = users.importCover(uri) ?: return@launch
            users.update { it.copy(avatarPath = path) }
        }
    }

    fun saveReview(id: String, rating: Int, text: String, recommend: Boolean) {
        val book = book(id) ?: return
        users.update { Rules.saveReview(it, book, Review(rating.coerceIn(1, 5), text.trim().take(1000), recommend)) }
    }

    fun deleteReview(id: String) = users.update { it.copy(reviews = it.reviews.orEmpty() - id) }

    fun setLanguage(language: String) = users.update { it.copy(language = language) }
    fun setShelfColor(index: Int) = users.update { it.copy(shelfColor = index.coerceIn(0, 5)) }

    fun addSticker(uri: Uri) {
        viewModelScope.launch {
            val saved = users.importSticker(uri) ?: return@launch
            users.update { it.copy(stickerPaths = it.stickerPaths.orEmpty() + saved) }
        }
    }

    fun removeSticker(path: String) = users.update { it.copy(stickerPaths = it.stickerPaths.orEmpty() - path) }
}
