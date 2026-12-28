package kz.team.bookdiary.ui.theme

import androidx.activity.ComponentActivity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.core.view.WindowCompat

/** Цвета приложения: дерево, бумага и чай. У каждой роли есть светлый и тёмный вариант. */
private class Palette(
    val brick: Color,
    val brown: Color,
    val cream: Color,
    val beige: Color,
    val wheat: Color,
    val rose: Color,
    val roseSoft: Color,
    val wood: Color,
    val paper: Color,
    val today: Color,
    val success: Color,
)

private val light = Palette(
    brick = Color(0xFF75503F), brown = Color(0xFF5A3A2E),
    cream = Color(0xFFFDF9F2), beige = Color(0xFFF5E9D7),
    wheat = Color(0xFFC9974A), rose = Color(0xFFF2A9B6), roseSoft = Color(0xFFFDECEF),
    wood = Color(0xFF6B4432), paper = Color.White, today = Color(0xFFF0DFC2), success = Color(0xFF3F7D4E),
)

// Не чистый чёрный, а тёмный шоколад: вечером не режет глаза и остаётся в стиле приложения
private val dark = Palette(
    brick = Color(0xFFE3AE93), brown = Color(0xFFF3E4D2),
    cream = Color(0xFF1F1713), beige = Color(0xFF2A1F19),
    wheat = Color(0xFFE0B565), rose = Color(0xFFF2A9B6), roseSoft = Color(0xFF4A3035),
    wood = Color(0xFFD6B9A0), paper = Color(0xFF332620), today = Color(0xFF4A3828), success = Color(0xFF8CCB9B),
)

private val LocalPalette = staticCompositionLocalOf { light }

/** Главный цвет: кнопки и выделение. */
val Brick: Color @Composable get() = LocalPalette.current.brick

/** Основной текст. */
val Brown: Color @Composable get() = LocalPalette.current.brown

/** Фон экрана. */
val Cream: Color @Composable get() = LocalPalette.current.cream

/** Фон разделов. */
val Beige: Color @Composable get() = LocalPalette.current.beige
val Wheat: Color @Composable get() = LocalPalette.current.wheat
val Rose: Color @Composable get() = LocalPalette.current.rose
val RoseSoft: Color @Composable get() = LocalPalette.current.roseSoft

/** Второстепенный текст. */
val Wood: Color @Composable get() = LocalPalette.current.wood

/** Карточки поверх фона. */
val Paper: Color @Composable get() = LocalPalette.current.paper

/** Карточка «Книга дня». */
val Today: Color @Composable get() = LocalPalette.current.today
val Success: Color @Composable get() = LocalPalette.current.success

// Эти цвета от темы не зависят: дерево полки, корешки книг и надписи на них и на фото
val Terracotta = Color(0xFFB0604A)
val Sand = Color(0xFFE6CCA6)
val ShelfWood = Color(0xFF6B4432)
val OnPhoto = Color(0xFFFDF9F2)
val Spines = listOf(Color(0xFF75503F), Color(0xFF5A3A2E), Terracotta, Color(0xFF7A5230), Color(0xFF9C6B3C))

private val lightColors = lightColorScheme(
    primary = light.brick, onPrimary = light.cream,
    primaryContainer = light.beige, onPrimaryContainer = light.brown,
    secondary = light.brown, onSecondary = light.cream,
    secondaryContainer = Color(0xFFE8C9B4), onSecondaryContainer = light.brown,
    background = light.cream, onBackground = light.brown,
    surface = light.cream, onSurface = light.brown,
    surfaceVariant = light.beige, onSurfaceVariant = light.brown,
    surfaceContainer = light.beige, surfaceContainerHighest = light.beige,
    outline = Terracotta, error = Color(0xFFA32D1F),
)

private val darkColors = darkColorScheme(
    primary = dark.brick, onPrimary = dark.cream,
    primaryContainer = dark.beige, onPrimaryContainer = dark.brown,
    secondary = dark.wood, onSecondary = dark.cream,
    secondaryContainer = Color(0xFF5B4133), onSecondaryContainer = dark.brown,
    background = dark.cream, onBackground = dark.brown,
    surface = dark.cream, onSurface = dark.brown,
    surfaceVariant = dark.beige, onSurfaceVariant = dark.brown,
    surfaceContainer = dark.beige, surfaceContainerHigh = dark.paper, surfaceContainerHighest = dark.paper,
    outline = Color(0xFFC98A72), error = Color(0xFFFFB4A6),
)

@Composable
fun BookTheme(isDark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val base = Typography()
    val activity = LocalContext.current as? ComponentActivity
    // Значки строки состояния: тёмные на светлом фоне и наоборот
    LaunchedEffect(isDark) {
        val window = activity?.window ?: return@LaunchedEffect
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !isDark
            isAppearanceLightNavigationBars = !isDark
        }
    }
    CompositionLocalProvider(LocalPalette provides if (isDark) dark else light) {
        MaterialTheme(
            colorScheme = if (isDark) darkColors else lightColors,
            // Заголовки с засечками, как в книге. Системные шрифты умеют все казахские буквы: ә ғ қ ң ө ұ ү һ і
            typography = base.copy(
                headlineMedium = base.headlineMedium.copy(fontFamily = FontFamily.Serif),
                headlineSmall = base.headlineSmall.copy(fontFamily = FontFamily.Serif),
                titleLarge = base.titleLarge.copy(fontFamily = FontFamily.Serif),
            ),
            content = content,
        )
    }
}
