package com.eclipse.launcher.feature.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.eclipse.launcher.core.design.Eclipse
import com.eclipse.launcher.core.design.FocusCard
import com.eclipse.launcher.core.design.HintChip
import com.eclipse.launcher.core.design.SystemPlanet
import com.eclipse.launcher.core.library.SystemCatalog

/**
 * "Pocket": a clean, bright, minimal preset for quick launching (inspired by general handheld-console
 * menu ideas: big square tiles, flat background, a quick row of recent games). Same data as every preset.
 */
object PocketDashboard : DashboardPreset {
    override val id = "pocket"
    override val name = "Pocket"
    override val description = "Minimal square tiles and quick launching on a clean background."

    @Composable
    override fun Render(state: DashboardState, actions: DashboardActions) {
        val c = Eclipse.colors
        Box(Modifier.fillMaxSize().background(c.space)) {
            Column(Modifier.fillMaxSize()) {
              com.eclipse.launcher.core.design.TopBar(emptyList(), 0, {}, trailing = {
                  com.eclipse.launcher.core.design.ActionPill("Search", actions::openSearch, Modifier.padding(end = 6.dp))
                  com.eclipse.launcher.core.design.ActionPill("Settings", actions::openSettings, Modifier.padding(end = 14.dp))
              })
              Column(Modifier.weight(1f).padding(start = 36.dp, end = 36.dp, bottom = 22.dp)) {
                if (state.systems.isEmpty()) {
                    Spacer(Modifier.weight(1f))
                    Text(if (state.hasSources) "No games found yet." else "Add the folder where your games live.", style = MaterialTheme.typography.displayMedium, color = c.text)
                    Spacer(Modifier.height(16.dp))
                    if (!state.hasSources) com.eclipse.launcher.core.design.ActionPill("Add game folder", actions::addGameFolder, button = "A", primary = true)
                    Spacer(Modifier.weight(1f))
                    return@Column
                }
                Spacer(Modifier.weight(1f))
                if (state.recentlyPlayed.isNotEmpty()) {
                    Text("Jump back in", style = MaterialTheme.typography.titleMedium, color = c.textDim)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp), contentPadding = PaddingValues(vertical = 12.dp)) {
                        items(state.recentlyPlayed, key = { it.uri }) { g ->
                            val sys = SystemCatalog.byId(g.systemId)
                            FocusCard(onClick = { actions.launchGame(g.uri) }, modifier = Modifier.size(width = 200.dp, height = 64.dp), shape = RoundedCornerShape(14.dp)) {
                                Row(Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(10.dp).clip(RoundedCornerShape(50)).background(sys?.tint ?: c.accent))
                                    Text("  ${g.title}", style = MaterialTheme.typography.titleMedium, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(18.dp), contentPadding = PaddingValues(vertical = 16.dp)) {
                    items(state.systems, key = { it.system.id }) { t ->
                        FocusCard(
                            onClick = { actions.openSystem(t.system.id) },
                            modifier = Modifier.size(196.dp),
                            shape = RoundedCornerShape(10.dp),
                            background = t.system.tint.copy(alpha = if (c.isDark) 0.22f else 0.16f),
                        ) { focused ->
                            Column(Modifier.fillMaxSize().padding(14.dp)) {
                                com.eclipse.launcher.core.design.ConsoleCard(t.system, Modifier.fillMaxWidth().weight(1f), showName = false)
                                Text(t.system.name, style = MaterialTheme.typography.titleMedium, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${t.gameCount} games", style = MaterialTheme.typography.bodyMedium, color = if (focused) c.accent else c.textDim)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                    HintChip("A", "Open"); HintChip("Y", "Search"); HintChip("START", "Settings")
                }
              }
            }
        }
    }
}
