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
import kz.team.bookdiary.ui.AppViewModel
import kz.team.bookdiary.model.Catalog
import kz.team.bookdiary.model.AppData
import kz.team.bookdiary.model.Book
import kz.team.bookdiary.ui.CoinBadge
import kz.team.bookdiary.ui.theme.*

private val shelfPalettes = listOf(
    Color(0xFF8B5E4B), Color(0xFFB77D86), Color(0xFFC6A16B),
    Color(0xFF8A9A86), Color(0xFF9A8BB5), Color(0xFF6E8795),
)

@Composable
fun CornerContent(vm: AppViewModel, onShop: () -> Unit, onAddBook: () -> Unit, onOpen: (String) -> Unit) {
    val data by vm.data.collectAsStateWithLifecycle()
    val books = vm.booksOn(data, Shelf.READING) + vm.booksOn(data, Shelf.DONE)
    val shelfWood = shelfPalettes[(data.shelfColor ?: 0).coerceIn(0, shelfPalettes.lastIndex)]
    var showColors by remember { mutableStateOf(false) }
    val stickerPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) vm.addSticker(uri)
    }

    Column(
        Modifier.fillMaxWidth().background(Beige).padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton({ showColors = true }, Modifier.weight(1f)) {
                Text("Реңк")
            }
            CoinBadge(data.coins)
            FilledTonalIconButton(onShop, Modifier.size(48.dp).semantics { contentDescription = "Бұрышты безендіру" }) {
                Text("🛍️", fontSize = 22.sp)
            }
        }
        if (showColors) {
            AlertDialog(
                onDismissRequest = { showColors = false },
                title = { Text("Реңкін таңда (бірінші — түпнұсқа)") },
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
                confirmButton = { TextButton({ showColors = false }) { Text("Дайын") } },
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start, verticalAlignment = Alignment.CenterVertically) {
            TextButton({ stickerPicker.launch("image/*") }) { Text("＋ Стикер қосу") }
        }
        CornerWall(data, books, onAddBook, onOpen) { vm.removeSticker(it) }
    }
}

/** Стена с полками. Без [onAddBook] и [onRemoveSticker] это чужой уголок: только смотреть. */
@Composable
fun CornerWall(
    data: AppData,
    books: List<Book>,
    onAddBook: (() -> Unit)?,
    onOpen: (String) -> Unit,
    onRemoveSticker: ((String) -> Unit)?,
) {
    val placed = Rules.decorations.filter { it.id in data.placed }
    // Четыре полки по 5 книг; всё, что не поместилось, листается на нижней
    val items: List<Book?> = if (onAddBook != null) books + null else books
    val rows = List(4) { i -> if (i < 3) items.drop(i * 5).take(5) else items.drop(15) }
    val shelfWood = shelfPalettes[(data.shelfColor ?: 0).coerceIn(0, shelfPalettes.lastIndex)]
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
                    Box(Modifier.clickable(enabled = onRemoveSticker != null, onClickLabel = "Стикерді алу") { onRemoveSticker?.invoke(path) }) {
                        AsyncImage(File(path), "Стикер", Modifier.size(56.dp), contentScale = ContentScale.Fit)
                        if (onRemoveSticker != null) Text("×", Modifier.align(Alignment.TopEnd).background(Cream, RoundedCornerShape(50)).padding(horizontal = 5.dp), color = Brown)
                    }
                }
                if (onAddBook != null && placed.isEmpty() && data.stickerPaths.orEmpty().isEmpty()) Text("♡ 🌷 ✨", fontSize = 26.sp, color = Cream)
            }
            val bottoms = listOf(0.386f, 0.534f, 0.683f, 0.876f)
            val starts = listOf(0.09f, 0.23f, 0.23f, 0.09f)
            rows.forEachIndexed { i, row ->
                ShelfRow(height * bottoms[i], height * 0.125f, width * starts[i], width * 0.09f) {
                    row.forEach { book ->
                        if (book == null) AddBookTile { onAddBook?.invoke() }
                        else BookSpine(book, height * 0.11f) { onOpen(book.id) }
                    }
                }
            }
        }
}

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
            .clickable(onClickLabel = "Кітап қосу", onClick = onClick)
            .semantics { contentDescription = "Кітап қосу" },
        contentAlignment = Alignment.Center,
    ) { Text("+", fontSize = 40.sp, color = Brick) }
}

@Composable
private fun BookSpine(book: Book, maxHeight: Dp, onClick: () -> Unit) {
    val colors = listOf(Brick, Brown, Terracotta, Color(0xFF7A5230), Color(0xFF9C6B3C))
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
            .background(colors[seed % colors.size])
            .clickable(onClickLabel = book.title, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        // Корешок: кусочек обложки, поверх него полоска с названием
        val cover = Catalog.localCover(book.id) ?: book.coverUrl
        if (cover != null) {
            AsyncImage(cover, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
        Box(Modifier.fillMaxHeight().width(18.dp).background(Color(0x99000000)))
        Text(book.title, color = Cream, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.vertical().rotate(-90f).padding(horizontal = 6.dp))
    }
}

private fun Modifier.vertical() = layout { measurable, constraints ->
    val placeable = measurable.measure(Constraints(maxWidth = constraints.maxHeight))
    layout(placeable.height, placeable.width) {
        placeable.place(x = -(placeable.width - placeable.height) / 2, y = -(placeable.height - placeable.width) / 2)
    }
}
