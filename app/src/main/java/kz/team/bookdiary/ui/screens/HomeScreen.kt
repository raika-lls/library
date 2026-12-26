package kz.team.bookdiary.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import kz.team.bookdiary.model.Book
import kz.team.bookdiary.ui.CoinBadge
import kz.team.bookdiary.ui.theme.*

private val shelfPalettes = listOf(
    Color(0xFF8B5E4B), Color(0xFFB77D86), Color(0xFFC6A16B),
    Color(0xFF8A9A86), Color(0xFF9A8BB5), Color(0xFF6E8795),
)

@Composable
fun HomeScreen(vm: AppViewModel, onShop: () -> Unit, onAddBook: () -> Unit, onOpen: (String) -> Unit) {
    val data by vm.data.collectAsStateWithLifecycle()
    val placed = Rules.decorations.filter { it.id in data.placed }
    val books = vm.booksOn(data, Shelf.READING) + vm.booksOn(data, Shelf.DONE)
    val rows = (books + null).chunked(5).let { it + List(maxOf(0, 3 - it.size)) { emptyList() } }
    val shelfWood = shelfPalettes[(data.shelfColor ?: 0).coerceIn(0, shelfPalettes.lastIndex)]
    val isKazakh = data.language == "kk"
    var showColors by remember { mutableStateOf(false) }
    val stickerPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) vm.addSticker(uri)
    }

    Column(
        Modifier.fillMaxSize().background(Beige).verticalScroll(rememberScrollState()).padding(16.dp),
    ) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Column {
                Text(if (isKazakh) "Менің жайлы бұрышым ♡" else "Мой уютный уголок ♡", style = MaterialTheme.typography.headlineSmall, color = Brown)
                Text(if (isKazakh) "Кітаптарың мен әдемі естеліктерің" else "Твои книги и красивые мелочи", color = Wood, style = MaterialTheme.typography.bodySmall)
            }
            CoinBadge(data.coins)
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({ vm.setLanguage(if (isKazakh) "ru" else "kk") }, Modifier.weight(1f)) {
                Text(if (isKazakh) "Қазақша · RU" else "Русский · ҚАЗ")
            }
            OutlinedButton({ showColors = true }, Modifier.weight(1f)) {
                Text(if (isKazakh) "Сөре түсі" else "Цвет полок")
            }
            FilledTonalIconButton(onShop, Modifier.size(48.dp)) { Text("🛍️", fontSize = 22.sp) }
        }
        if (showColors) {
            AlertDialog(
                onDismissRequest = { showColors = false },
                title = { Text(if (isKazakh) "Сөре түсін таңда" else "Выбери цвет полок") },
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
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(if (isKazakh) "Стикерлер мен естеліктер" else "Стикеры и воспоминания", style = MaterialTheme.typography.titleMedium, color = Brown)
            TextButton({ stickerPicker.launch("image/*") }) { Text("＋") }
        }
        Text(if (isKazakh) "Галереядан сурет қос немесе стикерлерді таңда" else "Добавь картинки из галереи и украшай полки", color = Wood, style = MaterialTheme.typography.bodySmall)
        Row(
            Modifier.fillMaxWidth().heightIn(min = 76.dp).padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            data.stickerPaths.orEmpty().forEach { path ->
                Box {
                    AsyncImage(
                        model = File(path),
                        contentDescription = "Стикер",
                        modifier = Modifier.size(62.dp).clip(RoundedCornerShape(14.dp)).clickable { vm.removeSticker(path) },
                        contentScale = ContentScale.Crop,
                    )
                    Text("×", Modifier.align(Alignment.TopEnd).background(Cream, RoundedCornerShape(50)).clickable { vm.removeSticker(path) }.padding(horizontal = 5.dp), color = Brown)
                }
            }
            if (data.stickerPaths.orEmpty().isEmpty()) {
                Text("♡  🌷  ✨  🧸", color = Rose, fontSize = 26.sp)
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(
            Modifier.fillMaxWidth().height(110.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.Bottom,
        ) {
            placed.take(6).forEach { Text(it.emoji, fontSize = 40.sp) }
        }
        data.stickerPaths.orEmpty().take(6).forEach { path ->
            AsyncImage(File(path), "Стикер на полке", Modifier.size(58.dp).padding(3.dp), contentScale = ContentScale.Fit)
        }
        Plank(shelfWood)
        rows.forEach { row ->
            Row(
                Modifier.fillMaxWidth().height(140.dp).padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                row.forEach { book ->
                    if (book == null) AddBookTile(onAddBook)
                    else BookSpine(book, shelfWood) { onOpen(book.id) }
                }
            }
            Plank(shelfWood)
        }
    }
}

@Composable
private fun Plank(color: Color) {
    Box(Modifier.fillMaxWidth().height(16.dp).background(color, RoundedCornerShape(4.dp)))
}

@Composable
private fun AddBookTile(onClick: () -> Unit) {
    Box(
        Modifier.size(64.dp).clip(RoundedCornerShape(12.dp)).background(Cream)
            .border(2.dp, Brick, RoundedCornerShape(12.dp))
            .clickable(onClickLabel = "Добавить книгу", onClick = onClick)
            .semantics { contentDescription = "Добавить книгу" },
        contentAlignment = Alignment.Center,
    ) { Text("+", fontSize = 40.sp, color = Brick) }
}

@Composable
private fun BookSpine(book: Book, shelfColor: Color, onClick: () -> Unit) {
    val colors = listOf(Brick, Brown, Terracotta, Color(0xFF7A5230), Color(0xFF9C6B3C))
    val seed = Math.floorMod(book.id.hashCode(), 100)
    Box(
        Modifier.size(width = (36 + seed % 3 * 5).dp, height = (112 + seed % 4 * 7).dp)
            .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
            .background(colors[seed % colors.size])
            .clickable(onClickLabel = book.title, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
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
