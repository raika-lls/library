package kz.team.bookdiary.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kz.team.bookdiary.model.Rules
import kz.team.bookdiary.model.Shelf
import kz.team.bookdiary.ui.AppViewModel
import kz.team.bookdiary.model.Book
import kz.team.bookdiary.ui.CoinBadge
import kz.team.bookdiary.ui.theme.*

/** Главный экран: только уголок. Украшения сверху, книжные полки снизу. */
@Composable
fun HomeScreen(vm: AppViewModel, onShop: () -> Unit, onAddBook: () -> Unit, onOpen: (String) -> Unit) {
    val data by vm.data.collectAsStateWithLifecycle()
    val placed = Rules.decorations.filter { it.id in data.placed }
    val books = vm.booksOn(data, Shelf.READING) + vm.booksOn(data, Shelf.DONE)
    // null обозначает квадрат с плюсом; по шесть предметов на полку (минимум три полки)
    val rows = (books + null).chunked(6).let { it + List(maxOf(0, 3 - it.size)) { emptyList() } }

    Column(
        Modifier.fillMaxSize().background(Beige).verticalScroll(rememberScrollState()).padding(16.dp),
    ) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            CoinBadge(data.coins)
            FilledTonalIconButton(onShop, Modifier.size(52.dp).semantics { contentDescription = "Украсить уголок" }) {
                Text("🛍️", fontSize = 24.sp)
            }
        }
        // Полка для украшений
        Row(
            Modifier.fillMaxWidth().height(120.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.Bottom,
        ) {
            // Шесть мест в ряду, остальные украшения уходят в ряд ниже
            placed.take(6).forEach { Text(it.emoji, fontSize = 40.sp) }
        }
        Plank()
        if (placed.size > 6) {
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), Arrangement.SpaceEvenly) {
                placed.drop(6).forEach { Text(it.emoji, fontSize = 40.sp) }
            }
            Plank()
        }
        // Книжный шкаф
        rows.forEach { row ->
            Row(
                Modifier.fillMaxWidth().height(140.dp).padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                row.forEach { book ->
                    if (book == null) AddBookTile(onAddBook)
                    else BookSpine(book) { onOpen(book.id) }
                }
            }
            Plank()
        }
    }
}

@Composable
private fun Plank() {
    Box(Modifier.fillMaxWidth().height(16.dp).background(Wood, RoundedCornerShape(4.dp)))
}

@Composable
private fun AddBookTile(onClick: () -> Unit) {
    Box(
        Modifier.size(64.dp).clip(RoundedCornerShape(12.dp)).background(Cream)
            .border(2.dp, Brick, RoundedCornerShape(12.dp))
            .clickable(onClickLabel = "Добавить книгу", onClick = onClick)
            .semantics { contentDescription = "Добавить книгу" },
        contentAlignment = Alignment.Center,
    ) {
        Text("+", fontSize = 40.sp, color = Brick)
    }
}

/** Книга стоит боком: виден только корешок с названием. */
@Composable
private fun BookSpine(book: Book, onClick: () -> Unit) {
    val colors = listOf(Brick, Brown, Terracotta, Color(0xFF7A5230), Color(0xFF9C6B3C))
    val seed = Math.floorMod(book.id.hashCode(), 100)
    Box(
        Modifier.size(width = (36 + seed % 3 * 5).dp, height = (112 + seed % 4 * 7).dp)
            .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
            .background(colors[seed % colors.size])
            .clickable(onClickLabel = book.title, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            book.title, color = Cream, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.vertical().rotate(-90f).padding(horizontal = 6.dp),
        )
    }
}

/** Меняет местами ширину и высоту, чтобы повёрнутый текст поместился вдоль корешка. */
private fun Modifier.vertical() = layout { measurable, constraints ->
    val placeable = measurable.measure(Constraints(maxWidth = constraints.maxHeight))
    layout(placeable.height, placeable.width) {
        placeable.place(
            x = -(placeable.width - placeable.height) / 2,
            y = -(placeable.height - placeable.width) / 2,
        )
    }
}
