package kz.team.bookdiary.ui.screens

import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kz.team.bookdiary.model.Shelf
import kz.team.bookdiary.model.booksOn
import kz.team.bookdiary.ui.LibraryViewModel
import kz.team.bookdiary.ui.ReminderCard
import kz.team.bookdiary.ui.ReminderViewModel
import kz.team.bookdiary.ui.WoodShelf

@Composable
fun ShelvesScreen(vm: LibraryViewModel, reminders: ReminderViewModel, onOpen: (String) -> Unit) {
    val data by vm.data.collectAsStateWithLifecycle()
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        ReminderCard(reminders)
        Shelf.entries.forEach { shelf ->
            val books = data.booksOn(shelf)
            Text("${shelf.title} (${books.size})", style = MaterialTheme.typography.titleLarge)
            WoodShelf(books, "Полка пустая", onOpen)
        }
    }
}
