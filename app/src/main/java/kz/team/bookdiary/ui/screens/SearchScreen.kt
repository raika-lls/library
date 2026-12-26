package kz.team.bookdiary.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kz.team.bookdiary.ui.AppViewModel
import kz.team.bookdiary.ui.BookCover
import kz.team.bookdiary.ui.SearchState
import kz.team.bookdiary.ui.theme.BookTheme

private val genres = listOf(
    Triple("🧙", "Фэнтези", "fantasy"),
    Triple("💕", "Романы", "romance"),
    Triple("🔍", "Детективы", "detective"),
    Triple("🚀", "Фантастика", "science fiction"),
    Triple("🏛️", "Классика", "classics"),
    Triple("🧸", "Детские", "children"),
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(vm: AppViewModel, onOpen: (String) -> Unit, onAddOwn: () -> Unit) {
    val title by vm.title.collectAsStateWithLifecycle()
    val author by vm.author.collectAsStateWithLifecycle()
    val searchState by vm.searchState.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SearchForm(title, author, vm::onTitleChange, vm::onAuthorChange, vm::search, vm::clearSearch)
        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            when (val state = searchState) {
                SearchState.Idle -> Column(
                    Modifier.verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("🔎📚", fontSize = 56.sp)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                        genres.forEach { (icon, name, subject) ->
                            FilledTonalButton({ vm.searchSubject(subject) }) { Text("$icon $name") }
                        }
                    }
                }
                SearchState.Loading -> CircularProgressIndicator()
                SearchState.Empty -> Text("🤷 Ничего не найдено")
                is SearchState.Error -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("📡", fontSize = 48.sp)
                    Text(state.message, color = MaterialTheme.colorScheme.error)
                    Button(vm::retry) { Text("Повторить") }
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
                                    book.rating?.let { Text("⭐ %.1f".format(it)) }
                                }
                            }
                        }
                    }
                }
            }
        }
        OutlinedButton(onAddOwn, Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
            Text("➕ Нет нужной книги? Добавить свою")
        }
    }
}

/** Stateless composable: состояние поднято наверх (state hoisting). */
@Composable
fun SearchForm(
    title: String,
    author: String,
    onTitleChange: (String) -> Unit,
    onAuthorChange: (String) -> Unit,
    onSearch: () -> Unit,
    onClear: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(title, onTitleChange, Modifier.fillMaxWidth(), label = { Text("📖 Название") }, singleLine = true)
        OutlinedTextField(author, onAuthorChange, Modifier.fillMaxWidth(), label = { Text("✍️ Автор") }, singleLine = true)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onSearch) { Text("Найти") }
            TextButton(onClear) { Text("Очистить") }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun SearchFormPreview() {
    BookTheme { SearchForm("Абай", "", {}, {}, {}, {}) }
}
