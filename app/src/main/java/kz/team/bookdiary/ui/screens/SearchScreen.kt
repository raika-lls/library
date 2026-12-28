package kz.team.bookdiary.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import kz.team.bookdiary.ui.BookCard
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import kz.team.bookdiary.ui.SearchState
import kz.team.bookdiary.ui.theme.BookTheme

private val genres = listOf(
    Triple("🧙", "Фэнтези", "fantasy"),
    Triple("💕", "Романдар", "romance"),
    Triple("🔍", "Детектив", "detective"),
    Triple("🚀", "Фантастика", "science fiction"),
    Triple("🏛️", "Классика", "classics"),
    Triple("🧸", "Балаларға", "children"),
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(vm: AppViewModel, onOpen: (String) -> Unit, onAddOwn: () -> Unit) {
    val title by vm.title.collectAsStateWithLifecycle()
    val author by vm.author.collectAsStateWithLifecycle()
    val online by vm.online.collectAsStateWithLifecycle()
    val searchState by vm.searchState.collectAsStateWithLifecycle()
    val data by vm.data.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SearchForm(title, author, vm::onTitleChange, vm::onAuthorChange, vm::search, vm::clearSearch)
        val saved = searchState as? SearchState.Success
        if (saved?.offline == true) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    if (!online) Text("Интернет байланысы жоқ")
                    Text("Сақталған іздеу нәтижелері", style = MaterialTheme.typography.labelLarge)
                }
                if (saved.canRetry) {
                    TextButton(vm::retry) { Text("Қайталау") }
                }
            }
        }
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
                SearchState.Empty -> Text("🤷 Ештеңе табылмады")
                is SearchState.Error -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("📡", fontSize = 48.sp)
                    Text(state.message, color = MaterialTheme.colorScheme.error)
                    Button(vm::retry) { Text("Қайталау") }
                }
                is SearchState.Success -> LazyVerticalGrid(
                    GridCells.Adaptive(150.dp), Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(state.books, key = { it.id }) { book ->
                        BookCard(book, book.id in data.favorites, { vm.toggleFavorite(book.id) }, { onOpen(book.id) })
                    }
                }
            }
        }
        OutlinedButton(onAddOwn, Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
            Text("➕ Керек кітап жоқ па? Өзіңіз қосыңыз")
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
        OutlinedTextField(title, onTitleChange, Modifier.fillMaxWidth(), label = { Text("📖 Атауы") }, singleLine = true)
        OutlinedTextField(author, onAuthorChange, Modifier.fillMaxWidth(), label = { Text("✍️ Авторы") }, singleLine = true)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onSearch) { Text("Табу") }
            TextButton(onClear) { Text("Тазалау") }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun SearchFormPreview() {
    BookTheme { SearchForm("Абай", "", {}, {}, {}, {}) }
}
