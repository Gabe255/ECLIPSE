package com.eclipse.launcher.feature.system

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.eclipse.launcher.core.data.GameEntity
import com.eclipse.launcher.core.design.ActionPill
import com.eclipse.launcher.core.design.GameCover
import com.eclipse.launcher.core.design.playTimeText
import com.eclipse.launcher.core.library.GameSystem
import java.io.File

/**
 * Single-screen game info (Cocoon/Konsoru-style): on a one-screen device there is no lower screen for details,
 * so X slides this panel up over the console page. A plays, B or X closes.
 */
@Composable
fun GameInfoPanel(
    game: GameEntity?, system: GameSystem, visible: Boolean,
    onPlay: (GameEntity) -> Unit, onFavorite: (GameEntity, Boolean) -> Unit, onDetails: (GameEntity) -> Unit, onClose: () -> Unit,
) {
    AnimatedVisibility(visible && game != null,
        enter = slideInVertically(tween(180)) { it / 3 } + fadeIn(tween(140)),
        exit = slideOutVertically(tween(140)) { it / 3 } + fadeOut(tween(110))) {
        val g = game ?: return@AnimatedVisibility
        androidx.activity.compose.BackHandler(onBack = onClose)
        val play = remember { FocusRequester() }
        LaunchedEffect(g.uri) { runCatching { play.requestFocus() } }
        Box(Modifier.fillMaxSize().background(Color(0xFF07070C))) {
            (g.heroPath ?: g.coverPath)?.let { AsyncImage(File(it), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(), alpha = 0.42f) }
            Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to Color(0xF507070C), 0.6f to Color(0xB307070C), 1f to Color(0x4007070C))))
            Row(Modifier.fillMaxSize().padding(horizontal = 40.dp, vertical = 30.dp), verticalAlignment = Alignment.CenterVertically) {
                GameCover(g, system, Modifier.fillMaxHeight(0.8f).aspectRatio(0.72f).clip(RoundedCornerShape(14.dp)), titleSize = 16.sp)
                Column(Modifier.padding(start = 32.dp).weight(1f).fillMaxHeight(0.86f)) {
                    Text(system.name, style = MaterialTheme.typography.titleSmall, color = Color.White.copy(alpha = 0.6f))
                    if (g.logoPath != null) AsyncImage(File(g.logoPath), g.title, contentScale = ContentScale.Fit, alignment = Alignment.CenterStart,
                        modifier = Modifier.height(86.dp).width(360.dp).padding(vertical = 6.dp))
                    else Text(g.title, style = MaterialTheme.typography.headlineMedium, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    val meta = listOfNotNull(g.releaseYear?.toString(), g.genre, g.developer, g.players?.let { "$it players" })
                    if (meta.isNotEmpty()) Text(meta.joinToString("  ·  "), style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.7f), modifier = Modifier.padding(top = 4.dp))
                    // Activity, from ECLIPSE's own tracking
                    val activity = listOfNotNull(
                        playTimeText(g.playSeconds)?.let { "Played $it" },
                        g.launchCount.takeIf { it > 0 }?.let { "Opened $it time" + if (it == 1) "" else "s" },
                        g.lastPlayedAt?.let { "Last played " + java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM).format(java.util.Date(it)) },
                    )
                    Text(if (activity.isEmpty()) "Not played yet" else activity.joinToString("  ·  "), style = MaterialTheme.typography.titleSmall,
                        color = Color.White, modifier = Modifier.padding(top = 10.dp))
                    Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ActionPill("Play", { onPlay(g) }, Modifier.focusRequester(play), button = "A", primary = true)
                        ActionPill(if (g.favorite) "Unfavorite" else "Favorite", { onFavorite(g, !g.favorite) })
                        ActionPill("Details", { onDetails(g) })
                        ActionPill("Close", onClose, button = "B")
                    }
                    Text(g.description ?: "No description yet. Scrape this game (Y → Change artwork, or Settings → Art & data) to get one.",
                        style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = if (g.description != null) 0.85f else 0.5f),
                        modifier = Modifier.padding(top = 16.dp).fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState()))
                }
            }
        }
    }
}
