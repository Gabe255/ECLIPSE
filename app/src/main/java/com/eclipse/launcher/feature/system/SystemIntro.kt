package com.eclipse.launcher.feature.system

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eclipse.launcher.core.design.CardTitle
import com.eclipse.launcher.core.library.GameSystem
import kotlinx.coroutines.launch

/**
 * A short "power on" when you open a system (about a second): a line of light opens across the screen in the
 * system's colours, the system's name settles in, then the page appears. Any button or a tap skips it; Back still
 * goes back. Off in Settings → Appearance → System intros, and with Reduce motion.
 */
@Composable
fun SystemIntro(system: GameSystem, environment: Environment, onDone: () -> Unit) {
    val p = remember { Animatable(0f) }
    val fade = remember { Animatable(1f) }
    val focus = remember { FocusRequester() }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    fun skip() = scope.launch { p.snapTo(1f); fade.animateTo(0f, tween(120)); onDone() }
    LaunchedEffect(Unit) {
        runCatching { focus.requestFocus() }
        p.animateTo(1f, tween(850, easing = LinearEasing))
        fade.animateTo(0f, tween(260, easing = FastOutSlowInEasing))
        onDone()
    }
    val bright = environment == Environment.BRIGHT
    val bg = if (bright) Color(0xFFF4F5F8) else lerp(system.tint, Color.Black, 0.82f)
    val ink = if (bright) lerp(system.tint, Color.Black, 0.45f) else Color.White
    Box(
        Modifier.fillMaxSize().graphicsLayer { alpha = fade.value }.background(bg)
            .focusRequester(focus).focusable()
            .onPreviewKeyEvent { e ->
                if (e.type == KeyEventType.KeyDown && e.nativeKeyEvent.keyCode != android.view.KeyEvent.KEYCODE_BACK) { skip(); true } else false
            }
            .clickable(remember { MutableInteractionSource() }, null) { skip() },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val t = p.value
            val open = (t / 0.35f).coerceIn(0f, 1f)          // the line widens
            val lift = ((t - 0.25f) / 0.45f).coerceIn(0f, 1f)   // then opens into a glow
            val w = size.width * open
            val h = 2.dp.toPx() + size.height * 0.5f * lift * lift
            val glow = system.tint.copy(alpha = if (bright) 0.22f else 0.55f)
            drawRect(
                Brush.verticalGradient(listOf(Color.Transparent, glow, Color.Transparent), startY = center.y - h, endY = center.y + h),
                topLeft = Offset(center.x - w / 2, center.y - h), size = androidx.compose.ui.geometry.Size(w, h * 2),
            )
            drawRect(system.tint.copy(alpha = 1f - lift * 0.6f), topLeft = Offset(center.x - w / 2, center.y - 1.dp.toPx()),
                size = androidx.compose.ui.geometry.Size(w, 2.dp.toPx()))
        }
        val shown = ((p.value - 0.35f) / 0.4f).coerceIn(0f, 1f)
        Column(Modifier.graphicsLayer { alpha = shown; val s = 0.92f + 0.08f * shown; scaleX = s; scaleY = s }, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(system.short, style = CardTitle.copy(fontSize = 84.sp, lineHeight = 84.sp), color = ink)
            Spacer(Modifier.height(4.dp))
            Text(system.name.uppercase(), style = MaterialTheme.typography.labelMedium.copy(fontSize = 15.sp), color = ink.copy(alpha = 0.75f))
            Text("${system.maker} · ${system.year}", style = MaterialTheme.typography.bodyMedium, color = ink.copy(alpha = 0.5f))
        }
    }
}
