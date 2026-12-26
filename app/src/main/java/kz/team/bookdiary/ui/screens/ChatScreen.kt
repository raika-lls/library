package kz.team.bookdiary.ui.screens

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kz.team.bookdiary.ui.AppViewModel

@Composable
fun ChatScreen(vm: AppViewModel, bookId: String, onBack: () -> Unit) {
    val book = vm.book(bookId) ?: return
    val data by vm.data.collectAsStateWithLifecycle()
    val messages = data.chats[bookId].orEmpty()
    val listState = rememberLazyListState()
    var draft by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
    }

    Column(Modifier.fillMaxSize().padding(16.dp).imePadding(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton(onBack) { Text("← Назад") }
        Text("Чат: ${book.title}", style = MaterialTheme.typography.titleLarge)
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), listState, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(messages) { message ->
                Box(Modifier.fillMaxWidth(), if (message.mine) Alignment.CenterEnd else Alignment.CenterStart) {
                    Card(
                        Modifier.widthIn(max = 280.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (message.mine) MaterialTheme.colorScheme.secondaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant,
                        ),
                    ) {
                        Column(Modifier.padding(10.dp)) {
                            Text(message.author, style = MaterialTheme.typography.labelSmall)
                            Text(message.text)
                        }
                    }
                }
            }
        }
        if (bookId in data.joinedChats) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(draft, { draft = it }, Modifier.weight(1f), placeholder = { Text("Сообщение") })
                Button({ vm.send(bookId, draft); draft = "" }, enabled = draft.isNotBlank()) { Text("➤") }
            }
        } else {
            Button({ vm.join(bookId) }, Modifier.fillMaxWidth()) { Text("Присоединиться к обсуждению") }
        }
    }
}
