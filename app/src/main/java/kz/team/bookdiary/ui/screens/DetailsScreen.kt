package kz.team.bookdiary.ui.screens

import android.content.Intent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kz.team.bookdiary.model.Catalog
import kz.team.bookdiary.model.Review
import kz.team.bookdiary.model.Shelf
import kz.team.bookdiary.ui.AppViewModel
import kz.team.bookdiary.ui.BookCover
import kz.team.bookdiary.ui.HeartCoin
import kz.team.bookdiary.ui.theme.*

@Composable
fun DetailsScreen(vm: AppViewModel, bookId: String, onChat: () -> Unit, onRead: () -> Unit) {
    val data by vm.data.collectAsStateWithLifecycle()
    val found by vm.found.collectAsStateWithLifecycle()
    val failed by vm.failed.collectAsStateWithLifecycle()
    val book = data.books[bookId] ?: found[bookId] ?: Catalog.find(bookId)
    if (book == null) {
        Text("Кітап табылмады. Артқа қайтып, қайта ашыңыз.", Modifier.padding(16.dp))
        return
    }
    val online by vm.online.collectAsStateWithLifecycle()
    var retry by remember(bookId) { mutableIntStateOf(0) }
    LaunchedEffect(bookId, online, retry) { vm.loadDescription(bookId, online) }
    val shelf = data.shelves[bookId]
    val context = LocalContext.current
    var celebrate by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Beige, Cream, Cream)))) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            BookCover(book, Modifier.size(150.dp, 220.dp).shadow(12.dp, RoundedCornerShape(6.dp)))
            Text(book.title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
            Text(book.author, color = Wood)
            Surface(color = Color.White, shape = RoundedCornerShape(18.dp)) {
                Row(Modifier.fillMaxWidth().padding(12.dp), Arrangement.SpaceEvenly, Alignment.CenterVertically) {
                    Fact(book.rating?.let { "⭐ %.1f".format(it) } ?: "—", "Рейтинг")
                    Fact(if (book.pages > 0) book.pages.toString() else "—", "Бет")
                    Fact(if (book.year > 0) book.year.toString() else "—", "Жыл")
                    IconButton(
                        { vm.toggleFavorite(bookId) },
                        Modifier.semantics { contentDescription = "Таңдаулыға" },
                    ) { HeartCoin(28.dp, bookId in data.favorites) }
                }
            }
            if (shelf != null) Text("Қазір «${shelf.title}» сөресінде")

            val canRead = book.filePath != null || Catalog.hasText(bookId)
            if (canRead) {
                Button({ vm.startReading(bookId); onRead() }, Modifier.fillMaxWidth()) { Text("📖 Офлайн оқу") }
            } else {
                Text("Бұл кітаптың мәтіні қолданбада жоқ, тек сипаттамасы бар.", color = Wood, textAlign = TextAlign.Center)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button({ vm.moveToShelf(bookId, Shelf.READING) }, Modifier.weight(1f), enabled = shelf != Shelf.READING) {
                    Text("Оқып жүрмін")
                }
                Button({
                    if (bookId !in data.rewardedBooks) celebrate = true
                    vm.moveToShelf(bookId, Shelf.DONE)
                }, Modifier.weight(1f), enabled = shelf != Shelf.DONE) { Text("Оқыдым") }
            }

            if (shelf == Shelf.READING && book.pages > 0 && !canRead) {
                val page = (data.pagesRead[bookId] ?: 0).coerceAtMost(book.pages)
                Text("${book.pages} беттің $page-беті")
                Slider(page.toFloat(), { vm.setPages(bookId, it.toInt()) }, valueRange = 0f..book.pages.toFloat())
            }
            OutlinedButton(onChat, Modifier.fillMaxWidth()) { Text("💬 Осы кітаптың тобы") }
            OutlinedButton({
                val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_TEXT, "«${book.title}» кітабын ұсынамын, ${book.author}")
                context.startActivity(Intent.createChooser(send, "Бөлісу"))
            }, Modifier.fillMaxWidth()) { Text("Бөлісу") }
            val noDescription = when {
                !bookId.startsWith("OL") -> "Сипаттамасы жоқ"
                bookId in failed && !online -> "Интернет байланысы жоқ. Сипаттама сақталмаған."
                bookId in failed -> "Сипаттама жүктелмеді"
                else -> "Сипаттама жүктелуде…"
            }
            Text(Catalog.find(bookId)?.description ?: book.description ?: noDescription, Modifier.fillMaxWidth())
            if (book.description == null && bookId in failed) {
                TextButton({ retry++ }) { Text("Қайталау") }
            }
            ReviewCard(data.reviews.orEmpty()[bookId], { r, t, rec -> vm.saveReview(bookId, r, t, rec) }, { vm.deleteReview(bookId) })
            if (shelf != null) TextButton({ vm.remove(bookId) }) { Text("Сөреден алу") }
        }
        if (celebrate) Confetti { celebrate = false }
    }
}

@Composable
private fun ReviewCard(saved: Review?, onSave: (Int, String, Boolean) -> Unit, onDelete: () -> Unit) {
    var rating by rememberSaveable(saved) { mutableIntStateOf(saved?.rating ?: 0) }
    var text by rememberSaveable(saved) { mutableStateOf(saved?.text.orEmpty()) }
    var recommend by rememberSaveable(saved) { mutableStateOf(saved?.recommend ?: false) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Менің пікірім", style = MaterialTheme.typography.titleMedium)
            Row {
                (1..5).forEach { n ->
                    IconButton({ rating = n }, Modifier.semantics { contentDescription = "Баға $n" }) {
                        HeartCoin(28.dp, n <= rating)
                    }
                }
            }
            OutlinedTextField(text, { text = it.take(1000) }, Modifier.fillMaxWidth(), label = { Text("Не ұнады?") })
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(recommend, { recommend = it })
                Text("  Бұл кітапты ұсынамын")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ onSave(rating, text, recommend) }, enabled = rating > 0) {
                    Text(if (saved == null) "Пікірді сақтау" else "Пікірді жаңарту")
                }
                if (saved != null) TextButton(onDelete) { Text("Өшіру") }
            }
        }
    }
}

@Composable
private fun Fact(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = Wheat, style = MaterialTheme.typography.titleMedium)
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun Confetti(onEnd: () -> Unit) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(1800))
        onEnd()
    }
    val colors = listOf(Rose, Wheat, Terracotta, Sand)
    Canvas(Modifier.fillMaxSize()) {
        repeat(80) { i ->
            val x = size.width * ((i * 37) % 100) / 100f
            val speed = 0.6f + (i % 7) * 0.1f
            val y = size.height * progress.value * speed
            drawCircle(colors[i % colors.size], radius = 8f + i % 5, center = Offset(x, y))
        }
    }
}
