package kz.team.bookdiary.ui.screens

import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kz.team.bookdiary.model.Rules
import kz.team.bookdiary.ui.AppViewModel
import kz.team.bookdiary.ui.CoinBadge

@Composable
fun ShopScreen(vm: AppViewModel, onBack: () -> Unit) {
    val data by vm.data.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TextButton(onBack) { Text("← Назад") }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text("Украшения", style = MaterialTheme.typography.headlineSmall)
            CoinBadge(data.coins)
        }
        Text("📗 = ${Rules.COINS_PER_BOOK} 🪙")
        LazyVerticalGrid(
            GridCells.Adaptive(140.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(Rules.decorations.sortedBy { it.price }, key = { it.id }) { item ->
                Card {
                    Column(Modifier.fillMaxWidth().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(item.emoji, fontSize = 40.sp)
                        Text(item.name)
                        if (item.id in data.owned) {
                            OutlinedButton({ vm.togglePlaced(item.id) }) {
                                Text(if (item.id in data.placed) "Убрать" else "Поставить")
                            }
                        } else {
                            Button({ vm.buy(item) }, enabled = data.coins >= item.price) {
                                Text("🪙 ${item.price}")
                            }
                        }
                    }
                }
            }
        }
    }
}
