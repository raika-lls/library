package kz.team.bookdiary.ui.screens

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
        Text("Книга не найдена. Вернитесь назад и откройте её снова.", Modifier.padding(16.dp))
        return
    }
    LaunchedEffect(bookId) { vm.loadDescription(bookId) }
    val shelf = data.shelves[bookId]
    val context = LocalContext.current
    var celebrate by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.attachFile(bookId, uri) {
            Toast.makeText(context, "Подходят только файлы PDF и TXT", Toast.LENGTH_LONG).show()
        }
    }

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
                    Fact(if (book.pages > 0) book.pages.toString() else "—", "Страниц")
                    Fact(if (book.year > 0) book.year.toString() else "—", "Год")
                    IconButton(
                        { vm.toggleFavorite(bookId) },
                        Modifier.semantics { contentDescription = "В избранное" },
                    ) { HeartCoin(28.dp, bookId in data.favorites) }
                }
            }
            if (shelf != null) Text("Сейчас на полке «${shelf.title}»")

            if (book.filePath != null) {
                Button(onRead, Modifier.fillMaxWidth()) { Text("📖 Читать") }
            }
            OutlinedButton({ picker.launch(arrayOf("application/pdf", "application/epub+zip", "application/octet-stream", "text/plain")) }, Modifier.fillMaxWidth()) {
                Text(if (book.fileName == null) "📎 Загрузить файл книги (PDF, TXT)" else "📎 ${book.fileName}")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button({ vm.moveToShelf(bookId, Shelf.READING) }, Modifier.weight(1f), enabled = shelf != Shelf.READING) {
                    Text("Читаю")
                }
                Button({
                    if (bookId !in data.rewardedBooks) celebrate = true
                    vm.moveToShelf(bookId, Shelf.DONE)
                }, Modifier.weight(1f), enabled = shelf != Shelf.DONE) { Text("Прочитал") }
            }

            if (shelf == Shelf.READING && book.pages > 0 && book.filePath == null) {
                val page = (data.pagesRead[bookId] ?: 0).coerceAtMost(book.pages)
                Text("Страница $page из ${book.pages}")
                Slider(page.toFloat(), { vm.setPages(bookId, it.toInt()) }, valueRange = 0f..book.pages.toFloat())
            }
            OutlinedButton(onChat, Modifier.fillMaxWidth()) { Text("💬 Группа этой книги") }
            OutlinedButton({
                val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_TEXT, "Советую книгу «${book.title}», ${book.author}")
                context.startActivity(Intent.createChooser(send, "Поделиться"))
            }, Modifier.fillMaxWidth()) { Text("Поделиться") }
            val noDescription = when {
                !bookId.startsWith("OL") -> "Без описания"
                bookId in failed -> "Не удалось загрузить описание"
                else -> "Загружаю описание…"
            }
            Text(book.description ?: noDescription, Modifier.fillMaxWidth())
            if (book.description == null && bookId in failed) {
                TextButton({ vm.loadDescription(bookId) }) { Text("Повторить") }
            }
            if (shelf != null) TextButton({ vm.remove(bookId) }) { Text("Убрать с полки") }
        }
        if (celebrate) Confetti { celebrate = false }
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
