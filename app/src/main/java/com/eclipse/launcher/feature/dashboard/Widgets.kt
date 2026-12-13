package com.eclipse.launcher.feature.dashboard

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eclipse.launcher.core.data.GameEntity
import com.eclipse.launcher.core.design.GameCover
import com.eclipse.launcher.core.design.Tile
import com.eclipse.launcher.core.design.keepFocus
import com.eclipse.launcher.core.design.playTimeText
import com.eclipse.launcher.core.library.SystemCatalog
import kotlinx.coroutines.delay
import java.text.DateFormat
import java.util.Date

/**
 * Home widgets: small panels the user turns on, off and orders in Settings → Home & systems → Widgets.
 * They sit apart from the systems, so games never mix into the system row. Each one shows real data only.
 */
@Composable
fun WidgetStrip(state: DashboardState, actions: DashboardActions, modifier: Modifier = Modifier, height: Dp = 132.dp, light: Boolean = false) {
    val ids = state.settings.widgets.filter { id ->
        when (id) {
            "recent" -> state.recentlyPlayed.isNotEmpty()
            "favorites" -> state.favorites.isNotEmpty()
            "stats" -> state.systems.any { it.gameCount > 0 }
            else -> true
        }
    }
    if (ids.isEmpty()) return
    val ink = if (light) Color(0xFF1B1D24) else Color.White
    val panel = if (light) Color.Black.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.42f)
    LazyRow(modifier.keepFocus().height(height), contentPadding = PaddingValues(horizontal = 40.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        items(ids, key = { it }) { id ->
            Column(Modifier.fillMaxHeight().clip(RoundedCornerShape(18.dp)).background(panel).padding(horizontal = 14.dp, vertical = 10.dp)) {
                Text(com.eclipse.launcher.core.settings.WIDGETS[id] ?: id, style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp), color = ink.copy(alpha = 0.75f))
                Spacer(Modifier.height(6.dp))
                when (id) {
                    "recent" -> Covers(state.recentlyPlayed.take(6), actions, ink)
                    "favorites" -> Covers(state.favorites.take(6), actions, ink)
                    "stats" -> Stats(state, actions, ink)
                    "clock" -> Clock(ink)
                }
            }
        }
    }
}

@Composable
private fun Covers(games: List<GameEntity>, actions: DashboardActions, ink: Color) {
    var focused by remember { mutableStateOf<GameEntity?>(null) }
    Column {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (g in games) Tile({ actions.launchGame(g.uri) }, Modifier.size(width = 58.dp, height = 74.dp), radius = 6.dp, gap = 2.dp, lift = 1.06f,
                onFocused = { focused = g }, ring = ink) {
                GameCover(g, SystemCatalog.byId(g.systemId), Modifier.fillMaxSize(), titleSize = 9.sp)
            }
        }
        Text(focused?.title ?: " ", style = MaterialTheme.typography.bodyMedium, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width((games.size * 64).dp.coerceAtLeast(160.dp)).padding(top = 2.dp))
    }
}

@Composable
private fun Stats(state: DashboardState, actions: DashboardActions, ink: Color) {
    val total = state.systems.sumOf { it.gameCount }
    val systems = state.systems.count { it.gameCount > 0 }
    val top = state.mostPlayed
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
        Number("$total", "games", ink)
        Number("$systems", "systems", ink)
        Number(playTimeText(state.totalPlaySeconds) ?: "0 min", "played", ink)
        if (top != null) Tile({ actions.openGame(top.uri) }, Modifier.size(width = 170.dp, height = 74.dp), radius = 8.dp, gap = 2.dp, lift = 1.03f, ring = ink) {
            Row(Modifier.fillMaxSize().background(ink.copy(alpha = 0.08f)), verticalAlignment = Alignment.CenterVertically) {
                GameCover(top, SystemCatalog.byId(top.systemId), Modifier.width(52.dp).fillMaxHeight(), titleSize = 8.sp)
                Column(Modifier.padding(horizontal = 8.dp)) {
                    Text("Most played", style = MaterialTheme.typography.labelMedium, color = ink.copy(alpha = 0.7f))
                    Text(top.title, style = MaterialTheme.typography.titleSmall, color = ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun Number(value: String, label: String, ink: Color) = Column {
    Text(value, style = MaterialTheme.typography.headlineSmall, color = ink)
    Text(label, style = MaterialTheme.typography.bodyMedium, color = ink.copy(alpha = 0.7f))
}

@Composable
private fun Clock(ink: Color) {
    var now by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) { while (true) { now = Date(); delay(20_000) } }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    Box(Modifier.width(170.dp)) {
        Column {
            Text(android.text.format.DateFormat.getTimeFormat(ctx).format(now), style = MaterialTheme.typography.displaySmall, color = ink)
            Text(DateFormat.getDateInstance(DateFormat.FULL).format(now), style = MaterialTheme.typography.bodyMedium, color = ink.copy(alpha = 0.75f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
