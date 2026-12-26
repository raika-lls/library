package kz.team.bookdiary.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kz.team.bookdiary.model.Catalog
import kz.team.bookdiary.model.Shelf
import kz.team.bookdiary.ui.*
import kz.team.bookdiary.ui.theme.*
import java.time.LocalDate

private const val ALL = "Все"
private const val FAVORITES = "Избранное"

/** Главная: поиск, книга дня, жанры, готовые книги и «Продолжить чтение». */
@Composable
fun FeedScreen(vm: AppViewModel, onSearch: () -> Unit, onOpen: (String) -> Unit) {
    val data by vm.data.collectAsStateWithLifecycle()
    var genre by rememberSaveable { mutableStateOf(ALL) }
    val today = Catalog.books[(LocalDate.now().toEpochDay() % Catalog.books.size).toInt()]
    val shown = when (genre) {
        ALL -> Catalog.books
        FAVORITES -> data.favorites.mapNotNull { vm.book(it) }
        else -> Catalog.books.filter { it.genre == genre }
    }
    val reading = vm.booksOn(data, Shelf.READING)

    LazyColumn(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Beige, Cream))).statusBarsPadding(),
        contentPadding = PaddingValues(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text("Книжный уголок", style = MaterialTheme.typography.headlineSmall)
                CoinBadge(data.coins)
            }
        }
        item {
            Surface(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(50)).clickable(onClick = onSearch),
                color = androidx.compose.ui.graphics.Color.White, shape = RoundedCornerShape(50),
            ) {
                Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Filled.Search, null)
                    Text("Искать книги…", color = Wood)
                }
            }
        }
        item {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(22.dp))
                    .background(Sand).clickable { onOpen(today.id) }.padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("🔥 Книга дня", style = MaterialTheme.typography.labelMedium)
                    Text(today.title, style = MaterialTheme.typography.titleLarge, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    Text("${today.author} (${today.year})", style = MaterialTheme.typography.bodySmall)
                    Text("Подробнее…", color = Brick)
                }
                BookCover(today)
            }
        }
        item {
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf(ALL, FAVORITES) + Catalog.genres) { name ->
                    FilterChip(selected = genre == name, onClick = { genre = name }, label = { Text(name) })
                }
            }
        }
        item {
            if (shown.isEmpty()) {
                Text("Нажмите на сердечко у книги, и она появится здесь", Modifier.padding(16.dp))
            } else {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(shown, key = { it.id }) { book ->
                        BookCard(book, book.id in data.favorites, { vm.toggleFavorite(book.id) }, { onOpen(book.id) }, Modifier.width(140.dp))
                    }
                }
            }
        }
        if (reading.isNotEmpty()) {
            item { Text("Продолжить чтение", Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.titleLarge) }
            items(reading, key = { "reading-" + it.id }) { book ->
                Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp).clickable { onOpen(book.id) }) {
                    Row(Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        BookCover(book, Modifier.size(56.dp, 80.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(book.title, style = MaterialTheme.typography.titleSmall)
                            Text(book.author, style = MaterialTheme.typography.bodySmall)
                            val page = data.pagesRead[book.id] ?: 0
                            val part = if (book.pages > 0) (page / book.pages.toFloat()).coerceIn(0f, 1f) else 0f
                            LinearProgressIndicator(progress = { part }, Modifier.fillMaxWidth(), color = Wheat)
                        }
                    }
                }
            }
        }
    }
}
