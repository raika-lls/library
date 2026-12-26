package kz.team.bookdiary.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kz.team.bookdiary.model.DemoBookSource
import kz.team.bookdiary.ui.AppViewModel
import kz.team.bookdiary.ui.BookCover
import kz.team.bookdiary.ui.SearchState

@Composable
fun SearchScreen(vm: AppViewModel, onOpen: (String) -> Unit) {
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Поиск книг", style = MaterialTheme.typography.headlineSmall)
        OutlinedTextField(vm.title, { vm.title = it }, Modifier.fillMaxWidth(), label = { Text("Название") }, singleLine = true)
        OutlinedTextField(vm.author, { vm.author = it }, Modifier.fillMaxWidth(), label = { Text("Автор") }, singleLine = true)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(vm::search) { Text("Найти") }
            OutlinedButton({ onOpen(DemoBookSource.books.random().id) }) { Text("🎲 Что почитать?") }
        }
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            when (val state = vm.searchState) {
                SearchState.Idle -> Text("Введите название или автора")
                SearchState.Loading -> CircularProgressIndicator()
                SearchState.Empty -> Text("Ничего не найдено")
                is SearchState.Error -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(state.message, color = MaterialTheme.colorScheme.error)
                    Button(vm::search) { Text("Повторить") }
                }
                is SearchState.Success -> LazyColumn(
                    Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(state.books, key = { it.id }) { book ->
                        Card(Modifier.fillMaxWidth().clickable { onOpen(book.id) }) {
                            Row(Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                BookCover(book)
                                Column {
                                    Text(book.title, style = MaterialTheme.typography.titleMedium)
                                    Text(book.author)
                                    Text(book.year.toString())
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
