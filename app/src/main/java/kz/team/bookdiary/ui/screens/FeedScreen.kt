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
import kz.team.bookdiary.R
import kz.team.bookdiary.model.Book
import kz.team.bookdiary.model.Catalog
import kz.team.bookdiary.model.Shelf
import kz.team.bookdiary.ui.*
import kz.team.bookdiary.ui.theme.*
import java.time.LocalDate

private const val ALL = "Барлығы"
private const val FAVORITES = "Таңдаулылар"
private const val KAZAKH = "Қазақ әдебиеті"
private val kazakhGenres = setOf(KAZAKH, "Тарихи роман", "Роман", "Психологиялық роман", "Повесть", "Махаббат романы", "Балалар әдебиеті", "Философия", "Поэзия")

@Composable
fun FeedScreen(vm: AppViewModel, onSearch: () -> Unit, onOpen: (String) -> Unit) {
    val data by vm.data.collectAsStateWithLifecycle()
    var genre by rememberSaveable { mutableStateOf(ALL) }
    val readable = Catalog.books.filter { Catalog.hasText(it.id) }
    val today = readable[(LocalDate.now().toEpochDay() % readable.size).toInt()]
    val kazakh = Catalog.books.filter { it.genre in kazakhGenres }
    val shown = when (genre) {
        ALL -> Catalog.books
        FAVORITES -> data.favorites.mapNotNull { vm.book(it) }
        KAZAKH -> kazakh
        else -> Catalog.books.filter { it.genre == genre }
    }
    val reading = vm.booksOn(data, Shelf.READING)

    LazyColumn(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Cream, Beige, Cream))),
        contentPadding = PaddingValues(bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item {
            Box {
                PhotoHeader(R.drawable.header_book, "Кітап бұрышы", height = 190.dp, subtitle = "Қайта келгеніңе қуаныштымыз ✨")
                Box(Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(12.dp)) { CoinBadge(data.coins) }
            }
        }
        item {
            Surface(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(28.dp)).clickable(onClick = onSearch),
                color = androidx.compose.ui.graphics.Color.White,
                shape = RoundedCornerShape(28.dp),
                shadowElevation = 2.dp,
            ) {
                Row(Modifier.padding(horizontal = 18.dp, vertical = 15.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Search, null, tint = Wood)
                    Text("Кітап, автор іздеу…", color = Wood.copy(alpha = 0.7f))
                    Spacer(Modifier.weight(1f))
                    Text("☷", color = Wheat)
                }
            }
        }
        item {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(24.dp))
                    .background(Brush.horizontalGradient(listOf(ColorSand, ColorCream))).clickable { onOpen(today.id) }.padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Surface(color = Cream.copy(alpha = 0.9f), shape = RoundedCornerShape(50)) {
                        Text("✦ КҮН КІТАБЫ", Modifier.padding(horizontal = 10.dp, vertical = 5.dp), color = Brown, style = MaterialTheme.typography.labelSmall)
                    }
                    Text(today.title, style = MaterialTheme.typography.titleLarge, color = Brown, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    Text(today.author, style = MaterialTheme.typography.bodySmall, color = Wood)
                    Text("Толығырақ  →", color = Brick, style = MaterialTheme.typography.labelLarge)
                }
                BookCover(today, Modifier.size(104.dp, 148.dp))
            }
        }
        item {
            Text("Жанрлар", Modifier.padding(horizontal = 18.dp), style = MaterialTheme.typography.titleLarge, color = Brown)
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf(ALL, KAZAKH, FAVORITES) + Catalog.genres.distinct()) { name ->
                    FilterChip(
                        selected = genre == name,
                        onClick = { genre = name },
                        label = { Text(name) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = RoseSoft, selectedLabelColor = Brown),
                    )
                }
            }
        }
        item {
            val full = shown.filter { Catalog.hasText(it.id) || it.filePath != null }
            val preview = shown - full.toSet()
            if (shown.isEmpty()) {
                Text(
                    if (genre == FAVORITES) "Жүрекшені басып, кітапты таңдаулыға қосыңыз." else "Мұнда әзірге кітап жоқ.",
                    Modifier.padding(horizontal = 18.dp), color = Wood,
                )
            }
            val row: @Composable (String, List<Book>) -> Unit = { title, books ->
                if (books.isNotEmpty()) {
                    Text(title, Modifier.padding(horizontal = 18.dp, vertical = 8.dp), style = MaterialTheme.typography.titleLarge, color = Brown)
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(books, key = { it.id }) { book ->
                            BookCard(book, book.id in data.favorites, { vm.toggleFavorite(book.id) }, { onOpen(book.id) }, Modifier.width(148.dp))
                        }
                    }
                }
            }
            row("📖 Қазір оқуға болады", full)
            row("Әзірге тек сипаттама", preview)
        }
        if (reading.isNotEmpty()) {
            item { Text("Оқуды жалғастыру", Modifier.padding(horizontal = 18.dp), style = MaterialTheme.typography.titleLarge, color = Brown) }
            items(reading, key = { "reading-" + it.id }) { book ->
                Card(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp).clickable { onOpen(book.id) },
                    colors = CardDefaults.cardColors(containerColor = androidx.compose.ui.graphics.Color.White),
                    shape = RoundedCornerShape(20.dp),
                ) {
                    Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        BookCover(book, Modifier.size(58.dp, 82.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Text(book.title, style = MaterialTheme.typography.titleSmall, color = Brown)
                            Text(book.author, style = MaterialTheme.typography.bodySmall, color = Wood)
                            val page = data.pagesRead[book.id] ?: 0
                            val part = if (book.pages > 0) (page / book.pages.toFloat()).coerceIn(0f, 1f) else 0f
                            LinearProgressIndicator(progress = { part }, Modifier.fillMaxWidth(), color = Rose, trackColor = RoseSoft)
                        }
                    }
                }
            }
        }
    }
}

private val ColorSand = androidx.compose.ui.graphics.Color(0xFFF0DFC2)
private val ColorCream = androidx.compose.ui.graphics.Color(0xFFFFF9EF)
