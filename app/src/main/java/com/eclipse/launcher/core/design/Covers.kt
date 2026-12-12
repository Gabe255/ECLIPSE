package com.eclipse.launcher.core.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.eclipse.launcher.core.data.GameEntity
import com.eclipse.launcher.core.library.GameSystem
import java.io.File
import kotlin.math.abs

/**
 * A game's cover. Uses scraped art when it exists; otherwise a clean title card in a colour derived from the
 * system and the title, so a library without art still looks deliberate instead of a wall of identical boxes.
 */
@Composable
fun GameCover(game: GameEntity, system: GameSystem?, modifier: Modifier = Modifier, titleSize: TextUnit = 18.sp) {
    val path = game.coverPath
    Box(modifier) {
        if (path != null) {
            AsyncImage(model = File(path), contentDescription = game.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            val color = remember(game.titleKey, system?.id) { placeholderColor(system?.tint ?: Color(0xFF5A5F73), game.titleKey) }
            Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(color, lerp(color, Color.Black, 0.55f)), Offset.Zero, Offset.Infinite)))
            Text(
                game.title.uppercase(), style = CardTitle.copy(fontSize = titleSize, lineHeight = titleSize * 0.95f), color = Color.White,
                maxLines = 3, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.BottomStart).padding(10.dp),
            )
        }
    }
}

/** Placeholder colour: the system's hue, nudged per title, at a fixed comfortable saturation and brightness. */
fun placeholderColor(base: Color, key: String): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(android.graphics.Color.argb(255, (base.red * 255).toInt(), (base.green * 255).toInt(), (base.blue * 255).toInt()), hsv)
    val n = abs(key.hashCode())
    hsv[0] = (hsv[0] + (n % 70) - 35 + 360) % 360
    hsv[1] = 0.42f + (n / 70 % 20) / 100f
    hsv[2] = 0.72f + (n / 1400 % 12) / 100f
    return Color(android.graphics.Color.HSVToColor(hsv))
}

/** How a game "feels": shown on details and the cinematic system page. Only real data. */
fun relativeTime(ms: Long?): String? = ms?.let {
    android.text.format.DateUtils.getRelativeTimeSpanString(it, System.currentTimeMillis(), android.text.format.DateUtils.MINUTE_IN_MILLIS).toString().lowercase()
}
