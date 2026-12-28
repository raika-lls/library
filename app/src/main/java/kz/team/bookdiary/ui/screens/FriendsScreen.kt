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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import kz.team.bookdiary.model.Person
import kz.team.bookdiary.model.Relation
import kz.team.bookdiary.model.Shelf
import kz.team.bookdiary.ui.AppViewModel
import kz.team.bookdiary.ui.theme.*

@Composable
fun FriendsScreen(vm: AppViewModel, onOpen: (String) -> Unit) {
    val relations by vm.relations.collectAsStateWithLifecycle()
    val foundPeople by vm.foundPeople.collectAsStateWithLifecycle()
    val error by vm.friendsError.collectAsStateWithLifecycle()
    val owner = LocalLifecycleOwner.current
    var query by rememberSaveable { mutableStateOf("") }
    val profiles by vm.profiles.collectAsStateWithLifecycle()
    val people = remember(profiles) { profiles.map { (id, profile) -> Person(id, profile) } }
    fun with(relation: Relation) = people.filter { relations[it.id] == relation }
    val shown = when {
        query.isBlank() -> with(Relation.FRIEND)
        vm.sharedFriends -> foundPeople.orEmpty()
        else -> people.filter { it.matches(query) }
    }

    if (vm.sharedFriends) {
        // Экран ашық тұрғанда жаңа заявкалар әр 15 секунд сайын тексеріледі
        LaunchedEffect(owner) {
            owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    vm.refreshFriends()
                    delay(15_000)
                }
            }
        }
        // Жазу тоқтағаннан кейін 700 мс күтеді; жаңа әріп жазылса, ескі сұраныс тоқтайды
        LaunchedEffect(query) {
            delay(700)
            vm.searchPeople(query)
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Достар", style = MaterialTheme.typography.headlineSmall, color = Brown)
        OutlinedTextField(
            query, { query = it }, Modifier.fillMaxWidth(), singleLine = true,
            label = { Text("Досты іздеу: никнейм немесе нөмір") },
        )
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (query.isBlank()) {
            People("Келген заявкалар", with(Relation.RECEIVED), relations, vm, onOpen)
            People("Жіберілген заявкалар", with(Relation.SENT), relations, vm, onOpen)
        }
        Text(if (query.isBlank()) "Менің достарым" else "Табылғандар", style = MaterialTheme.typography.titleMedium, color = Brown)
        if (shown.isEmpty() && (query.isBlank() || !vm.sharedFriends || foundPeople != null)) {
            Text(
                if (query.isBlank()) "Әзірге дос жоқ. Никнеймін жазып іздеңіз." else "Ешкім табылмады.",
                color = Wood,
            )
        }
        shown.forEach { person ->
            PersonRow(person, relations[person.id] ?: Relation.NONE, vm) { onOpen(person.id) }
        }
        if (!vm.sharedFriends) Text("Іздеу осы телефонда сақталған профильдер арасында жүреді.", style = MaterialTheme.typography.bodySmall, color = Wood)
    }
}

@Composable
private fun People(title: String, people: List<Person>, relations: Map<String, Relation>, vm: AppViewModel, onOpen: (String) -> Unit) {
    if (people.isEmpty()) return
    Text(title, style = MaterialTheme.typography.titleMedium, color = Brown)
    people.forEach { person ->
        PersonRow(person, relations[person.id] ?: Relation.NONE, vm) { onOpen(person.id) }
    }
}

@Composable
private fun PersonRow(person: Person, relation: Relation, vm: AppViewModel, onOpen: () -> Unit) {
    val onToggle = { vm.toggleFriend(person.id) }
    Card(Modifier.fillMaxWidth().clickable(onClick = onOpen)) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            PersonAvatar(person, 48)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(person.name, style = MaterialTheme.typography.titleMedium, color = Brown)
                val done = person.data.shelves.values.count { it == Shelf.DONE }
                Text("Оқылған кітап: $done", style = MaterialTheme.typography.bodySmall, color = Wood)
            }
            when (relation) {
                Relation.NONE -> Button(onToggle) { Text("Қосу") }
                Relation.SENT -> OutlinedButton(onToggle) { Text("Қайтару") }
                Relation.RECEIVED -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Button(onToggle) { Text("Қабылдау") }
                    TextButton({ vm.removeFriend(person.id) }) { Text("Қабылдамау") }
                }
                Relation.FRIEND -> OutlinedButton(onToggle) { Text("Досым ✓") }
            }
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
