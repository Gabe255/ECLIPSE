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
import androidx.compose.ui.unit.dp
import com.eclipse.launcher.core.data.GameEntity
import com.eclipse.launcher.core.design.CosmicBackground
import com.eclipse.launcher.core.design.Eclipse
import com.eclipse.launcher.core.design.EclipseButton
import com.eclipse.launcher.core.design.Eyebrow
import com.eclipse.launcher.core.design.SystemPlanet
import com.eclipse.launcher.core.launch.EmulatorProfile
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
    emulators: List<EmulatorProfile>,
    onPlay: () -> Unit,
    onFavorite: (Boolean) -> Unit,
    onEmulator: (String?) -> Unit,
    onBack: () -> Unit,
) {
    val c = Eclipse.colors
    val df = DateFormat.getDateInstance(DateFormat.MEDIUM)
    CosmicBackground(tint = system.tint) {
        Row(Modifier.fillMaxSize().padding(40.dp)) {
            SystemPlanet(system, Modifier.size(220.dp))
            Spacer(Modifier.width(32.dp))
            Column(Modifier.weight(1f)) {
                Eyebrow(system.name)
                Text(game.title, style = MaterialTheme.typography.displayMedium, color = c.text, maxLines = 2)
                Spacer(Modifier.height(16.dp))
                Fact("File", game.fileName)
                Fact("Size", "%.1f MB".format(game.sizeBytes / 1_048_576.0))
                game.region?.let { Fact("Region", it) }
                Fact("Added", df.format(Date(game.addedAt)))
                Fact("Launched from ECLIPSE", if (game.launchCount == 0) "Never" else "${game.launchCount}× · last ${df.format(Date(game.lastPlayedAt ?: 0))}")
                Spacer(Modifier.height(20.dp))
                Eyebrow("Opens with")
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    EclipseButton(if (game.emulatorPackage == null) "• Ask every time" else "Ask every time", { onEmulator(null) })
                    for (e in emulators) {
                        val sel = game.emulatorPackage == e.packageName
                        EclipseButton((if (sel) "• " else "") + e.label + if (e.verified) "" else " (untested)", { onEmulator(e.packageName) })
                    }
                }
                if (emulators.isEmpty()) Text(
                    "No known emulator for this system is installed. Android's app chooser will list anything that can open the file.",
                    style = MaterialTheme.typography.bodyMedium, color = c.textDim, modifier = Modifier.padding(top = 8.dp),
                )
                Spacer(Modifier.weight(1f))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    EclipseButton("Play", onPlay, primary = true)
                    EclipseButton(if (game.favorite) "Unfavorite" else "Favorite", { onFavorite(!game.favorite) })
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
