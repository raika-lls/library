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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kz.team.bookdiary.ui.AppViewModel
import kz.team.bookdiary.ui.theme.Beige

@Composable
fun AddBookScreen(vm: AppViewModel, onSaved: (String) -> Unit) {
    var title by rememberSaveable { mutableStateOf("") }
    var author by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var cover by rememberSaveable { mutableStateOf<Uri?>(null) }
    var file by rememberSaveable { mutableStateOf<Uri?>(null) }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) file = uri
    }
    var saving by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) cover = uri
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier.size(130.dp, 190.dp).clip(RoundedCornerShape(10.dp)).background(Beige)
                .clickable { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            contentAlignment = Alignment.Center,
        ) {
            if (cover == null) Text("📷\nОбложка", fontSize = 20.sp)
            else AsyncImage(cover, "Обложка", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
        OutlinedTextField(title, { title = it }, Modifier.fillMaxWidth(), label = { Text("Название") })
        OutlinedTextField(author, { author = it }, Modifier.fillMaxWidth(), label = { Text("Автор") })
        OutlinedTextField(description, { description = it }, Modifier.fillMaxWidth(), label = { Text("Описание") }, minLines = 3)
        OutlinedButton({ filePicker.launch(arrayOf("application/pdf", "text/plain")) }, Modifier.fillMaxWidth()) {
            Text(if (file == null) "📎 Загрузить файл книги (PDF, TXT)" else "✅ Файл выбран")
        }
        Button(
            {
                saving = true
                vm.addOwnBook(title, author, description, cover, file, onSaved)
            },
            Modifier.fillMaxWidth(), enabled = title.isNotBlank() && !saving,
        ) { Text("Поставить на полку") }
    }
}
