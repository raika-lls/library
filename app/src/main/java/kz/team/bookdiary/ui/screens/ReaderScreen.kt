package kz.team.bookdiary.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.zIndex
import kotlinx.coroutines.launch
import kz.team.bookdiary.ui.theme.Cream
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
import kz.team.bookdiary.ui.AppViewModel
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
        return texts.ifEmpty { listOf("EPUB файлынан көрсететін бет табылмады.") }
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
            require(file.length() < 5_000_000) { "Файл тым үлкен" }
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
fun ReaderScreen(vm: AppViewModel, bookId: String) {
    val context = LocalContext.current
    val path = vm.book(bookId)?.filePath
    var fontSize by rememberSaveable { mutableIntStateOf(18) }
    var content by remember { mutableStateOf<Content?>(null) }
    var failed by remember { mutableStateOf(false) }

    // Книга читается один раз, дальше страницы листаются мгновенно
    LaunchedEffect(bookId, path) {
        withContext(Dispatchers.IO) { runCatching { load(context, bookId, path) } }
            .onSuccess { content = it; failed = false }
            .onFailure { failed = true }
    }
    val c = content
    val total = when (c) {
        is Content.Pages -> c.pages.size
        is Content.Pdf -> c.total
        null -> 0
    }
    if (failed || (c != null && total == 0)) {
        Box(Modifier.fillMaxSize(), Alignment.Center) { Text("Кітап ашылмады") }
        return
    }
    if (c == null) {
        Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
        return
    }

    val start = remember { ((vm.data.value.pagesRead[bookId] ?: 1) - 1).coerceIn(0, total - 1) }
    val pager = rememberPagerState(start) { total }
    val scope = rememberCoroutineScope()
    val index = pager.currentPage
    fun turn(page: Int) = scope.launch { pager.animateScrollToPage(page.coerceIn(0, total - 1), animationSpec = tween(650)) }
    LaunchedEffect(pager.settledPage) { vm.savePosition(bookId, pager.settledPage + 1, total) }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth()) { page ->
            BookPage(pager, page) {
                when (c) {
                    is Content.Pages -> Text(
                        c.pages[page], fontSize = fontSize.sp, lineHeight = (fontSize * 1.55).sp,
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp),
                    )
                    is Content.Pdf -> {
                        val image by produceState<Bitmap?>(null, c.path, page) {
                            value = withContext(Dispatchers.IO) { runCatching { renderPage(c.path, page) }.getOrNull() }
                        }
                        image?.let {
                            Image(it.asImageBitmap(), "${page + 1}-бет", Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                        } ?: Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
                    }
                }
            }
        }
        if (total > 1) {
            Slider(index.toFloat(), { scope.launch { pager.scrollToPage(it.toInt()) } }, valueRange = 0f..(total - 1).toFloat())
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (c is Content.Pages) TextButton({ fontSize -= 2 }, enabled = fontSize > 14) { Text("A−") }
            Button({ turn(pager.targetPage - 1) }, enabled = index > 0) { Text("‹") }
            Text("${index + 1} / $total")
            Button({ turn(pager.targetPage + 1) }, enabled = index < total - 1) { Text("›") }
            if (c is Content.Pages) TextButton({ fontSize += 2 }, enabled = fontSize < 28) { Text("A+") }
        }
    }
}

/** Страница переворачивается вокруг левого края, как в бумажной книге; следующая лежит под ней. */
@Composable
private fun BookPage(pager: PagerState, page: Int, content: @Composable () -> Unit) {
    val offset = { (pager.currentPage - page) + pager.currentPageOffsetFraction }
    Box(
        Modifier.zIndex(-page.toFloat()).fillMaxSize().graphicsLayer {
            val turned = offset()
            // Обе страницы остаются на месте, а не уезжают в сторону
            if (turned > -1f && turned < 1f) translationX = turned * size.width
            transformOrigin = TransformOrigin(0f, 0.5f)
            rotationY = -90f * turned.coerceIn(0f, 1f)
            cameraDistance = 18f * density
            alpha = if (turned >= 1f) 0f else 1f
        }.background(Cream),
    ) {
        content()
        // Тень на переворачиваемой странице
        Box(Modifier.matchParentSize().drawBehind { drawRect(Color.Black, alpha = 0.22f * offset().coerceIn(0f, 1f)) })
    }
}
