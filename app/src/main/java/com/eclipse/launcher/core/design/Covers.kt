package com.eclipse.launcher.core.design

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
    val crown = game.uri in LocalCrowned.current
    Box(modifier) {
        if (game.uri.startsWith("app:")) {
            // Android games: the app's own icon on a soft panel in the system colour
            Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF2F6B4A), Color(0xFF173726)), Offset.Zero, Offset.Infinite)))
            AppIcon(game.fileName, Modifier.align(Alignment.Center).fillMaxSize(0.46f))
            Text(game.title, style = CardTitle.copy(fontSize = titleSize * 0.8f, lineHeight = titleSize * 0.8f), color = Color.White, maxLines = 1,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.align(Alignment.BottomStart).padding(10.dp))
        } else if (path != null) {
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
        if (crown) Text("♛", color = Color(0xFFFFD24A), fontSize = titleSize * 1.1f,
            modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).background(Color.Black.copy(alpha = 0.55f), androidx.compose.foundation.shape.CircleShape).padding(horizontal = 6.dp, vertical = 1.dp))
    }
}

/** Game uris that earned a crown (all RetroAchievements earned, or marked completed). */
val LocalCrowned = androidx.compose.runtime.staticCompositionLocalOf<Set<String>> { emptySet() }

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
    android.text.format.DateUtils.getRelativeTimeSpanString(it, System.currentTimeMillis(), android.text.format.DateUtils.MINUTE_IN_MILLIS).toString()
}

/** An installed app's own icon, loaded off the main thread. */
@Composable
fun AppIcon(packageName: String, modifier: Modifier) {
    val ctx = LocalContext.current
    val icon by produceState<ImageBitmap?>(null, packageName) {
        value = withContext(Dispatchers.IO) {
            runCatching { ctx.packageManager.getApplicationIcon(packageName).toBitmap(192, 192).asImageBitmap() }.getOrNull()
        }
    }
    val bmp = icon
    if (bmp != null) Image(bmp, null, modifier.clip(RoundedCornerShape(10.dp)))
    else Box(modifier.clip(RoundedCornerShape(10.dp)).background(Eclipse.colors.surfaceHigh))
}

/** "3 h 20 min", "45 min", or null when there's nothing to show. */
fun playTimeText(seconds: Long): String? {
    val m = seconds / 60
    return when { m < 1 -> null; m < 60 -> "$m min"; else -> "${m / 60} h" + (if (m % 60 > 0) " ${m % 60} min" else "") }
}
