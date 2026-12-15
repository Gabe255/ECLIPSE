package com.eclipse.launcher.feature.hub

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.eclipse.launcher.core.design.ConsoleCard
import com.eclipse.launcher.core.design.Eclipse
import com.eclipse.launcher.core.design.GameCover
import com.eclipse.launcher.core.design.StatusCluster
import com.eclipse.launcher.core.design.playTimeText
import com.eclipse.launcher.core.design.relativeTime
import com.eclipse.launcher.core.display.HubController.Focus
import com.eclipse.launcher.core.library.SystemCatalog
import com.eclipse.launcher.feature.dashboard.GameTitle
import com.eclipse.launcher.feature.dashboard.SystemBackdrop
import java.io.File

/**
 * The top screen in two-screen mode (Cocoon-style): nothing to press, only the art and details of whatever is
 * selected on the bottom screen, full-bleed, with a slow drift so it feels alive.
 */
@Composable
fun DualShowcase(focus: Focus?, onTap: () -> Unit = {}) {
    val c = Eclipse.colors
    val drift = rememberInfiniteTransition(label = "drift")
    val zoom by drift.animateFloat(1f, 1.06f, infiniteRepeatable(tween(14_000, easing = LinearEasing), RepeatMode.Reverse), label = "z")
    val inMs = Eclipse.motion.ms(420); val outMs = Eclipse.motion.ms(300); val infoIn = Eclipse.motion.ms(300); val infoOut = Eclipse.motion.ms(150)
    fun keyOf(f: Focus?) = when (f) { is Focus.Game -> "g" + f.game.uri; is Focus.System -> "s" + f.tile.system.id + f.tile.artVersion; is Focus.Dock -> "d"; null -> "" }
    // Tapping the top screen does what A does on the bottom screen (open the system, play the game)
    Box(Modifier.fillMaxSize().background(Color(0xFF05050A))
        .clickable(androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null, onClick = onTap)) {
        AnimatedContent(focus, contentKey = { keyOf(it) }, transitionSpec = { fadeIn(tween(inMs)) togetherWith fadeOut(tween(outMs)) }, label = "show") { focus ->
            Box(Modifier.fillMaxSize().graphicsLayer { scaleX = zoom; scaleY = zoom }) {
                when (focus) {
                    is Focus.Game -> {
                        val g = focus.game
                        when {
                            g.heroPath != null -> AsyncImage(File(g.heroPath), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                            g.coverPath != null -> AsyncImage(File(g.coverPath), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().blur(36.dp))
                            else -> Wash(SystemCatalog.byId(g.systemId)?.tint ?: c.accent)
                        }
                    }
                    is Focus.System -> {
                        val t = focus.tile
                        if (!SystemBackdrop(t, Modifier.fillMaxSize())) {
                            val face = t.face
                            when {
                                face?.heroPath != null -> AsyncImage(File(face.heroPath), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                else -> Wash(t.system.tint)
                            }
                        }
                    }
                    else -> Wash(c.accent)
                }
            }
        }
        // Scrims so text stays readable over bright art
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.45f), 0.25f to Color.Transparent, 0.55f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.85f))))
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to Color.Black.copy(alpha = 0.55f), 0.6f to Color.Transparent)))

        // Floating status pill, top right
        Box(Modifier.align(Alignment.TopEnd).padding(18.dp).clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.35f)).padding(horizontal = 14.dp, vertical = 6.dp)) {
            StatusCluster()
        }

        // Title block, bottom left
        AnimatedContent(focus, Modifier.align(Alignment.BottomStart), contentKey = { keyOf(it) }, transitionSpec = { fadeIn(tween(infoIn)) togetherWith fadeOut(tween(infoOut)) }, label = "info") { focus ->
            Row(Modifier.padding(start = 44.dp, end = 44.dp, bottom = 34.dp), verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f).widthIn(max = 760.dp)) {
                    when (focus) {
                        is Focus.Game -> {
                            val g = focus.game
                            val sys = SystemCatalog.byId(g.systemId)
                            Text(listOfNotNull(sys?.name, g.releaseYear?.toString(), g.genre).joinToString("  ·  "), style = MaterialTheme.typography.titleMedium, color = Color.White.copy(alpha = 0.8f))
                            GameTitle(g, g.title, MaterialTheme.typography.displayLarge.copy(fontSize = 46.sp, lineHeight = 48.sp), Color.White, logoHeight = 110.dp)
                            val meta = listOfNotNull(relativeTime(g.lastPlayedAt)?.let { "Played $it" }, playTimeText(g.playSeconds), if (g.favorite) "★ Favorite" else null)
                            if (meta.isNotEmpty()) Text(meta.joinToString("  ·  "), style = MaterialTheme.typography.titleMedium, color = Color.White.copy(alpha = 0.85f), modifier = Modifier.padding(top = 4.dp))
                            g.description?.let { Text(it, style = MaterialTheme.typography.bodyLarge, color = Color.White.copy(alpha = 0.78f), maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp)) }
                        }
                        is Focus.System -> {
                            val t = focus.tile
                            Text("${t.system.maker}  ·  ${t.system.year}", style = MaterialTheme.typography.titleMedium, color = Color.White.copy(alpha = 0.8f))
                            if (t.art == null) Text(t.system.name, style = MaterialTheme.typography.displayLarge.copy(fontSize = 54.sp), color = Color.White)
                            Text("${t.gameCount} games", style = MaterialTheme.typography.titleLarge, color = Color.White.copy(alpha = 0.9f))
                        }
                        is Focus.Dock -> Text(focus.label, style = MaterialTheme.typography.displayLarge.copy(fontSize = 54.sp), color = Color.White)
                        null -> Text("ECLIPSE", style = MaterialTheme.typography.displayLarge.copy(fontSize = 54.sp), color = Color.White)
                    }
                }
                when (focus) {
                    is Focus.Game -> GameCover(focus.game, SystemCatalog.byId(focus.game.systemId),
                        Modifier.width(150.dp).aspectRatio(0.72f).shadow(18.dp, RoundedCornerShape(12.dp)).clip(RoundedCornerShape(12.dp)), titleSize = 14.sp)
                    is Focus.System -> if (focus.tile.art == null) ConsoleCard(focus.tile.system,
                        Modifier.width(220.dp).height(150.dp).shadow(18.dp, RoundedCornerShape(18.dp)).clip(RoundedCornerShape(18.dp)), showName = false)
                    else -> Spacer(Modifier)
                }
            }
        }
    }
}

@Composable
private fun Wash(tint: Color) = Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF06050D), tint.copy(alpha = 0.85f), Color(0xFF06050D)))))
