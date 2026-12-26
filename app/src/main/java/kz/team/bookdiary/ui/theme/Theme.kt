package kz.team.bookdiary.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily

val Brick = Color(0xFF8B3A2B)
val Brown = Color(0xFF5A3A2E)
val Terracotta = Color(0xFFB0604A)
val Cream = Color(0xFFF7EFE4)
val Beige = Color(0xFFEDDFCB)
val Wheat = Color(0xFFD4A066)
val Wood = Color(0xFF6B4432)

private val colors = lightColorScheme(
    primary = Brick, onPrimary = Cream,
    primaryContainer = Beige, onPrimaryContainer = Brown,
    secondary = Brown, onSecondary = Cream,
    secondaryContainer = Color(0xFFE8C9B4), onSecondaryContainer = Brown,
    background = Cream, onBackground = Brown,
    surface = Cream, onSurface = Brown,
    surfaceVariant = Beige, onSurfaceVariant = Brown,
    surfaceContainer = Beige, surfaceContainerHighest = Beige,
    outline = Terracotta, error = Color(0xFFA32D1F),
)

@Composable
fun BookTheme(content: @Composable () -> Unit) {
    val base = Typography()
    MaterialTheme(
        colorScheme = colors,
        typography = base.copy(
            headlineMedium = base.headlineMedium.copy(fontFamily = FontFamily.Serif),
            headlineSmall = base.headlineSmall.copy(fontFamily = FontFamily.Serif),
            titleLarge = base.titleLarge.copy(fontFamily = FontFamily.Serif),
        ),
        content = content,
    )
}
