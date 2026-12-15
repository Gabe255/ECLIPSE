package com.eclipse.launcher.feature.game

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.eclipse.launcher.core.art.CoverArt
import com.eclipse.launcher.core.data.GameEntity
import com.eclipse.launcher.core.design.Eclipse
import com.eclipse.launcher.core.design.HintBar
import com.eclipse.launcher.core.design.Tile
import com.eclipse.launcher.core.input.LocalUiActions
import com.eclipse.launcher.core.input.UiAction
import kotlinx.coroutines.launch
import java.io.File

/**
 * Change a game's cover, background or logo. The big preview on the left shows exactly how the game will look
 * with the picture you're on (background + logo like Home, cover as a library tile); choices sit on the right.
 * Moving over a choice previews it, A uses it. LB/RB switch between Cover, Background and Logo.
 */
@Composable
fun ArtPickerScreen(
    game: GameEntity,
    art: CoverArt,
    hasKey: Boolean,
    onPickImage: ((ByteArray) -> Unit) -> Unit,
    onBack: () -> Unit,
) = ArtPicker(game, hasKey, onPickImage, { k -> art.choices(game, k) }, { k, ch -> art.apply(game, k, ch) },
    { k, b -> art.applyBytes(game, k, b) }, { k -> art.clear(game, k) })

/** The screen itself, with the art service passed in as functions so it can be shown in tests. */
@Composable
internal fun ArtPicker(
    game: GameEntity,
    hasKey: Boolean,
    onPickImage: ((ByteArray) -> Unit) -> Unit,
    load: suspend (CoverArt.Kind) -> Result<List<CoverArt.Choice>>,
    apply: suspend (CoverArt.Kind, CoverArt.Choice) -> Result<Unit>,
    applyBytes: suspend (CoverArt.Kind, ByteArray) -> Result<Unit>,
    clear: suspend (CoverArt.Kind) -> Unit,
) {
    val c = Eclipse.colors
    val kinds = CoverArt.Kind.entries
    var tab by remember { mutableStateOf(0) }
    val kind = kinds[tab]
    var choices by remember(tab) { mutableStateOf<List<CoverArt.Choice>?>(null) }
    var message by remember(tab) { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var preview by remember(tab) { mutableStateOf<String?>(null) }
    var applied by remember(tab) { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(tab) {
        load(kind).onSuccess { choices = it }.onFailure { choices = emptyList(); message = it.message ?: "Couldn't reach the art servers." }
    }
    val ui = LocalUiActions.current
    LaunchedEffect(ui) {
        ui.collect {
            when (it) {
                UiAction.PAGE_LEFT -> tab = (tab + kinds.size - 1) % kinds.size
                UiAction.PAGE_RIGHT -> tab = (tab + 1) % kinds.size
                else -> {}
            }
        }
    }
    fun done(r: Result<Unit>, what: String) { busy = false; r.onSuccess { message = "${kind.label} saved."; applied = what }.onFailure { message = it.message ?: "That didn't work." } }
    val current = when (kind) { CoverArt.Kind.COVER -> game.coverPath; CoverArt.Kind.HERO -> game.heroPath; CoverArt.Kind.LOGO -> game.logoPath }
    val list = choices.orEmpty()
    val first = remember { FocusRequester() }
    LaunchedEffect(tab, choices != null) { runCatching { first.requestFocus() } }

    Column(Modifier.fillMaxSize().background(c.space)) {
        // Header: title on the left, Cover / Background / Logo switch on the right
        Row(Modifier.fillMaxWidth().padding(start = 36.dp, end = 36.dp, top = 22.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("CHANGE ARTWORK", style = MaterialTheme.typography.labelMedium, color = c.textDim)
                Text(game.title, style = MaterialTheme.typography.headlineSmall, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Row(Modifier.clip(RoundedCornerShape(50)).background(c.surface).padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                Key("LB")
                for ((i, k) in kinds.withIndex()) {
                    val on = i == tab
                    Text(k.label, style = MaterialTheme.typography.labelLarge, color = if (on) c.space else c.textDim,
                        modifier = Modifier.padding(horizontal = 2.dp).clip(RoundedCornerShape(50)).background(if (on) c.text else Color.Transparent)
                            .padding(horizontal = 16.dp, vertical = 8.dp))
                }
                Key("RB")
            }
        }

        Row(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 36.dp), horizontalArrangement = Arrangement.spacedBy(28.dp)) {
            // Left: the preview, big
            Preview(game, kind, preview, Modifier.weight(0.52f).fillMaxHeight())

            // Right: actions, status and the choices
            Column(Modifier.weight(0.48f).fillMaxHeight()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Pill("From device", Modifier.focusRequester(first)) {
                        onPickImage { bytes -> busy = true; scope.launch { done(applyBytes(kind, bytes), "device") } }
                    }
                    if (current != null) Pill("Remove") { scope.launch { clear(kind); message = "${kind.label} removed."; applied = null } }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    when {
                        busy -> "Saving…"
                        message != null -> message!!
                        choices == null -> "Looking for pictures…"
                        list.isEmpty() && !hasKey -> "No pictures found. A free SteamGridDB key (Settings → Art & data) adds many more."
                        list.isEmpty() -> "No pictures found. You can still use one from the device."
                        else -> "${list.size} pictures · move to preview, A to use"
                    },
                    style = MaterialTheme.typography.bodyMedium, color = c.textDim, maxLines = 2,
                )
                Spacer(Modifier.height(10.dp))
                val cols = when (kind) { CoverArt.Kind.COVER -> 4; else -> 2 }
                val ratio = when (kind) { CoverArt.Kind.COVER -> 0.7f; CoverArt.Kind.HERO -> 16f / 9f; CoverArt.Kind.LOGO -> 2.2f }
                LazyVerticalGrid(
                    GridCells.Fixed(cols), Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 16.dp, start = 4.dp, end = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (choices == null) items(cols * 2) { Box(Modifier.aspectRatio(ratio).clip(RoundedCornerShape(10.dp)).background(c.surface)) }
                    items(list, key = { it.full }) { ch ->
                        Tile({ busy = true; scope.launch { done(apply(kind, ch), ch.full) } },
                            Modifier.aspectRatio(ratio).onFocusChanged { if (it.isFocused) preview = ch.thumb }, radius = 10.dp) {
                            Box(Modifier.fillMaxSize().background(if (kind == CoverArt.Kind.LOGO) Color(0xFF1C1F2A) else c.surface)) {
                                AsyncImage(ch.thumb, null, contentScale = if (kind == CoverArt.Kind.LOGO) ContentScale.Fit else ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize().padding(if (kind == CoverArt.Kind.LOGO) 10.dp else 0.dp))
                                Text(if (ch.source.startsWith("SteamGrid")) "SGDB" else ch.source, style = MaterialTheme.typography.labelSmall, color = Color.White, maxLines = 1,
                                    modifier = Modifier.align(Alignment.TopStart).padding(5.dp).clip(RoundedCornerShape(6.dp))
                                        .background(Color.Black.copy(alpha = 0.6f)).padding(horizontal = 6.dp, vertical = 1.dp))
                                if (applied == ch.full) Box(Modifier.align(Alignment.TopEnd).padding(5.dp).size(22.dp).clip(CircleShape).background(c.accent), contentAlignment = Alignment.Center) {
                                    Text("✓", style = MaterialTheme.typography.labelMedium, color = Color.White)
                                }
                            }
                        }
                    }
                }
            }
        }
        HintBar(left = listOf("A" to "Use", "B" to "Back"))
    }
}

@Composable
private fun Key(label: String) {
    val c = Eclipse.colors
    Text(label, style = MaterialTheme.typography.labelSmall, color = c.textDim,
        modifier = Modifier.padding(horizontal = 8.dp).border(1.dp, c.textFaint, RoundedCornerShape(5.dp)).padding(horizontal = 5.dp, vertical = 1.dp))
}

@Composable
private fun Pill(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = Eclipse.colors
    Tile(onClick, modifier.padding(end = 10.dp).height(40.dp), radius = 20.dp, gap = 2.dp, lift = 1f) { f ->
        Text(label, style = MaterialTheme.typography.labelLarge, color = if (f) c.space else c.text,
            modifier = Modifier.background(if (f) c.text else c.surfaceHigh).padding(horizontal = 18.dp, vertical = 10.dp))
    }
}

/**
 * How the game will look with the picture you're on: the background with the logo on top (like Home and the
 * game page), and the cover as a library tile. Pictures not being changed stay as they are now.
 */
@Composable
private fun Preview(game: GameEntity, kind: CoverArt.Kind, candidate: String?, modifier: Modifier) {
    val c = Eclipse.colors
    fun pick(k: CoverArt.Kind, now: String?): Any? = if (kind == k && candidate != null) candidate else now?.let { File(it) }
    val hero = pick(CoverArt.Kind.HERO, game.heroPath)
    val cover = pick(CoverArt.Kind.COVER, game.coverPath)
    val logo = pick(CoverArt.Kind.LOGO, game.logoPath)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(16.dp)).background(c.surface)
            .border(if (kind != CoverArt.Kind.COVER) 2.dp else 0.dp, if (kind != CoverArt.Kind.COVER) c.accent.copy(alpha = 0.7f) else Color.Transparent, RoundedCornerShape(16.dp))) {
            Crossfade(hero ?: cover, animationSpec = tween(160), label = "pv") { m ->
                if (m != null) AsyncImage(m, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            }
            val empty = hero == null && cover == null
            if (empty) Box(Modifier.fillMaxSize().background(Color(0xFF1C1F2A)))
            else Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.8f))))
            if (empty) Text("No background yet", style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.5f), modifier = Modifier.align(Alignment.Center))
            Box(Modifier.align(Alignment.BottomStart).padding(16.dp)) {
                Crossfade(logo, animationSpec = tween(160), label = "pl") { l ->
                    if (l != null) AsyncImage(l, game.title, contentScale = ContentScale.Fit, alignment = Alignment.BottomStart, modifier = Modifier.height(60.dp).width(220.dp))
                    else Text(game.title, style = MaterialTheme.typography.titleLarge, color = Color.White, maxLines = 2)
                }
            }
            Text(if (candidate == null) "NOW" else "PREVIEW", style = MaterialTheme.typography.labelSmall, color = Color.White,
                modifier = Modifier.align(Alignment.TopStart).padding(10.dp).clip(RoundedCornerShape(6.dp)).background(Color.Black.copy(alpha = 0.55f)).padding(horizontal = 8.dp, vertical = 2.dp))
        }
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.width(92.dp).aspectRatio(0.7f).clip(RoundedCornerShape(10.dp)).background(c.surfaceHigh)
                .border(if (kind == CoverArt.Kind.COVER) 2.dp else 0.dp, if (kind == CoverArt.Kind.COVER) c.accent.copy(alpha = 0.7f) else Color.Transparent, RoundedCornerShape(10.dp))) {
                Crossfade(cover, animationSpec = tween(160), label = "pc") { m ->
                    if (m != null) AsyncImage(m, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    else Text(game.title, style = MaterialTheme.typography.labelLarge, color = c.textDim, modifier = Modifier.padding(8.dp))
                }
            }
            Column(Modifier.padding(bottom = 4.dp)) {
                Text("Library tile", style = MaterialTheme.typography.labelLarge, color = c.text)
                Text("The outlined picture is the one you're changing.", style = MaterialTheme.typography.bodySmall, color = c.textDim)
            }
        }
    }
}
