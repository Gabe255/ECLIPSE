package com.eclipse.launcher.feature.pods

import com.eclipse.launcher.core.design.grab
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eclipse.launcher.core.data.GameEntity
import com.eclipse.launcher.core.design.Eclipse
import com.eclipse.launcher.core.design.GameCover
import com.eclipse.launcher.core.design.HintBar
import com.eclipse.launcher.core.design.Tile
import com.eclipse.launcher.core.library.SystemCatalog

/**
 * Pods: small apps inside ECLIPSE, like Cocoon's. Log is the first: your play time, from what ECLIPSE has counted
 * (only time spent in games opened from ECLIPSE).
 */
@Composable
fun LogPod(games: List<GameEntity>, onOpenGame: (GameEntity) -> Unit, onBack: () -> Unit) {
    val c = Eclipse.colors
    BackHandler(onBack = onBack)
    val played = remember(games) { games.filter { it.playSeconds > 0 || it.lastPlayedAt != null } }
    val total = played.sumOf { it.playSeconds }
    val top = remember(played) { played.sortedByDescending { it.playSeconds }.take(12) }
    val recent = remember(played) { played.filter { it.lastPlayedAt != null }.sortedByDescending { it.lastPlayedAt }.take(10) }
    val bySystem = remember(played) { played.groupBy { it.systemId }.mapValues { e -> e.value.sumOf { it.playSeconds } }.entries.sortedByDescending { it.value }.take(6) }
    val first = remember { FocusRequester() }
    LaunchedEffect(top.isNotEmpty()) { if (top.isNotEmpty()) first.grab() }
    Column(Modifier.fillMaxSize().background(c.space)) {
        Row(Modifier.fillMaxWidth().padding(start = 40.dp, end = 40.dp, top = 24.dp), verticalAlignment = Alignment.Bottom) {
            Column {
                Text("PODS", style = MaterialTheme.typography.labelMedium, color = c.textDim)
                Text("Journal", style = MaterialTheme.typography.headlineMedium, color = c.text)
            }
            Spacer(Modifier.weight(1f))
            Stat("Total play time", hours(total)); Stat("Games played", "${played.size}"); Stat("Sessions", "${played.sumOf { it.launchCount }}")
        }
        if (played.isEmpty()) {
            Text("Nothing logged yet. Play a game from ECLIPSE and its time shows up here.", style = MaterialTheme.typography.bodyLarge,
                color = c.textDim, modifier = Modifier.padding(40.dp))
        } else Row(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 34.dp, vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            // Most played, with bars
            Column(Modifier.weight(1.3f).fillMaxHeight()) {
                Text("Most played", style = MaterialTheme.typography.titleMedium, color = c.textDim, modifier = Modifier.padding(start = 6.dp, bottom = 6.dp))
                val max = (top.firstOrNull()?.playSeconds ?: 1).coerceAtLeast(1)
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(6.dp)) {
                    itemsIndexed(top, key = { _, g -> g.uri }) { i, g ->
                        Tile({ onOpenGame(g) }, Modifier.fillMaxWidth().height(58.dp).let { if (i == 0) it.focusRequester(first) else it }, radius = 12.dp, lift = 1.01f) {
                            Row(Modifier.fillMaxSize().background(c.surface).padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                GameCover(g, SystemCatalog.byId(g.systemId), Modifier.size(46.dp).clip(RoundedCornerShape(8.dp)), titleSize = 8.sp)
                                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                    Text(g.title, style = MaterialTheme.typography.titleSmall, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Box(Modifier.padding(top = 5.dp).fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(c.text.copy(alpha = 0.08f))) {
                                        Box(Modifier.fillMaxHeight().fillMaxWidth(g.playSeconds.toFloat() / max).clip(RoundedCornerShape(3.dp)).background(c.accent))
                                    }
                                }
                                Text(hours(g.playSeconds), style = MaterialTheme.typography.labelLarge, color = c.textDim, modifier = Modifier.width(70.dp))
                            }
                        }
                    }
                }
            }
            // By system and recently played
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("By system", style = MaterialTheme.typography.titleMedium, color = c.textDim)
                val smax = (bySystem.firstOrNull()?.value ?: 1).coerceAtLeast(1)
                for ((id, secs) in bySystem) Row(verticalAlignment = Alignment.CenterVertically) {
                    val sys = SystemCatalog.byId(id)
                    Text(sys?.name ?: id, style = MaterialTheme.typography.bodyMedium, color = c.text, maxLines = 1, modifier = Modifier.width(150.dp))
                    Box(Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(4.dp)).background(c.text.copy(alpha = 0.08f))) {
                        Box(Modifier.fillMaxHeight().fillMaxWidth(secs.toFloat() / smax).clip(RoundedCornerShape(4.dp)).background(sys?.tint ?: c.accent))
                    }
                    Text("  " + hours(secs), style = MaterialTheme.typography.labelMedium, color = c.textDim)
                }
                Spacer(Modifier.height(12.dp))
                Text("Recently played", style = MaterialTheme.typography.titleMedium, color = c.textDim)
                val fmt = java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM)
                for (g in recent) Row {
                    Text(g.title, style = MaterialTheme.typography.bodyMedium, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Text(fmt.format(java.util.Date(g.lastPlayedAt!!)), style = MaterialTheme.typography.labelMedium, color = c.textDim)
                }
            }
        }
        HintBar(listOf("A" to "Open game"), listOf("B" to "Back"))
    }
}

@Composable
private fun Stat(label: String, value: String) {
    val c = Eclipse.colors
    Column(Modifier.padding(start = 28.dp), horizontalAlignment = Alignment.End) {
        Text(value, style = MaterialTheme.typography.headlineSmall, color = c.text)
        Text(label, style = MaterialTheme.typography.labelMedium, color = c.textDim)
    }
}

private fun hours(s: Long) = when {
    s >= 3600 -> "%dh %02dm".format(s / 3600, s / 60 % 60)
    s >= 60 -> "${s / 60}m"
    else -> "<1m"
}
