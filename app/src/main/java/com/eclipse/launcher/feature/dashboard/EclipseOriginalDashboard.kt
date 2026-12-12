package com.eclipse.launcher.feature.dashboard

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.eclipse.launcher.core.design.CosmicBackground
import com.eclipse.launcher.core.design.Eclipse
import com.eclipse.launcher.core.design.EclipseButton
import com.eclipse.launcher.core.design.Eyebrow
import com.eclipse.launcher.core.design.FocusCard
import com.eclipse.launcher.core.design.HintChip
import com.eclipse.launcher.core.design.SystemPlanet
import com.eclipse.launcher.core.settings.HomeLayout

/**
 * ECLIPSE Original: the home is your system collection. A wide row of planets; the focused system
 * fills the stage behind it with its own colour, name and game count.
 */
object EclipseOriginalDashboard : DashboardPreset {
    override val id = "eclipse"
    override val name = "ECLIPSE Original"
    override val description = "Cinematic system planets with a stage that follows your focus."

    @Composable
    override fun Render(state: DashboardState, actions: DashboardActions) {
        var focusedId by remember { mutableStateOf(state.systems.firstOrNull()?.system?.id) }
        val focused = state.systems.firstOrNull { it.system.id == focusedId } ?: state.systems.firstOrNull()
        val motion = Eclipse.motion
        CosmicBackground(tint = focused?.system?.tint) {
            Column(Modifier.fillMaxSize().padding(horizontal = 40.dp, vertical = 28.dp)) {
                TopBar(actions)
                if (state.systems.isEmpty()) {
                    EmptyUniverse(state, actions)
                    return@Column
                }
                Spacer(Modifier.height(18.dp))
                AnimatedContent(
                    targetState = focused,
                    transitionSpec = { fadeIn(tween(motion.ms(220))) togetherWith fadeOut(tween(motion.ms(160))) },
                    label = "stage",
                    modifier = Modifier.weight(1f),
                ) { tile ->
                    if (tile != null) Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.Center) {
                        Eyebrow("${tile.system.maker} · ${tile.system.year}")
                        Text(tile.system.name.uppercase(), style = MaterialTheme.typography.displayMedium, color = Eclipse.colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(6.dp))
                        Text("${tile.gameCount} ${if (tile.gameCount == 1) "game" else "games"}", style = MaterialTheme.typography.titleMedium, color = Eclipse.colors.textDim)
                        state.continuePlaying?.takeIf { it.systemId == tile.system.id }?.let {
                            Spacer(Modifier.height(10.dp))
                            Text("Last played: ${it.title}", style = MaterialTheme.typography.bodyMedium, color = Eclipse.colors.accent)
                        }
                    }
                }
                if (state.settings.homeLayout == HomeLayout.GRID) {
                    LazyVerticalGrid(
                        GridCells.Adaptive(150.dp), Modifier.weight(1.4f),
                        contentPadding = PaddingValues(8.dp), horizontalArrangement = Arrangement.spacedBy(18.dp), verticalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        items(state.systems, key = { it.system.id }) { t ->
                            PlanetCard(t, Modifier.size(150.dp).onFocusChanged { if (it.isFocused) focusedId = t.system.id }) { actions.openSystem(t.system.id) }
                        }
                    }
                } else {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(22.dp),
                        contentPadding = PaddingValues(vertical = 18.dp, horizontal = 6.dp),
                    ) {
                        items(state.systems, key = { it.system.id }) { t ->
                            PlanetCard(t, Modifier.size(width = 168.dp, height = 188.dp).onFocusChanged { if (it.isFocused) focusedId = t.system.id }) { actions.openSystem(t.system.id) }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                    HintChip("A", "Open")
                    HintChip("L3", "Grid / row")
                    HintChip("Y", "Search")
                    HintChip("START", "Settings")
                }
            }
        }
    }
}

@Composable
internal fun TopBar(actions: DashboardActions) {
    val c = Eclipse.colors
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("ECLIPSE", style = MaterialTheme.typography.titleLarge, color = c.text)
        Spacer(Modifier.width(10.dp))
        Box(Modifier.size(6.dp).padding(0.dp)) {}
        Spacer(Modifier.weight(1f))
        EclipseButton("Search", actions::openSearch)
        Spacer(Modifier.width(10.dp))
        EclipseButton("Themes", actions::openThemeStudio)
        Spacer(Modifier.width(10.dp))
        EclipseButton("Settings", actions::openSettings)
    }
}

@Composable
internal fun PlanetCard(tile: SystemTile, modifier: Modifier, onClick: () -> Unit) {
    FocusCard(onClick = onClick, modifier = modifier, focusScale = 1.08f) { focused ->
        Column(Modifier.fillMaxSize().padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            SystemPlanet(tile.system, Modifier.fillMaxWidth().weight(1f))
            Text(
                tile.system.name, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = if (focused) Eclipse.colors.text else Eclipse.colors.textDim,
            )
        }
    }
}

@Composable
internal fun EmptyUniverse(state: DashboardState, actions: DashboardActions) {
    val c = Eclipse.colors
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Eyebrow("Your universe starts here")
        Spacer(Modifier.height(10.dp))
        Text(if (state.scanning) "SCANNING YOUR GAMES…" else "NO SYSTEMS YET", style = MaterialTheme.typography.displayMedium, color = c.text)
        Spacer(Modifier.height(10.dp))
        Text(
            if (state.hasSources) "No games were found in your folders yet. Systems appear here as soon as ECLIPSE finds games for them."
            else "Pick the folder where your games live. ECLIPSE sorts them into systems for you.",
            style = MaterialTheme.typography.bodyLarge, color = c.textDim,
        )
        Spacer(Modifier.height(24.dp))
        EclipseButton(if (state.hasSources) "Add another folder" else "Choose game folder", actions::addGameFolder, primary = true)
    }
}
