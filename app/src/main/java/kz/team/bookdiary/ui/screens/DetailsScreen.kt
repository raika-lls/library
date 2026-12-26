package kz.team.bookdiary.ui.screens

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.content.Intent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kz.team.bookdiary.model.Shelf
import kz.team.bookdiary.ui.AppViewModel
import kz.team.bookdiary.ui.BookCover
import kz.team.bookdiary.ui.theme.*

@Composable
fun DetailsScreen(vm: AppViewModel, bookId: String, onBack: () -> Unit, onChat: () -> Unit) {
    val book = vm.book(bookId) ?: return
    val data by vm.data.collectAsStateWithLifecycle()
    val shelf = data.shelves[bookId]
    val context = LocalContext.current
    var celebrate by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            TextButton(onBack, Modifier.align(Alignment.Start)) { Text("← Назад") }
            BookCover(book, Modifier.size(150.dp, 220.dp))
            Text(book.title, style = MaterialTheme.typography.headlineSmall)
            Text("${book.author}, ${book.year}")
            if (shelf != null) Text("Сейчас на полке «${shelf.title}»")

            Button({ vm.moveToShelf(bookId, Shelf.READING) }, Modifier.fillMaxWidth(), enabled = shelf != Shelf.READING) {
                Text("Читаю")
            }
            Button({
                if (bookId !in data.rewardedBooks) celebrate = true
                vm.moveToShelf(bookId, Shelf.DONE)
            }, Modifier.fillMaxWidth(), enabled = shelf != Shelf.DONE) { Text("Прочитал") }

            if (shelf == Shelf.READING) {
                val page = data.pagesRead[bookId] ?: 0
                LinearProgressIndicator(progress = { page / book.pages.toFloat() }, Modifier.fillMaxWidth())
                Text("Страница $page из ${book.pages}")
                Slider(page.toFloat(), { vm.setPages(bookId, it.toInt()) }, valueRange = 0f..book.pages.toFloat())
            }
            OutlinedButton(onChat, Modifier.fillMaxWidth()) { Text("💬 Чат книги") }
            OutlinedButton({
                val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_TEXT, "Советую книгу «${book.title}», ${book.author}")
                context.startActivity(Intent.createChooser(send, "Поделиться"))
            }, Modifier.fillMaxWidth()) { Text("Поделиться") }
            if (shelf != null) TextButton({ vm.remove(bookId) }) { Text("Убрать с полки") }
        }
        if (celebrate) Confetti { celebrate = false }
    }
}

@Composable
private fun Confetti(onEnd: () -> Unit) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(1800))
        onEnd()
    }
    val colors = listOf(Brick, Wheat, Terracotta, Brown)
    Canvas(Modifier.fillMaxSize()) {
        repeat(80) { i ->
            val x = size.width * ((i * 37) % 100) / 100f
            val speed = 0.6f + (i % 7) * 0.1f
            val y = size.height * progress.value * speed
            drawCircle(colors[i % colors.size], radius = 8f + i % 5, center = Offset(x, y))
        }
    }
}
