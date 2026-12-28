package kz.team.bookdiary.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import kz.team.bookdiary.model.Person
import kz.team.bookdiary.model.Shelf
import kz.team.bookdiary.ui.AppViewModel
import kz.team.bookdiary.ui.theme.*

@Composable
fun FriendsScreen(vm: AppViewModel, onOpen: (String) -> Unit) {
    val data by vm.data.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    val profiles by vm.profiles.collectAsStateWithLifecycle()
    val people = remember(profiles) { profiles.map { (id, profile) -> Person(id, profile) } }
    val friends = data.friends.orEmpty()
    val shown = if (query.isBlank()) people.filter { it.id in friends } else people.filter { it.matches(query) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Достар", style = MaterialTheme.typography.headlineSmall, color = Brown)
        OutlinedTextField(
            query, { query = it }, Modifier.fillMaxWidth(), singleLine = true,
            label = { Text("Досты іздеу: никнейм немесе нөмір") },
        )
        Text(if (query.isBlank()) "Менің достарым" else "Табылғандар", style = MaterialTheme.typography.titleMedium, color = Brown)
        if (shown.isEmpty()) {
            Text(
                if (query.isBlank()) "Әзірге дос жоқ. Никнеймін жазып іздеңіз." else "Ешкім табылмады.",
                color = Wood,
            )
        }
        shown.forEach { person ->
            PersonRow(person, person.id in friends, { vm.toggleFriend(person.id) }) { onOpen(person.id) }
        }
        Text("Іздеу осы телефонда сақталған профильдер арасында жүреді.", style = MaterialTheme.typography.bodySmall, color = Wood)
    }
}

@Composable
private fun PersonRow(person: Person, friend: Boolean, onToggle: () -> Unit, onOpen: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onOpen)) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            PersonAvatar(person, 48)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(person.name, style = MaterialTheme.typography.titleMedium, color = Brown)
                val done = person.data.shelves.values.count { it == Shelf.DONE }
                Text("Оқылған кітап: $done", style = MaterialTheme.typography.bodySmall, color = Wood)
            }
            if (friend) OutlinedButton(onToggle) { Text("Досым ✓") } else Button(onToggle) { Text("Қосу") }
        }
    }
}

@Composable
fun PersonAvatar(person: Person, size: Int) {
    Box(Modifier.size(size.dp).clip(CircleShape).background(Rose), Alignment.Center) {
        Text(person.name.take(1).uppercase(), fontSize = (size * 0.42f).sp, color = Brown)
        person.data.avatarPath?.let { AsyncImage(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
    }
}
