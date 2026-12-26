package kz.team.bookdiary.ui.screens

import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.tooling.preview.Preview
import kz.team.bookdiary.ui.theme.BookTheme
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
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
    val title by vm.title.collectAsStateWithLifecycle()
    val author by vm.author.collectAsStateWithLifecycle()
    val searchState by vm.searchState.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Поиск книг", style = MaterialTheme.typography.headlineSmall)
        SearchForm(
            title = title,
            author = author,
            onTitleChange = vm::onTitleChange,
            onAuthorChange = vm::onAuthorChange,
            onSearch = vm::search,
            onRandom = { onOpen(DemoBookSource.books.random().id) },
        )
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            when (val state = searchState) {
                SearchState.Idle -> LazyVerticalGrid(
                    GridCells.Adaptive(90.dp), Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(DemoBookSource.books, key = { it.id }) { book ->
                        BookCover(book, Modifier.clickable { onOpen(book.id) })
                    }
                }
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

/** Stateless composable: состояние поднято наверх (state hoisting, лекция 11). */
@Composable
fun SearchForm(
    title: String,
    author: String,
    onTitleChange: (String) -> Unit,
    onAuthorChange: (String) -> Unit,
    onSearch: () -> Unit,
    onRandom: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(title, onTitleChange, Modifier.fillMaxWidth(), label = { Text("Название") }, singleLine = true)
        OutlinedTextField(author, onAuthorChange, Modifier.fillMaxWidth(), label = { Text("Автор") }, singleLine = true)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onSearch) { Text("Найти") }
            OutlinedButton(onRandom) { Text("🎲 Что почитать?") }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun SearchFormPreview() {
    BookTheme { SearchForm("Абай", "", {}, {}, {}, {}) }
}
