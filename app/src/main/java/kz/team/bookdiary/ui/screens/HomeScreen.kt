package kz.team.bookdiary.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import kz.team.bookdiary.R
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import java.io.File
import kz.team.bookdiary.model.Rules
import kz.team.bookdiary.model.Shelf
import kz.team.bookdiary.model.booksOn
import kz.team.bookdiary.model.Catalog
import kz.team.bookdiary.ui.LibraryViewModel
import kz.team.bookdiary.model.Book
import kz.team.bookdiary.ui.CoinBadge
import kz.team.bookdiary.ui.theme.*

private val shelfPalettes = listOf(
    Color(0xFF8B5E4B), Color(0xFFB77D86), Color(0xFFC6A16B),
    Color(0xFF8A9A86), Color(0xFF9A8BB5), Color(0xFF6E8795),
)

@Composable
fun CornerContent(vm: LibraryViewModel, onShop: () -> Unit, onAddBook: () -> Unit, onOpen: (String) -> Unit) {
    val data by vm.data.collectAsStateWithLifecycle()
    val placed = Rules.decorations.filter { it.id in data.placed }
    val books = data.booksOn(Shelf.READING) + data.booksOn(Shelf.DONE)
    // Четыре полки на обоях по 5 книг; всё, что не поместилось, листается на нижней
    val items: List<Book?> = books + null
    val rows = List(4) { i -> if (i < 3) items.drop(i * 5).take(5) else items.drop(15) }
    val shelfWood = shelfPalettes[(data.shelfColor ?: 0).coerceIn(0, shelfPalettes.lastIndex)]
    val isKazakh = data.language == "kk"
    var showColors by remember { mutableStateOf(false) }
    val stickerPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) vm.addSticker(uri)
    }

    Column(
        Modifier.fillMaxWidth().background(Beige).padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton({ vm.setLanguage(if (isKazakh) "ru" else "kk") }, contentPadding = PaddingValues(horizontal = 14.dp)) {
                Text(if (isKazakh) "RU" else "ҚАЗ")
            }
            OutlinedButton({ showColors = true }, Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 4.dp)) {
                Text(if (isKazakh) "Реңк" else "Оттенок", maxLines = 1, softWrap = false)
            }
            val dark = data.darkTheme ?: isSystemInDarkTheme()
            FilledTonalIconButton(
                { vm.setDarkTheme(!dark) },
                Modifier.size(48.dp).semantics { contentDescription = if (dark) "Светлая тема" else "Тёмная тема" },
            ) { Text(if (dark) "☀️" else "🌙") }
            CoinBadge(data.coins)
            FilledTonalIconButton(onShop, Modifier.size(48.dp).semantics { contentDescription = "Украсить уголок" }) {
                Text("🛍️", fontSize = 22.sp)
            }
        }
        if (showColors) {
            AlertDialog(
                onDismissRequest = { showColors = false },
                title = { Text(if (isKazakh) "Реңкін таңда (бірінші — түпнұсқа)" else "Оттенок обоев (первый — без оттенка)") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        shelfPalettes.chunked(3).forEach { line ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                line.forEachIndexed { _, color ->
                                    Box(
                                        Modifier.size(48.dp).clip(RoundedCornerShape(14.dp))
                                            .background(color).clickable {
                                                vm.setShelfColor(shelfPalettes.indexOf(color))
                                                showColors = false
                                            }.border(2.dp, if (color == shelfWood) Brown else Color.Transparent, RoundedCornerShape(14.dp))
                                    )
                                }
                            }
                        }
                    }
                },
                confirmButton = { TextButton({ showColors = false }) { Text(if (isKazakh) "Дайын" else "Готово") } },
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start, verticalAlignment = Alignment.CenterVertically) {
            TextButton({ stickerPicker.launch("image/*") }) { Text(if (isKazakh) "＋ Стикер қосу" else "＋ Стикер из галереи") }
        }
        // Обои 9:16; позиции полок заданы долями высоты картинки
        BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(9f / 16f).clip(RoundedCornerShape(18.dp))) {
            val width = maxWidth
            val height = maxHeight
            Image(painterResource(R.drawable.corner_wallpaper), null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
            if ((data.shelfColor ?: 0) != 0) Box(Modifier.fillMaxSize().background(shelfWood.copy(alpha = 0.28f)))

            // Верхняя полка: украшения из магазина и стикеры
            ShelfRow(height * 0.237f, height * 0.135f, width * 0.2f, width * 0.17f) {
                placed.forEach { Text(it.emoji, fontSize = 34.sp) }
                data.stickerPaths.orEmpty().forEach { path ->
                    Box(Modifier.clickable(onClickLabel = "Убрать стикер") { vm.removeSticker(path) }) {
                        AsyncImage(File(path), "Стикер", Modifier.size(56.dp), contentScale = ContentScale.Fit)
                        Text("×", Modifier.align(Alignment.TopEnd).background(Cream, RoundedCornerShape(50)).padding(horizontal = 5.dp), color = Brown)
                    }
                }
                if (placed.isEmpty() && data.stickerPaths.orEmpty().isEmpty()) Text("♡ 🌷 ✨", fontSize = 26.sp, color = OnPhoto)
            }
            val bottoms = listOf(0.386f, 0.534f, 0.683f, 0.876f)
            val starts = listOf(0.09f, 0.23f, 0.23f, 0.09f)
            rows.forEachIndexed { i, row ->
                ShelfRow(height * bottoms[i], height * 0.125f, width * starts[i], width * 0.09f) {
                    row.forEach { book ->
                        if (book == null) AddBookTile(onAddBook)
                        else BookSpine(book, height * 0.11f) { onOpen(book.id) }
                    }
                }
            }
        }
    }
}

/** Ряд предметов, стоящих на полке: bottom — высота, на которой лежит доска. */
@Composable
private fun ShelfRow(bottom: Dp, rowHeight: Dp, start: Dp, end: Dp, content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth().offset(y = bottom - rowHeight).height(rowHeight).padding(start = start, end = end)
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.Bottom,
        content = content,
    )
}

@Composable
private fun AddBookTile(onClick: () -> Unit) {
    Box(
        Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)).background(Cream)
            .border(2.dp, Brick, RoundedCornerShape(12.dp))
            .clickable(onClickLabel = "Добавить книгу", onClick = onClick)
            .semantics { contentDescription = "Добавить книгу" },
        contentAlignment = Alignment.Center,
    ) { Text("+", fontSize = 40.sp, color = Brick) }
}

@Composable
private fun BookSpine(book: Book, maxHeight: Dp, onClick: () -> Unit) {
    val seed = Math.floorMod(book.id.hashCode(), 100)
    val spine = Catalog.localSpine(book.id)
    if (spine != null) {
        AsyncImage(
            spine, book.title,
            Modifier.size(width = maxHeight * 0.25f, height = maxHeight * 1.12f)
                .clickable(onClickLabel = book.title, onClick = onClick),
            contentScale = ContentScale.FillBounds,
        )
        return
    }
    Box(
        Modifier.size(width = (34 + seed % 3 * 5).dp, height = maxHeight * (0.82f + seed % 4 * 0.06f))
            .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
            .background(Spines[seed % Spines.size])
            .clickable(onClickLabel = book.title, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        // Корешок: кусочек обложки, поверх него полоска с названием
        val cover = Catalog.localCover(book.id) ?: book.coverUrl
        if (cover != null) {
            AsyncImage(cover, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
        Box(Modifier.fillMaxHeight().width(18.dp).background(Color(0x99000000)))
        Text(book.title, color = OnPhoto, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.vertical().rotate(-90f).padding(horizontal = 6.dp))
    }
}

private fun Modifier.vertical() = layout { measurable, constraints ->
    val placeable = measurable.measure(Constraints(maxWidth = constraints.maxHeight))
    layout(placeable.height, placeable.width) {
        placeable.place(x = -(placeable.width - placeable.height) / 2, y = -(placeable.height - placeable.width) / 2)
    }
}
