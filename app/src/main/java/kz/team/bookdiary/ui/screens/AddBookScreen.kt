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
import kz.team.bookdiary.ui.AppViewModel
import kz.team.bookdiary.ui.PhotoHeader
import kz.team.bookdiary.ui.theme.*

@Composable
fun AddBookScreen(vm: AppViewModel, onSaved: (String) -> Unit) {
    var title by rememberSaveable { mutableStateOf("") }
    var author by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var cover by rememberSaveable { mutableStateOf<Uri?>(null) }
    var file by rememberSaveable { mutableStateOf<Uri?>(null) }
    var saving by remember { mutableStateOf(false) }
    var fileError by rememberSaveable { mutableStateOf(false) }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            file = uri
            fileError = false
        }
    }
    val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) cover = uri
    }

    Column(
        Modifier.fillMaxSize().background(Cream).verticalScroll(rememberScrollState()).imePadding().padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(13.dp),
    ) {
        PhotoHeader(R.drawable.header_old, "Өз кітабыңды қосу", Modifier.clip(RoundedCornerShape(20.dp)), height = 110.dp)
        Text("Мәліметті толтырып, кітаптың электронды нұсқасын тіркеңіз.", color = Wood)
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
                        Text("Мұқаба қосу", color = Wood)
                        Text("JPG немесе PNG", style = MaterialTheme.typography.labelSmall, color = Wood)
                    } else AsyncImage(cover, "Кітап мұқабасы", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                }
                OutlinedButton({ coverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, Modifier.fillMaxWidth()) {
                    Text(if (cover == null) "Мұқаба таңдау" else "Мұқабаны өзгерту")
                }
                OutlinedTextField(title, { title = it }, Modifier.fillMaxWidth(), label = { Text("Кітап атауы *") }, singleLine = true)
                OutlinedTextField(author, { author = it }, Modifier.fillMaxWidth(), label = { Text("Автор") }, singleLine = true)
                OutlinedTextField(description, { description = it }, Modifier.fillMaxWidth(), label = { Text("Сипаттама") }, minLines = 3)
                Surface(color = RoseSoft, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Кітап файлы *", style = MaterialTheme.typography.titleMedium, color = Brown)
                        Text("Кітаптың өзін міндетті түрде тіркеңіз. PDF, EPUB және TXT болады.", color = Wood, style = MaterialTheme.typography.bodySmall)
                        OutlinedButton({ filePicker.launch(arrayOf("application/pdf", "application/epub+zip", "application/octet-stream", "text/plain")) }, Modifier.fillMaxWidth()) {
                            Text(if (file == null) "＋ Кітап файлын таңдау" else "✓ ${file?.lastPathSegment ?: "Файл таңдалды"}")
                        }
                        if (fileError) Text(
                            "Бұл файл ашылмайды. PDF, EPUB немесе TXT файлын таңдаңыз.",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                        ) else if (file != null) Text("Файл тіркелді", color = Brown, style = MaterialTheme.typography.labelMedium)
                    }
                }
                Button(
                    {
                        saving = true
                        vm.addOwnBook(title, author, description, cover, file, onError = {
                            saving = false
                            file = null
                            fileError = true
                        }, onDone = onSaved)
                    },
                    Modifier.fillMaxWidth(),
                    enabled = title.isNotBlank() && file != null && !saving,
                    colors = ButtonDefaults.buttonColors(containerColor = Brick),
                ) { Text(if (saving) "Сақталуда…" else "Кітапханаға қосу") }
            }
        }
    }
}
