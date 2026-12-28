package kz.team.bookdiary.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kz.team.bookdiary.ui.theme.OnPhoto

/** Фото с книгами сверху экрана; тёмный градиент нужен, чтобы заголовок читался. */
@Composable
fun PhotoHeader(
    @DrawableRes image: Int,
    title: String,
    modifier: Modifier = Modifier,
    height: Dp = 130.dp,
    subtitle: String? = null,
) {
    Box(modifier.fillMaxWidth().clip(RoundedCornerShape(bottomStart = 26.dp, bottomEnd = 26.dp))) {
        Image(painterResource(image), null, Modifier.fillMaxWidth().height(height), contentScale = ContentScale.Crop)
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color(0x33000000), Color(0xB3000000)))))
        Column(Modifier.align(Alignment.BottomStart).padding(18.dp)) {
            subtitle?.let { Text(it, color = OnPhoto, style = MaterialTheme.typography.labelLarge) }
            Text(title, color = OnPhoto, style = MaterialTheme.typography.headlineSmall)
        }
    }
}
