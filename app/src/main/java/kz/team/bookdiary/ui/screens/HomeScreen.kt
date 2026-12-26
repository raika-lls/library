package kz.team.bookdiary.ui.screens

import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kz.team.bookdiary.model.Rules
import kz.team.bookdiary.model.Shelf
import kz.team.bookdiary.ui.AppViewModel
import kz.team.bookdiary.ui.CoinBadge
import kz.team.bookdiary.ui.theme.Beige
import kz.team.bookdiary.ui.theme.Wood

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(vm: AppViewModel, onShop: () -> Unit, onSearch: () -> Unit) {
    val data by vm.data.collectAsStateWithLifecycle()
    // Статистика через операции с коллекциями (лекция 4)
    val counts = data.shelves.values.groupingBy { it }.eachCount()
    val pagesDone = vm.booksOn(data, Shelf.DONE).sumOf { it.pages }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text("Мой уголок", style = MaterialTheme.typography.headlineMedium)
            CoinBadge(data.coins)
        }
        Column(Modifier.fillMaxWidth().background(Beige, RoundedCornerShape(20.dp)).padding(16.dp)) {
            val placed = Rules.decorations.filter { it.id in data.placed }
            FlowRow(
                Modifier.fillMaxWidth().heightIn(min = 140.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalArrangement = Arrangement.Bottom,
            ) {
                if (placed.isEmpty()) Text("Пока пусто. Прочитайте книгу и купите первое украшение.")
                else placed.forEach { Text(it.emoji, fontSize = 56.sp) }
            }
            Box(Modifier.fillMaxWidth().height(14.dp).background(Wood, RoundedCornerShape(4.dp)))
        }
        Button(onShop, Modifier.fillMaxWidth()) { Text("Украсить уголок") }
        Text("Читаю: ${counts[Shelf.READING] ?: 0}. Прочитано: ${counts[Shelf.DONE] ?: 0}")
        Text("Страниц в прочитанных книгах: $pagesDone")
        Text("Достижения", style = MaterialTheme.typography.titleLarge)
        Rules.achievements.forEach {
            val done = it.id in data.achievements
            Text("${if (done) "🏆" else "🔒"} ${it.title}: +${it.reward} коинов")
        }
        OutlinedButton(onSearch, Modifier.fillMaxWidth()) { Text("Найти книгу") }
    }
}
