package kz.team.bookdiary.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kz.team.bookdiary.R
import kz.team.bookdiary.model.Auth
import kz.team.bookdiary.ui.AppViewModel
import kz.team.bookdiary.ui.PhotoHeader

@Composable
fun AuthScreen(vm: AppViewModel) {
    val error by vm.authError.collectAsStateWithLifecycle()
    val busy by vm.authBusy.collectAsStateWithLifecycle()
    var register by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var repeat by rememberSaveable { mutableStateOf("") }
    var show by rememberSaveable { mutableStateOf(false) }
    val hidden = if (show) VisualTransformation.None else PasswordVisualTransformation()

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding()) {
        PhotoHeader(R.drawable.header_book, "Книжный уголок", height = 240.dp, subtitle = "Қош келдің · Добро пожаловать")
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            TabRow(if (register) 1 else 0) {
                Tab(!register, { register = false; vm.clearAuthError() }, text = { Text("Вход") })
                Tab(register, { register = true; vm.clearAuthError() }, text = { Text("Регистрация") })
            }
            OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("Никнейм или номер телефона") }, singleLine = true)
            val keyboard = KeyboardOptions(keyboardType = KeyboardType.Password)
            OutlinedTextField(
                password, { password = it }, Modifier.fillMaxWidth(), label = { Text("Пароль") },
                singleLine = true, visualTransformation = hidden, keyboardOptions = keyboard,
            )
            if (register) {
                Column {
                    Auth.passwordRules(password, name).forEach {
                        Text(
                            (if (it.ok) "✓ " else "• ") + it.text,
                            color = if (it.ok) Color(0xFF3F7D4E) else MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
                OutlinedTextField(
                    repeat, { repeat = it }, Modifier.fillMaxWidth(), label = { Text("Повторите пароль") },
                    singleLine = true, visualTransformation = hidden, keyboardOptions = keyboard,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(show, { show = it })
                Text("Показать пароль")
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Button(
                { if (register) vm.register(name, password, repeat) else vm.login(name, password) },
                Modifier.fillMaxWidth(), enabled = !busy,
            ) { Text(if (register) "Создать аккаунт" else "Войти") }
            Text("Аккаунт хранится только на этом телефоне. Номер не подтверждается по SMS.", style = MaterialTheme.typography.bodySmall)
        }
    }
}
