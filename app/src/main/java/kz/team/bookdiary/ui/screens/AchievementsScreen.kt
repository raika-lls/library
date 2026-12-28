package kz.team.bookdiary.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kz.team.bookdiary.model.Rules
import kz.team.bookdiary.model.Shelf
import kz.team.bookdiary.model.booksOn
import kz.team.bookdiary.ui.LibraryViewModel
import kz.team.bookdiary.ui.CoinText

@Composable
fun AchievementsScreen(vm: LibraryViewModel) {
    val data by vm.data.collectAsStateWithLifecycle()
    // Статистика через операции с коллекциями
    val counts = data.shelves.values.groupingBy { it }.eachCount()
    val pagesDone = data.booksOn(Shelf.DONE).sumOf { it.pages }
    val icons = mapOf("first_book" to "📗", "three_books" to "📚", "first_message" to "💬")

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly) {
            Stat("📖", counts[Shelf.READING] ?: 0)
            Stat("✅", counts[Shelf.DONE] ?: 0)
            Stat("📄", pagesDone)
        }
        LazyVerticalGrid(
            GridCells.Adaptive(140.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(Rules.achievements, key = { it.id }) { item ->
                val done = item.id in data.achievements
                Card(Modifier.alpha(if (done) 1f else 0.5f)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(if (done) icons[item.id] ?: "🏆" else "🔒", fontSize = 56.sp)
                        Text(item.title, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium)
                        CoinText("+${item.reward}")
                    }
                }
            }
        }
    }
}

@Composable
private fun Stat(icon: String, value: Int) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(icon, fontSize = 32.sp)
        Text(value.toString(), style = MaterialTheme.typography.titleLarge)
    }
}
