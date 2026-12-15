package com.eclipse.launcher.feature.game

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.eclipse.launcher.EclipseApp
import com.eclipse.launcher.core.achievements.GameProgress
import com.eclipse.launcher.core.data.GameEntity
import com.eclipse.launcher.core.design.Eclipse
import com.eclipse.launcher.core.design.EclipseButton
import com.eclipse.launcher.core.design.Eyebrow
import com.eclipse.launcher.core.input.LocalUiActions
import com.eclipse.launcher.core.input.UiAction
import com.eclipse.launcher.core.launch.InstalledEmulator
import com.eclipse.launcher.core.library.GameSystem
import kotlinx.coroutines.launch
import java.io.File
import java.text.DateFormat
import java.util.Date

private val TABS = listOf("Info", "Achievements", "Activity")

/**
 * Game info, Cocoon-style: the game's own art fills the screen, with Info, Achievements and Activity
 * tabs (LB / RB or tap). Only real data: scraped info, RetroAchievements when signed in, and play time
 * ECLIPSE measured itself.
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
    // Play has the controller's focus as soon as the page opens
    val playFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(game.uri) { kotlinx.coroutines.delay(60); runCatching { playFocus.requestFocus() } }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val ui = LocalUiActions.current
    LaunchedEffect(ui) {
        ui.collect {
            when (it) {
                UiAction.PAGE_LEFT -> tab = (tab + TABS.size - 1) % TABS.size
                UiAction.PAGE_RIGHT -> tab = (tab + 1) % TABS.size
                UiAction.FAVORITE -> onFavorite(!game.favorite)
                else -> {}
            }
        }
    }
    val art = game.heroPath ?: game.coverPath
    Box(Modifier.fillMaxSize().background(c.space)) {
        if (art != null) AsyncImage(File(art), null, contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().blur(if (game.heroPath != null) 0.dp else 28.dp).alpha(0.55f))
        else com.eclipse.launcher.core.design.ConsoleCard(system, Modifier.fillMaxSize().alpha(0.35f))
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(c.space.copy(alpha = 0.55f), c.space.copy(alpha = 0.92f)))))
        Row(Modifier.fillMaxSize().padding(horizontal = 40.dp, vertical = 28.dp)) {
            Column(Modifier.width(230.dp).fillMaxHeight(), verticalArrangement = Arrangement.Center) {
                Box {
                    if (game.coverPath != null || game.uri.startsWith("app:")) com.eclipse.launcher.core.design.GameCover(game, system,
                        Modifier.size(width = 220.dp, height = 290.dp).clip(RoundedCornerShape(14.dp)))
                    else com.eclipse.launcher.core.design.ConsoleCard(system, Modifier.size(220.dp).clip(RoundedCornerShape(16.dp)))
                }
                Spacer(Modifier.height(16.dp))
                EclipseButton("▶  Play", onPlay, Modifier.width(220.dp).focusRequester(playFocus), primary = true)
            }
            Spacer(Modifier.width(36.dp))
            Column(Modifier.weight(1f).fillMaxHeight()) {
                Eyebrow(system.name)
                if (game.logoPath != null) AsyncImage(File(game.logoPath), game.title, contentScale = ContentScale.Fit,
                    alignment = Alignment.CenterStart, modifier = Modifier.height(70.dp).fillMaxWidth(0.6f))
                else Text(game.title, style = MaterialTheme.typography.displaySmall, color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("LB", style = MaterialTheme.typography.labelMedium, color = c.textFaint)
                    TABS.forEachIndexed { i, t -> TabPill(t, i == tab) { tab = i } }
                    Text("RB", style = MaterialTheme.typography.labelMedium, color = c.textFaint)
                }
                Spacer(Modifier.height(14.dp))
                AnimatedContent(tab, transitionSpec = { fadeIn(androidx.compose.animation.core.tween(140)) togetherWith fadeOut(androidx.compose.animation.core.tween(100)) },
                    modifier = Modifier.weight(1f), label = "tab") { t ->
                    when (t) {
                        0 -> InfoTab(game, emulators, suggestions, onEmulator, onFavorite, onChangeArt, onHide, onBack)
                        1 -> AchievementsTab(game, system)
                        else -> ActivityTab(game)
                    }
                }
            }
        }
    }
}

@Composable
private fun TabPill(text: String, selected: Boolean, onClick: () -> Unit) {
    val c = Eclipse.colors
    com.eclipse.launcher.core.design.FocusCard(onClick = onClick, shape = RoundedCornerShape(50)) {
        Text(text, style = MaterialTheme.typography.titleSmall, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) Color.Black else c.text,
            modifier = Modifier.background(if (selected) Color.White else Color.White.copy(alpha = 0.08f), RoundedCornerShape(50)).padding(horizontal = 16.dp, vertical = 7.dp))
    }
}

@Composable
private fun InfoTab(game: GameEntity, emulators: List<InstalledEmulator>, suggestions: List<String>, onEmulator: (String?) -> Unit,
                    onFavorite: (Boolean) -> Unit, onChangeArt: () -> Unit, onHide: () -> Unit, onBack: () -> Unit) {
    val c = Eclipse.colors
    LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        item {
            listOfNotNull(game.releaseYear?.toString(), game.genre, game.developer, game.players?.let { "$it players" }).joinToString("  ·  ").ifEmpty { null }?.let {
                Text(it, style = MaterialTheme.typography.titleMedium, color = c.textDim)
            }
            Text(game.description ?: "No description yet. Scrape this game with ScreenScraper to get one.",
                style = MaterialTheme.typography.bodyLarge, color = c.text.copy(alpha = if (game.description != null) 0.88f else 0.5f),
                modifier = Modifier.padding(top = 8.dp, bottom = 12.dp))
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                EclipseButton(if (game.favorite) "★ Favorite" else "☆ Favorite", { onFavorite(!game.favorite) })
                EclipseButton("Artwork", onChangeArt)
                EclipseButton("Hide", onHide)
                EclipseButton("Back", onBack)
            }
            Spacer(Modifier.height(14.dp))
            Eyebrow("Opens with")
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                item { EclipseButton(if (game.emulatorPackage == null) "✓ System default" else "System default", { onEmulator(null) }) }
                items(emulators) { e -> EclipseButton((if (game.emulatorPackage == e.id) "✓ " else "") + e.name, { onEmulator(e.id) }) }
            }
            if (emulators.isEmpty()) Text(
                if (suggestions.isEmpty()) "ECLIPSE doesn't know an Android emulator for this system yet."
                else "No emulator for this system is installed. Install one of: ${suggestions.joinToString(", ")}.",
                style = MaterialTheme.typography.bodyMedium, color = c.textDim, modifier = Modifier.padding(top = 6.dp))
            Spacer(Modifier.height(12.dp))
            Fact("File", game.fileName)
            Fact("Size", "%.1f MB".format(game.sizeBytes / 1_048_576.0))
            game.region?.let { Fact("Region", it) }
        }
    }
}

@Composable
private fun ActivityTab(game: GameEntity) {
    val c = Eclipse.colors
    val df = DateFormat.getDateInstance(DateFormat.MEDIUM)
    Column {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Stat("Time played", com.eclipse.launcher.core.design.playTimeText(game.playSeconds) ?: "—")
            Stat("Times opened", game.launchCount.toString())
            Stat("Last played", game.lastPlayedAt?.let { df.format(Date(it)) } ?: "Never")
        }
        Spacer(Modifier.height(16.dp))
        Fact("Added to ECLIPSE", df.format(Date(game.addedAt)))
        if (game.launchCount > 0) Fact("Average session", com.eclipse.launcher.core.design.playTimeText(game.playSeconds / game.launchCount) ?: "under a minute")
        Text("Play time counts from when ECLIPSE opens a game until you come back to ECLIPSE.", style = MaterialTheme.typography.bodyMedium,
            color = c.textFaint, modifier = Modifier.padding(top = 12.dp))
    }
}

@Composable
private fun Stat(label: String, value: String) {
    val c = Eclipse.colors
    Column(Modifier.clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.07f)).padding(horizontal = 18.dp, vertical = 12.dp)) {
        Text(value, style = MaterialTheme.typography.headlineSmall, color = c.text)
        Text(label, style = MaterialTheme.typography.labelMedium, color = c.textDim)
    }
}

@Composable
private fun AchievementsTab(game: GameEntity, system: GameSystem) {
    val c = Eclipse.colors
    val ra = (LocalContext.current.applicationContext as EclipseApp).achievements
    val scope = rememberCoroutineScope()
    var reload by remember { mutableIntStateOf(0) }
    var state by remember(game.uri) { mutableStateOf<Result<GameProgress?>?>(null) }
    var picking by remember { mutableStateOf<List<Pair<Int, String>>?>(null) }
    val crowned by ra.crowned.collectAsState()
    LaunchedEffect(game.uri, reload) { state = null; state = ra.progress(game) }
    val supported = system.id in com.eclipse.launcher.core.achievements.RetroAchievements.CONSOLES
    Column {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            val manual = ra.isManual(game.uri)
            EclipseButton(if (manual) "♛ Completed" else "Mark as completed", { ra.markCompleted(game.uri, !manual) })
            if (supported && ra.signedIn) {
                EclipseButton("Pick RA game", { scope.launch { picking = ra.candidates(game) } })
                EclipseButton("Refresh", { reload++ })
            }
            if (game.uri in crowned) Text("♛", color = Color(0xFFFFD24A), style = MaterialTheme.typography.headlineMedium)
        }
        Spacer(Modifier.height(12.dp))
        picking?.let { list ->
            Text(if (list.isEmpty()) "No RetroAchievements games found for this system." else "Which RetroAchievements game is this?",
                style = MaterialTheme.typography.bodyLarge, color = c.text)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                items(list) { (id, title) -> EclipseButton(title, { ra.setOverride(game.uri, id); picking = null; reload++ }) }
                item { EclipseButton("No achievements", { ra.setOverride(game.uri, 0); picking = null; reload++ }) }
                item { EclipseButton("Automatic", { ra.setOverride(game.uri, null); picking = null; reload++ }) }
            }
        }
        when {
            !supported -> Note("RetroAchievements doesn't support ${system.name}. You can still mark the game as completed to give it a crown.")
            !ra.signedIn -> Note("Sign in to RetroAchievements in Settings → Integrations to see this game's achievements. It's free.")
            state == null -> Note("Checking RetroAchievements…")
            state!!.isFailure -> Note("Couldn't reach RetroAchievements: ${state!!.exceptionOrNull()?.message ?: "no connection"}.")
            state!!.getOrNull() == null -> Note("No RetroAchievements set matched this game. Use Pick RA game if you know it has one.")
            else -> Progress(state!!.getOrNull()!!)
        }
    }
}

@Composable
private fun Progress(p: GameProgress) {
    val c = Eclipse.colors
    Column {
        Text("${p.raTitle} · ${p.earned} of ${p.total} earned" + if (p.mastered) " · Mastered" else "", style = MaterialTheme.typography.titleMedium, color = c.text)
        Box(Modifier.padding(vertical = 8.dp).fillMaxWidth(0.7f).height(8.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.12f))) {
            Box(Modifier.fillMaxWidth(if (p.total == 0) 0f else p.earned / p.total.toFloat()).fillMaxHeight().background(if (p.mastered) Color(0xFFFFD24A) else c.accent))
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(p.achievements, key = { it.id }) { a ->
                Row(Modifier.clip(RoundedCornerShape(10.dp)).background(Color.White.copy(alpha = if (a.earned) 0.09f else 0.04f)).padding(8.dp).fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically) {
                    AsyncImage(a.badgeUrl, null, modifier = Modifier.size(44.dp).clip(RoundedCornerShape(6.dp)))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(a.title, style = MaterialTheme.typography.titleSmall, color = if (a.earned) c.text else c.textDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(a.description, style = MaterialTheme.typography.bodySmall, color = c.textDim, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    Text("${a.points} pts" + if (a.hardcore) " · HC" else "", style = MaterialTheme.typography.labelMedium, color = c.textFaint)
                }
            }
        }
    }
}

@Composable
private fun Note(text: String) = Text(text, style = MaterialTheme.typography.bodyLarge, color = Eclipse.colors.textDim)

@Composable
private fun Fact(label: String, value: String) {
    val c = Eclipse.colors
    Row(Modifier.padding(vertical = 3.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = c.textFaint, modifier = Modifier.width(190.dp))
        Text(value, style = MaterialTheme.typography.bodyMedium, color = c.text)
    }
}
