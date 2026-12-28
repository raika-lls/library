package kz.team.bookdiary.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** Ежедневное напоминание: включить, выбрать время, проверить. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderCard(vm: AppViewModel) {
    val data by vm.data.collectAsStateWithLifecycle()
    val on = data.reminderOn == true
    val hour = data.reminderHour ?: 20
    val minute = data.reminderMinute ?: 0
    val time = "%02d:%02d".format(hour, minute)
    var denied by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        denied = !granted
        if (granted) vm.setReminder(true, hour, minute)
    }

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Оқуды күн сайын еске салу", Modifier.weight(1f))
                Switch(
                    on,
                    { checked ->
                        // С Android 13 на уведомления нужно разрешение
                        if (checked && Build.VERSION.SDK_INT >= 33) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        else vm.setReminder(checked, hour, minute)
                    },
                    Modifier.semantics { contentDescription = "Еске салу" },
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ picking = true }) { Text("Уақыты: $time") }
                if (on) TextButton(vm::testReminder) { Text("Тексеру") }
            }
            if (denied) Text("Телефон баптауларында хабарландыруға рұқсат беріңіз.", color = MaterialTheme.colorScheme.error)
        }
    }
    if (picking) {
        val state = rememberTimePickerState(hour, minute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { picking = false },
            title = { Text("Еске салу уақыты") },
            text = { TimePicker(state) },
            confirmButton = { TextButton({ vm.setReminder(on, state.hour, state.minute); picking = false }) { Text("Сақтау") } },
            dismissButton = { TextButton({ picking = false }) { Text("Бас тарту") } },
        )
    }
}
