package com.eclipse.launcher.feature.game

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.eclipse.launcher.core.data.GameEntity
import com.eclipse.launcher.core.design.CosmicBackground
import com.eclipse.launcher.core.design.Eclipse
import com.eclipse.launcher.core.design.EclipseButton
import com.eclipse.launcher.core.design.Eyebrow
import com.eclipse.launcher.core.design.SystemPlanet
import com.eclipse.launcher.core.launch.InstalledEmulator
import com.eclipse.launcher.core.library.GameSystem
import java.text.DateFormat
import java.util.Date

/**
 * Game details: only facts ECLIPSE really knows (file, size, when it was added, launches from
 * ECLIPSE) plus per-game settings: favourite and which emulator opens it.
 */
@Composable
fun GameDetailScreen(
    game: GameEntity,
    system: GameSystem,
    emulators: List<InstalledEmulator>,
    suggestions: List<String>,
    onPlay: () -> Unit,
    onFavorite: (Boolean) -> Unit,
    onEmulator: (String?) -> Unit,
    onBack: () -> Unit,
    onHide: () -> Unit = {},
    onChangeArt: () -> Unit = {},
) {
    val c = Eclipse.colors
    val df = DateFormat.getDateInstance(DateFormat.MEDIUM)
    CosmicBackground(tint = system.tint) {
        Row(Modifier.fillMaxSize().padding(40.dp)) {
            if (game.coverPath != null) com.eclipse.launcher.core.design.GameCover(game, system,
                Modifier.size(width = 220.dp, height = 290.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(14.dp)))
            else com.eclipse.launcher.core.design.ConsoleCard(system, Modifier.size(220.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp)))
            Spacer(Modifier.width(32.dp))
            Column(Modifier.weight(1f)) {
                Eyebrow(system.name)
                Text(game.title, style = MaterialTheme.typography.displayMedium, color = c.text, maxLines = 2)
                listOfNotNull(game.releaseYear?.toString(), game.genre, game.developer, game.players?.let { "$it players" }).joinToString("  ·  ").ifEmpty { null }?.let {
                    Text(it, style = MaterialTheme.typography.titleMedium, color = c.textDim, modifier = Modifier.padding(top = 6.dp))
                }
                game.description?.let {
                    Text(it, style = MaterialTheme.typography.bodyLarge, color = c.text.copy(alpha = 0.85f), maxLines = 5,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.padding(top = 10.dp))
                }
                Spacer(Modifier.height(16.dp))
                Fact("File", game.fileName)
                Fact("Size", "%.1f MB".format(game.sizeBytes / 1_048_576.0))
                game.region?.let { Fact("Region", it) }
                Fact("Added", df.format(Date(game.addedAt)))
                Fact("Time played", com.eclipse.launcher.core.design.playTimeText(game.playSeconds) ?: "Not tracked yet")
                Fact("Launched from ECLIPSE", if (game.launchCount == 0) "Never" else "${game.launchCount}× · last ${df.format(Date(game.lastPlayedAt ?: 0))}")
                Spacer(Modifier.height(20.dp))
                Eyebrow("Opens with")
                Spacer(Modifier.height(8.dp))
                androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    item { EclipseButton(if (game.emulatorPackage == null) "✓ System default" else "System default", { onEmulator(null) }) }
                    items(emulators.size) { i ->
                        val e = emulators[i]
                        val sel = game.emulatorPackage == e.id
                        EclipseButton((if (sel) "✓ " else "") + e.name, { onEmulator(e.id) })
                    }
                }
                if (emulators.isEmpty()) Text(
                    if (suggestions.isEmpty()) "ECLIPSE doesn't know an Android emulator for this system yet."
                    else "No emulator for this system is installed. Install one of: ${suggestions.joinToString(", ")}.",
                    style = MaterialTheme.typography.bodyMedium, color = c.textDim, modifier = Modifier.padding(top = 8.dp),
                )
                Spacer(Modifier.weight(1f))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    EclipseButton("Play", onPlay, primary = true)
                    EclipseButton(if (game.favorite) "Unfavorite" else "Favorite", { onFavorite(!game.favorite) })
                    EclipseButton("Artwork", onChangeArt)
                    EclipseButton("Hide", onHide)
                    EclipseButton("Back", onBack)
                }
            }
        }
    }
}

@Composable
private fun Fact(label: String, value: String) {
    val c = Eclipse.colors
    Row(Modifier.padding(vertical = 3.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = c.textFaint, modifier = Modifier.width(190.dp))
        Text(value, style = MaterialTheme.typography.bodyMedium, color = c.text)
    }
}
