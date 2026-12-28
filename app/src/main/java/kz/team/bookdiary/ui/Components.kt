package kz.team.bookdiary.ui

import androidx.compose.foundation.background
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.Canvas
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
import kz.team.bookdiary.model.Catalog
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
        val cover = Catalog.localCover(book.id) ?: book.coverUrl
        if (cover != null) {
            AsyncImage(cover, book.title, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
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

/** Коин в форме нежного сердечка, нарисован на Canvas. */
@Composable
fun HeartCoin(size: Dp = 18.dp, filled: Boolean = true, color: Color = Rose) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val path = Path().apply {
            moveTo(w * 0.5f, h * 0.9f)
            cubicTo(w * -0.1f, h * 0.5f, w * 0.08f, h * 0.05f, w * 0.5f, h * 0.3f)
            cubicTo(w * 0.92f, h * 0.05f, w * 1.1f, h * 0.5f, w * 0.5f, h * 0.9f)
            close()
        }
        drawPath(path, color, style = if (filled) Fill else Stroke(width = w * 0.09f))
    }
}

@Composable
fun CoinText(amount: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        HeartCoin()
        Text(amount)
    }
}

@Composable
fun CoinBadge(coins: Int) {
    Surface(color = RoseSoft, shape = RoundedCornerShape(50)) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            HeartCoin()
            Text(coins.toString(), color = Brown)
        }
    }
}

/** Карточка книги: обложка, рейтинг (если есть) и сердечко «в избранное». */
@Composable
fun BookCard(book: Book, favorite: Boolean, onFavorite: () -> Unit, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.clickable(onClick = onOpen)) {
        Box(
            Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(18.dp)).background(Beige),
            contentAlignment = Alignment.Center,
        ) {
            BookCover(book, Modifier.size(100.dp, 146.dp).shadow(8.dp, RoundedCornerShape(6.dp)))
            book.rating?.let {
                Surface(Modifier.align(Alignment.TopStart).padding(8.dp), color = Cream, shape = RoundedCornerShape(50)) {
                    Text("⭐ %.1f".format(it), Modifier.padding(horizontal = 8.dp, vertical = 2.dp), fontSize = 12.sp)
                }
            }
            IconButton(
                onFavorite,
                Modifier.align(Alignment.TopEnd).semantics { contentDescription = "В избранное: ${book.title}" },
            ) { HeartCoin(22.dp, favorite) }
        }
        Text(book.title, Modifier.padding(top = 6.dp), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(book.author, fontSize = 12.sp, color = Wood, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
