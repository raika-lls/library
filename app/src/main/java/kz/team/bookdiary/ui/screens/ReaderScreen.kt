package kz.team.bookdiary.ui.screens

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kz.team.bookdiary.model.splitPages
import kz.team.bookdiary.model.decodeText
import kz.team.bookdiary.ui.AppViewModel
import java.io.File

private data class Page(val total: Int, val image: Bitmap? = null, val text: String? = null)

/** Открывает страницу PDF или TXT. Чтение файла идёт вне главного потока. */
private fun readPage(path: String, index: Int): Page {
    val file = File(path)
    if (path.endsWith(".txt")) {
        require(file.length() < 5_000_000) { "Слишком большой файл" }
        val pages = splitPages(decodeText(file.readBytes()))
        return Page(pages.size, text = pages[index.coerceIn(0, pages.lastIndex)])
    }
    ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
        PdfRenderer(descriptor).use { pdf ->
            pdf.openPage(index.coerceIn(0, pdf.pageCount - 1)).use { page ->
                val width = 1080
                val height = (width.toLong() * page.height / page.width).toInt().coerceIn(1, 4000)
                val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                bitmap.eraseColor(android.graphics.Color.WHITE)
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                return Page(pdf.pageCount, image = bitmap)
            }
        }
    }
}

@Composable
fun ReaderScreen(vm: AppViewModel, bookId: String) {
    val path = vm.book(bookId)?.filePath
    var index by rememberSaveable { mutableIntStateOf(((vm.data.value.pagesRead[bookId] ?: 1) - 1).coerceAtLeast(0)) }
    var page by remember { mutableStateOf<Page?>(null) }
    var failed by remember { mutableStateOf(false) }

    LaunchedEffect(path, index) {
        if (path == null) {
            failed = true
            return@LaunchedEffect
        }
        val result = withContext(Dispatchers.IO) { runCatching { readPage(path, index) } }
        result.onSuccess {
            page = it
            vm.savePosition(bookId, index + 1, it.total)
        }.onFailure { failed = true }
    }

    Column(Modifier.fillMaxSize().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            val current = page
            when {
                failed -> Text("Не удалось открыть файл")
                current == null -> CircularProgressIndicator()
                current.image != null -> Image(
                    current.image.asImageBitmap(), "Страница ${index + 1}",
                    Modifier.fillMaxSize(), contentScale = ContentScale.Fit,
                )
                else -> key(index) {
                    Text(
                        current.text.orEmpty(), fontSize = 18.sp, lineHeight = 28.sp,
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                    )
                }
            }
        }
        page?.let {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Button({ index-- }, enabled = index > 0) { Text("‹") }
                Text("${index + 1} / ${it.total}")
                Button({ index++ }, enabled = index < it.total - 1) { Text("›") }
            }
        }
    }
}
