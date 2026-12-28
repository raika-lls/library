package kz.team.bookdiary.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kz.team.bookdiary.R
import kz.team.bookdiary.ui.LibraryEvent
import kz.team.bookdiary.ui.LibraryViewModel
import kz.team.bookdiary.ui.PhotoHeader
import kz.team.bookdiary.ui.theme.*

@Composable
fun AddBookScreen(vm: LibraryViewModel, onSaved: (String) -> Unit) {
    var title by rememberSaveable { mutableStateOf("") }
    var author by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var cover by rememberSaveable { mutableStateOf<Uri?>(null) }
    var file by rememberSaveable { mutableStateOf<Uri?>(null) }
    var saving by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        vm.events.collect { event ->
            when (event) {
                is LibraryEvent.BookAdded -> onSaved(event.id)
                LibraryEvent.FileFailed -> { saving = false; failed = true }
            }
        }
    }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) file = uri
    }
    val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) cover = uri
    }

    Column(
        Modifier.fillMaxSize().background(Cream).verticalScroll(rememberScrollState()).imePadding().padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(13.dp),
    ) {
        PhotoHeader(R.drawable.header_old, "Добавить свою книгу", Modifier.clip(RoundedCornerShape(20.dp)), height = 110.dp)
        Text("Заполните информацию и прикрепите электронную версию книги.", color = Wood)
        Surface(
            color = Color(0xFFFFFDF9),
            shape = RoundedCornerShape(24.dp),
            shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    Modifier.size(132.dp, 190.dp).clip(RoundedCornerShape(14.dp)).background(Beige)
                        .clickable { coverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    contentAlignment = Alignment.Center,
                ) {
                    if (cover == null) Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("♡", fontSize = 34.sp, color = Rose)
                        Text("Добавить обложку", color = Wood)
                        Text("JPG или PNG", style = MaterialTheme.typography.labelSmall, color = Wood)
                    } else AsyncImage(cover, "Обложка книги", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                }
                OutlinedButton({ coverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, Modifier.fillMaxWidth()) {
                    Text(if (cover == null) "Выбрать обложку" else "Изменить обложку")
                }
                OutlinedTextField(title, { title = it }, Modifier.fillMaxWidth(), label = { Text("Название книги *") }, singleLine = true)
                OutlinedTextField(author, { author = it }, Modifier.fillMaxWidth(), label = { Text("Автор") }, singleLine = true)
                OutlinedTextField(description, { description = it }, Modifier.fillMaxWidth(), label = { Text("Описание") }, minLines = 3)
                Surface(color = RoseSoft, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Файл книги *", style = MaterialTheme.typography.titleMedium, color = Brown)
                        Text("Обязательно прикрепите саму книгу. Поддерживаются PDF, EPUB и TXT.", color = Wood, style = MaterialTheme.typography.bodySmall)
                        OutlinedButton({ filePicker.launch(arrayOf("application/pdf", "application/epub+zip", "application/octet-stream", "text/plain")) }, Modifier.fillMaxWidth()) {
                            Text(if (file == null) "＋ Выбрать файл книги" else "✓ ${file?.lastPathSegment ?: "Файл выбран"}")
                        }
                        if (file != null) Text("Файл прикреплён", color = Brown, style = MaterialTheme.typography.labelMedium)
                    }
                }
                if (failed) Text("Не удалось прочитать файл. Выберите PDF, EPUB или TXT.", color = MaterialTheme.colorScheme.error)
                Button(
                    {
                        saving = true
                        failed = false
                        vm.addOwnBook(title, author, description, cover, file)
                    },
                    Modifier.fillMaxWidth(),
                    enabled = title.isNotBlank() && file != null && !saving,
                    colors = ButtonDefaults.buttonColors(containerColor = Brick),
                ) { Text(if (saving) "Сохраняю…" else "Добавить в библиотеку") }
            }
        }
    }
}
