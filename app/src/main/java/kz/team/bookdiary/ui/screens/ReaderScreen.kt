package kz.team.bookdiary.ui.screens

import android.content.Context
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kz.team.bookdiary.model.Catalog
import kz.team.bookdiary.model.bookPages
import kz.team.bookdiary.model.splitPages
import kz.team.bookdiary.model.decodeText
import kz.team.bookdiary.ui.LibraryViewModel
import java.io.File
import java.util.zip.ZipFile

private sealed interface Content {
    data class Pages(val pages: List<String>) : Content
    data class Pdf(val path: String, val total: Int) : Content
}

private fun epubPages(file: File): List<String> {
    ZipFile(file).use { zip ->
        val entries = zip.entries().asSequence()
            .filter { !it.isDirectory && (it.name.endsWith(".xhtml", true) || it.name.endsWith(".html", true) || it.name.endsWith(".htm", true)) }
            .toList()
        val texts = entries.mapNotNull { entry ->
            val html = zip.getInputStream(entry).bufferedReader(Charsets.UTF_8).use { it.readText() }
            val cleaned = html.replace(Regex("(?is)<(script|style)[^>]*>.*?</\\1>"), " ")
                .replace(Regex("(?i)<br\\s*/?>|</p>|</div>|</h[1-6]>"), "\n")
                .replace(Regex("<[^>]+>"), " ")
                .replace("&nbsp;", " ").replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
                .replace(Regex("[ \\t]+"), " ").trim()
            cleaned.takeIf { it.isNotBlank() }
        }
        return texts.ifEmpty { listOf("В EPUB-файле не найдены страницы для отображения.") }
    }
}

private fun load(context: Context, bookId: String, path: String?): Content {
    if (Catalog.hasText(bookId)) {
        val text = context.assets.open(Catalog.textAsset(bookId)).bufferedReader().use { it.readText() }
        return Content.Pages(bookPages(text))
    }
    val file = File(requireNotNull(path))
    return when {
        path.endsWith(".txt") -> {
            require(file.length() < 5_000_000) { "Слишком большой файл" }
            Content.Pages(bookPages(decodeText(file.readBytes())))
        }
        path.endsWith(".epub") -> Content.Pages(epubPages(file).flatMap { splitPages(it) })
        else -> Content.Pdf(path, pdf(path) { it.pageCount })
    }
}

private fun <T> pdf(path: String, block: (PdfRenderer) -> T): T =
    ParcelFileDescriptor.open(File(path), ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
        PdfRenderer(descriptor).use(block)
    }

private fun renderPage(path: String, index: Int): Bitmap = pdf(path) { renderer ->
    renderer.openPage(index).use { page ->
        val width = 1080
        val height = (width.toLong() * page.height / page.width).toInt().coerceIn(1, 4000)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(android.graphics.Color.WHITE)
        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
        bitmap
    }
}

@Composable
fun ReaderScreen(vm: LibraryViewModel, bookId: String) {
    val context = LocalContext.current
    val path = vm.book(bookId)?.filePath
    var index by rememberSaveable { mutableIntStateOf(((vm.data.value.pagesRead[bookId] ?: 1) - 1).coerceAtLeast(0)) }
    var fontSize by rememberSaveable { mutableIntStateOf(18) }
    var content by remember { mutableStateOf<Content?>(null) }
    var image by remember { mutableStateOf<Bitmap?>(null) }
    var failed by remember { mutableStateOf(false) }

    // Книга читается один раз, дальше страницы листаются мгновенно
    LaunchedEffect(bookId, path) {
        withContext(Dispatchers.IO) { runCatching { load(context, bookId, path) } }
            .onSuccess { content = it; failed = false }
            .onFailure { failed = true }
    }
    val total = when (val c = content) {
        is Content.Pages -> c.pages.size
        is Content.Pdf -> c.total
        null -> 0
    }
    LaunchedEffect(content, index) {
        val c = content ?: return@LaunchedEffect
        if (total == 0) { failed = true; return@LaunchedEffect }
        if (index > total - 1) { index = total - 1; return@LaunchedEffect }
        if (c is Content.Pdf) {
            withContext(Dispatchers.IO) { runCatching { renderPage(c.path, index) } }
                .onSuccess { image = it }
                .onFailure { failed = true }
        }
        vm.savePosition(bookId, index + 1, total)
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            val c = content
            when {
                failed -> Text("Не удалось открыть книгу")
                c is Content.Pages -> key(index) {
                    Text(
                        c.pages[index.coerceIn(0, c.pages.lastIndex)], fontSize = fontSize.sp, lineHeight = (fontSize * 1.55).sp,
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                    )
                }
                else -> image?.let {
                    Image(it.asImageBitmap(), "Страница ${index + 1}", Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                } ?: CircularProgressIndicator()
            }
        }
        if (total > 1) {
            Slider(index.toFloat(), { index = it.toInt() }, valueRange = 0f..(total - 1).toFloat())
        }
        if (total > 0) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (content is Content.Pages) TextButton({ fontSize -= 2 }, enabled = fontSize > 14) { Text("A−") }
                Button({ index-- }, enabled = index > 0) { Text("‹") }
                Text("${index + 1} / $total")
                Button({ index++ }, enabled = index < total - 1) { Text("›") }
                if (content is Content.Pages) TextButton({ fontSize += 2 }, enabled = fontSize < 28) { Text("A+") }
            }
        }
    }
}
