package kz.team.bookdiary.ui

import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kz.team.bookdiary.AppContainer
import kz.team.bookdiary.BookDiaryApp

/** Передаёт каждой ViewModel зависимости из контейнера. */
val ViewModelFactory = viewModelFactory {
    initializer { AuthViewModel(container.users) }
    initializer { SearchViewModel(container.books, container.users) }
    initializer { LibraryViewModel(container.users, container.books) }
    initializer { ChatViewModel(createSavedStateHandle(), container.users, container.books) }
    initializer { ReminderViewModel(container.users, container.reminders) }
}

private val CreationExtras.container: AppContainer
    get() = (this[APPLICATION_KEY] as BookDiaryApp).container
