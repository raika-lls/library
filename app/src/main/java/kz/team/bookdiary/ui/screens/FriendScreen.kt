package kz.team.bookdiary.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kz.team.bookdiary.model.Person
import kz.team.bookdiary.model.Book
import kz.team.bookdiary.model.Relation
import kz.team.bookdiary.model.Shelf
import kz.team.bookdiary.ui.AppViewModel
import kz.team.bookdiary.ui.theme.*

/** Страница друга: его уголок, отзывы и советы. Только просмотр. */
@Composable
fun FriendScreen(vm: AppViewModel, id: String, onOpen: (String) -> Unit) {
    val profiles by vm.profiles.collectAsStateWithLifecycle()
    val theirs = profiles[id] ?: return
    val person = Person(id, theirs)
    val done = vm.booksOn(theirs, Shelf.DONE)
    val books = vm.booksOn(theirs, Shelf.READING) + done
    val reviews = theirs.reviews.orEmpty()
    val relations by vm.relations.collectAsStateWithLifecycle()
    val relation = relations[id] ?: Relation.NONE
    var tab by rememberSaveable { mutableIntStateOf(0) }
    fun show(book: Book) { vm.peek(book); onOpen(book.id) }

    Column(Modifier.fillMaxSize().background(Beige).verticalScroll(rememberScrollState())) {
        Column(Modifier.fillMaxWidth().background(Cream).padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PersonAvatar(person, 72)
                Row(Modifier.weight(1f), Arrangement.SpaceEvenly) {
                    Number(done.size, "Оқылды")
                    Number(reviews.size, "Пікірлер")
                    Number(reviews.values.count { it.recommend }, "Ұсынады")
                }
            }
            Text(person.name, style = MaterialTheme.typography.titleMedium, color = Brown)
            person.nick?.let { Text("@$it", color = Wood, style = MaterialTheme.typography.bodySmall) }
            theirs.bio?.let { Text(it) }
            when (relation) {
                Relation.NONE -> Button({ vm.toggleFriend(id) }, Modifier.fillMaxWidth()) { Text("Досқа қосу") }
                Relation.SENT -> OutlinedButton({ vm.toggleFriend(id) }, Modifier.fillMaxWidth()) { Text("Заявка жіберілді") }
                Relation.RECEIVED -> Button({ vm.toggleFriend(id) }, Modifier.fillMaxWidth()) { Text("Заявканы қабылдау") }
                Relation.FRIEND -> OutlinedButton({ vm.toggleFriend(id) }, Modifier.fillMaxWidth()) { Text("Досым ✓") }
            }
        }
        TabRow(tab) {
            listOf("Бұрышы", "Пікірлері", "Ұсынады").forEachIndexed { i, title ->
                Tab(tab == i, { tab = i }, text = { Text(title) })
            }
        }
        if (tab == 0) {
            Box(Modifier.padding(16.dp)) {
                CornerWall(theirs, books, null, { bookId -> theirs.books[bookId]?.let(::show) }, null)
            }
        } else {
            val list = reviews.entries.filter { tab == 1 || it.value.recommend }
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (list.isEmpty()) Text("Әзірге ештеңе жоқ.", color = Wood)
                list.forEach { (bookId, review) ->
                    val book = theirs.books[bookId] ?: vm.book(bookId) ?: return@forEach
                    Card(Modifier.fillMaxWidth().clickable { show(book) }) {
                        Column(Modifier.padding(14.dp)) {
                            Text(book.title, style = MaterialTheme.typography.titleMedium, color = Brown)
                            Text("♥".repeat(review.rating) + "♡".repeat(5 - review.rating), color = Brick)
                            if (review.text.isNotEmpty()) Text(review.text)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Number(value: Int, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value.toString(), style = MaterialTheme.typography.titleLarge, color = Brown)
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}
