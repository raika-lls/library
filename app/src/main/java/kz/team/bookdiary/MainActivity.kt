package kz.team.bookdiary

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.*
import kz.team.bookdiary.ui.AppViewModel
import kz.team.bookdiary.ui.screens.*
import kz.team.bookdiary.ui.theme.BookTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { BookTheme { App() } }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@androidx.compose.runtime.Composable
private fun App(vm: AppViewModel = viewModel()) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val tabs = listOf(
        Triple("home", "Уголок", Icons.Filled.Home),
        Triple("search", "Поиск", Icons.Filled.Search),
        Triple("shelves", "Полки", Icons.Filled.Menu),
        Triple("awards", "Награды", Icons.Filled.Star),
    )
    fun openTab(target: String) {
        if (target == "home") {
            // Всегда возвращаемся на сам уголок, убирая все экраны поверх него
            nav.popBackStack("home", inclusive = false)
        } else {
            nav.navigate(target) {
                popUpTo("home")
                launchSingleTop = true
            }
        }
    }

    // launchSingleTop: двойное нажатие не открывает один экран дважды
    fun open(target: String) = nav.navigate(target) { launchSingleTop = true }

    val isTab = tabs.any { it.first == route }
    val screenTitle = when (route) {
        "home" -> "Мой уголок"
        "search" -> "Найти книгу"
        "shelves" -> "Мои полки"
        "awards" -> "Мои награды"
        "shop" -> "Магазин украшений"
        "add" -> "Своя книга"
        "chat/{id}" -> "Группа книги"
        else -> "О книге"
    }

    Scaffold(topBar = {
        // Заголовок показывает, где вы; стрелка возвращает на шаг назад
        TopAppBar(
            title = { Text(screenTitle) },
            navigationIcon = {
                if (route != null && !isTab) {
                    // Проверка не даёт быстрым двойным нажатием закрыть главный экран
                    IconButton({ if (nav.previousBackStackEntry != null) nav.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад")
                    }
                }
            },
        )
    }, bottomBar = {
        if (isTab) NavigationBar {
            tabs.forEach { (target, label, icon) ->
                NavigationBarItem(
                    selected = route == target,
                    onClick = { openTab(target) },
                    icon = { Icon(icon, label) },
                    label = { Text(label) },
                )
            }
        }
    }) { padding ->
        NavHost(nav, "home", Modifier.padding(padding).consumeWindowInsets(padding)) {
            composable("home") {
                HomeScreen(vm, { open("shop") }, { openTab("search") }) { open("book/$it") }
            }
            composable("shop") { ShopScreen(vm) }
            composable("add") {
                AddBookScreen(vm) { id -> nav.navigate("book/$id") { popUpTo("add") { inclusive = true } } }
            }
            composable("awards") { AchievementsScreen(vm) }
            composable("search") { SearchScreen(vm, { open("book/$it") }, { open("add") }) }
            composable("shelves") { ShelvesScreen(vm) { open("book/$it") } }
            composable("book/{id}") {
                val id = it.arguments?.getString("id").orEmpty()
                DetailsScreen(vm, id) { open("chat/$id") }
            }
            composable("chat/{id}") {
                ChatScreen(vm, it.arguments?.getString("id").orEmpty())
            }
        }
    }
}
