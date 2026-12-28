package kz.team.bookdiary.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import kz.team.bookdiary.model.AppData
import kz.team.bookdiary.model.Auth
import kz.team.bookdiary.model.Shelf
import kz.team.bookdiary.ui.LibraryViewModel
import kz.team.bookdiary.model.book
import kz.team.bookdiary.model.booksOn
import kz.team.bookdiary.ui.theme.*

/** Профиль: шапка с аватаркой и числами, ниже уголок, отзывы и прочитанное. */
@Composable
fun ProfileScreen(vm: LibraryViewModel, user: String?, onLogout: () -> Unit, onShop: () -> Unit, onAddBook: () -> Unit, onOpen: (String) -> Unit) {
    val data by vm.data.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var editing by rememberSaveable { mutableStateOf(false) }
    // Номер телефона в профиле не показывается
    val nick = user?.takeUnless { Auth.isPhone(it) }
    val name = data.displayName ?: nick ?: "Читатель"
    val done = data.booksOn(Shelf.DONE)
    val reviews = data.reviews.orEmpty()

    Column(Modifier.fillMaxSize().background(Beige).verticalScroll(rememberScrollState())) {
        // Шапка как в соцсетях: аватарка слева, числа справа, уголок сразу ниже
        Column(
            Modifier.fillMaxWidth().background(Cream).padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(data, name)
                Row(Modifier.weight(1f), Arrangement.SpaceEvenly) {
                    Count(done.size, "Прочитано")
                    Count(data.shelves.size, "На полках")
                    Count(reviews.size, "Отзывы")
                    Count(reviews.values.count { it.recommend }, "Советую")
                }
            }
            Text(name, style = MaterialTheme.typography.titleMedium, color = Brown)
            nick?.let { Text("@$it", color = Wood, style = MaterialTheme.typography.bodySmall) }
            data.bio?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button({ editing = true }, Modifier.weight(1f)) { Text("Изменить профиль") }
                OutlinedButton(onLogout) { Text("Выйти") }
            }
        }
        TabRow(tab) {
            listOf("Уголок", "Отзывы", "Прочитано").forEachIndexed { i, title ->
                Tab(tab == i, { tab = i }, text = { Text(title) })
            }
        }
        when (tab) {
            0 -> CornerContent(vm, onShop, onAddBook, onOpen)
            1 -> Section(reviews.isEmpty(), "Отзывов пока нет. Откройте книгу и оставьте первый.") {
                reviews.forEach { (id, review) ->
                    val book = vm.book(id) ?: return@forEach
                    Card(Modifier.fillMaxWidth().clickable { onOpen(id) }) {
                        Column(Modifier.padding(14.dp)) {
                            Text(book.title, style = MaterialTheme.typography.titleMedium, color = Brown)
                            Text("♥".repeat(review.rating) + "♡".repeat(5 - review.rating), color = Brick)
                            if (review.recommend) Text("Рекомендую", color = Wheat)
                            if (review.text.isNotEmpty()) Text(review.text)
                        }
                    }
                }
            }
            else -> Section(done.isEmpty(), "Прочитанных книг пока нет.") {
                done.forEach { book ->
                    Card(Modifier.fillMaxWidth().clickable { onOpen(book.id) }) {
                        Column(Modifier.padding(14.dp)) {
                            Text(book.title, style = MaterialTheme.typography.titleMedium, color = Brown)
                            Text(book.author, color = Wood)
                        }
                    }
                }
            }
        }
    }
    if (editing) EditProfile(vm, data, name) { editing = false }
}

@Composable
private fun Section(empty: Boolean, emptyText: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (empty) Text(emptyText, color = Wood) else content()
    }
}

@Composable
private fun Avatar(data: AppData, name: String) {
    Box(Modifier.size(72.dp).clip(CircleShape).background(Rose), Alignment.Center) {
        Text(name.take(1).uppercase(), fontSize = 30.sp, color = Brown)
        data.avatarPath?.let { AsyncImage(it, "Аватарка", Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
    }
}

@Composable
private fun Count(value: Int, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value.toString(), style = MaterialTheme.typography.titleLarge, color = Brown)
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun EditProfile(vm: LibraryViewModel, data: AppData, currentName: String, onClose: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(data.displayName ?: currentName) }
    var bio by rememberSaveable { mutableStateOf(data.bio.orEmpty()) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) vm.setAvatar(uri)
    }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Изменить профиль") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton({ picker.launch("image/*") }, Modifier.fillMaxWidth()) { Text("Выбрать аватарку") }
                OutlinedTextField(name, { name = it.take(30) }, label = { Text("Имя") }, singleLine = true)
                OutlinedTextField(bio, { bio = it.take(150) }, label = { Text("О себе") }, maxLines = 4)
            }
        },
        confirmButton = { TextButton({ vm.updateProfile(name, bio); onClose() }) { Text("Сохранить") } },
        dismissButton = { TextButton(onClose) { Text("Отмена") } },
    )
}
