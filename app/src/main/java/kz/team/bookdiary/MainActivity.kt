package kz.team.bookdiary

import android.os.Bundle
import kz.team.bookdiary.ui.theme.Wheat
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Alignment
import androidx.compose.material.icons.filled.Person
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import kz.team.bookdiary.ui.PhotoHeader
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.*
import kz.team.bookdiary.ui.AuthViewModel
import kz.team.bookdiary.ui.LibraryViewModel
import kz.team.bookdiary.ui.SearchViewModel
import kz.team.bookdiary.ui.ViewModelFactory
import kz.team.bookdiary.ui.screens.*
import kz.team.bookdiary.ui.theme.BookTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { App() }
    }
}

@androidx.compose.runtime.Composable
private fun App(vm: LibraryViewModel = viewModel(factory = ViewModelFactory)) {
    val data by vm.data.collectAsStateWithLifecycle()
    // Выбор пользователя важнее настройки телефона
    BookTheme(data.darkTheme ?: isSystemInDarkTheme()) { Screens(vm) }
}

@OptIn(ExperimentalMaterial3Api::class)
@androidx.compose.runtime.Composable
private fun Screens(
    vm: LibraryViewModel,
    auth: AuthViewModel = viewModel(factory = ViewModelFactory),
    search: SearchViewModel = viewModel(factory = ViewModelFactory),
) {
    val ready by auth.ready.collectAsStateWithLifecycle()
    if (!ready) return // база ещё читается, на экране заставка
    val user by auth.user.collectAsStateWithLifecycle()
    if (user == null) {
        Surface(Modifier.fillMaxSize()) { AuthScreen(auth) }
        return
    }
    val data by vm.data.collectAsStateWithLifecycle()
    val kk = data.language == "kk"
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val tabs = listOf(
        Triple("main", if (kk) "Басты" else "Главная", Icons.Filled.Home),
        Triple("search", if (kk) "Іздеу" else "Поиск", Icons.Filled.Search),
        Triple("home", "Профиль", Icons.Filled.Person),
        Triple("shelves", if (kk) "Сөрелер" else "Полки", Icons.Filled.Menu),
        Triple("awards", if (kk) "Марапаттар" else "Награды", Icons.Filled.Star),
    )
    fun openTab(target: String) {
        if (target == "main") {
            // Всегда возвращаемся на саму главную, убирая все экраны поверх неё
            nav.popBackStack("main", inclusive = false)
        } else {
            nav.navigate(target) {
                popUpTo("main")
                launchSingleTop = true
            }
        }
    }

    // launchSingleTop: двойное нажатие не открывает один экран дважды
    fun open(target: String) = nav.navigate(target) { launchSingleTop = true }

    val isTab = tabs.any { it.first == route }
    val screenTitle = when (route) {
        "home" -> if (kk) "Менің бұрышым" else "Мой уголок"
        "read/{id}" -> if (kk) "Оқу" else "Чтение"
        "search" -> if (kk) "Кітап іздеу" else "Найти книгу"
        "shelves" -> if (kk) "Сөрелерім" else "Мои полки"
        "awards" -> if (kk) "Марапаттарым" else "Мои награды"
        "shop" -> if (kk) "Әшекейлер дүкені" else "Магазин украшений"
        "add" -> if (kk) "Кітап қосу" else "Своя книга"
        "chat/{id}" -> if (kk) "Кітап тобы" else "Группа книги"
        else -> if (kk) "Кітап туралы" else "О книге"
    }

    Scaffold(topBar = {
        // Заголовок показывает, где вы; стрелка возвращает на шаг назад
        // У главной и уголка свой заголовок
        val header = when (route) {
            "search" -> R.drawable.header_old
            "shelves" -> R.drawable.header_shelf
            "awards" -> R.drawable.header_old
            else -> null
        }
        if (header != null) PhotoHeader(header, screenTitle, height = 150.dp)
        else if (route != null && route != "main" && route != "home") TopAppBar(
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
                    icon = {
                        if (target == "home") {
                            // Профиль выделен круглой кнопкой по центру
                            Box(Modifier.size(46.dp).background(Wheat, CircleShape), Alignment.Center) {
                                Icon(icon, label, tint = Color.White)
                            }
                        } else {
                            Icon(icon, label)
                        }
                    },
                    label = { Text(label, fontSize = 10.sp, letterSpacing = 0.sp, maxLines = 1, softWrap = false) },
                )
            }
        }
    }) { padding ->
        NavHost(nav, "main", Modifier.padding(padding).consumeWindowInsets(padding)) {
            composable("main") { FeedScreen(vm, { openTab("search") }) { open("book/$it") } }
            composable("read/{id}") { ReaderScreen(vm, it.arguments?.getString("id").orEmpty()) }
            composable("home") {
                ProfileScreen(vm, user, auth::logout, { open("shop") }, { openTab("search") }) { open("book/$it") }
            }
            composable("shop") { ShopScreen(vm) }
            composable("add") {
                AddBookScreen(vm) { id -> nav.navigate("book/$id") { popUpTo("add") { inclusive = true } } }
            }
            composable("awards") { AchievementsScreen(vm) }
            composable("search") { SearchScreen(search, vm, { open("book/$it") }, { open("add") }) }
            composable("shelves") { ShelvesScreen(vm, viewModel(factory = ViewModelFactory)) { open("book/$it") } }
            composable("book/{id}") {
                val id = it.arguments?.getString("id").orEmpty()
                DetailsScreen(vm, id, { open("chat/$id") }, { open("read/$id") })
            }
            composable("chat/{id}") { ChatScreen(viewModel(factory = ViewModelFactory)) }
        }
    }
}
