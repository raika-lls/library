package kz.team.bookdiary.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kz.team.bookdiary.model.Book
import kz.team.bookdiary.ui.theme.*

@Composable
fun BookCover(book: Book, modifier: Modifier = Modifier) {
    val palette = listOf(Brick, Brown, Terracotta, Color(0xFF7A5230))
    Box(
        modifier.size(84.dp, 122.dp).clip(RoundedCornerShape(6.dp))
            .background(palette[Math.floorMod(book.id.hashCode(), palette.size)]),
        contentAlignment = Alignment.Center,
    ) {
        // Без обложки показываем название на цветном фоне
        Text(
            book.title, color = Cream, fontSize = 12.sp, fontFamily = FontFamily.Serif,
            textAlign = TextAlign.Center, maxLines = 5, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(6.dp),
        )
        if (book.coverUrl != null) {
            AsyncImage(book.coverUrl, book.title, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
    }
}

@Composable
fun WoodShelf(books: List<Book>, emptyText: String, onOpen: (String) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        if (books.isEmpty()) {
            Box(Modifier.fillMaxWidth().height(122.dp), Alignment.Center) { Text(emptyText) }
        } else {
            LazyRow(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(books, key = { it.id }) { BookCover(it, Modifier.clickable { onOpen(it.id) }) }
            }
        }
        Box(Modifier.fillMaxWidth().height(14.dp).background(Wood, RoundedCornerShape(4.dp)))
    }
}

@Composable
fun CoinBadge(coins: Int) {
    Surface(color = Wheat, shape = RoundedCornerShape(50)) {
        Text("🪙 $coins", Modifier.padding(horizontal = 14.dp, vertical = 6.dp), color = Brown)
    }
}
