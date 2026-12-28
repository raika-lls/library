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
import kz.team.bookdiary.reminder.REMINDER_HOUR

/** Переключатель ежедневного напоминания и кнопка для проверки. */
@Composable
fun ReminderCard(vm: ReminderViewModel) {
    val data by vm.data.collectAsStateWithLifecycle()
    val on = data.reminderOn == true
    val kk = data.language == "kk"
    var denied by remember { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        denied = !granted
        if (granted) vm.setEnabled(true)
    }

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val label = if (kk) "Оқуды күн сайын $REMINDER_HOUR:00-де еске салу" else "Напоминать о чтении в $REMINDER_HOUR:00"
                Text(label, Modifier.weight(1f))
                Switch(
                    on,
                    { checked ->
                        // С Android 13 на уведомления нужно разрешение
                        if (checked && Build.VERSION.SDK_INT >= 33) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        else vm.setEnabled(checked)
                    },
                    Modifier.semantics { contentDescription = label },
                )
            }
            if (on) TextButton(vm::test) { Text(if (kk) "Еске салуды тексеру" else "Проверить напоминание") }
            if (denied) {
                Text(
                    if (kk) "Телефон баптауларында хабарландыруға рұқсат беріңіз." else "Разрешите уведомления в настройках телефона.",
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}
