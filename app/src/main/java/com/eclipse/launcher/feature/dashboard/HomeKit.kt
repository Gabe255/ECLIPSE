package com.eclipse.launcher.feature.dashboard

import androidx.compose.material.icons.rounded.List
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.eclipse.launcher.core.data.GameEntity
import com.eclipse.launcher.core.design.Eclipse
import com.eclipse.launcher.core.design.placeholderColor
import com.eclipse.launcher.core.library.SystemCatalog
import java.io.File

/** Shared pieces for the home-screen styles. Every style uses the same data and actions; only the look differs. */

/** One thing on a home row: a game, a system, or an ECLIPSE shortcut. */
sealed interface HomeItem {
    val key: String
    val label: String
    data class Game(val game: GameEntity) : HomeItem { override val key = "g:" + game.uri; override val label = game.title }
    data class System(val tile: SystemTile) : HomeItem { override val key = "s:" + tile.system.id; override val label = tile.system.name }
    data class Shortcut(override val key: String, override val label: String, val icon: ImageVector, val color: Color, val run: () -> Unit) : HomeItem
}

fun HomeItem.open(actions: DashboardActions) = when (this) {
    is HomeItem.Game -> actions.launchGame(game.uri)
    is HomeItem.System -> actions.openSystem(tile.system.id)
    is HomeItem.Shortcut -> run()
}

/** ECLIPSE's own shortcuts (never another company's store or service). */
fun shortcuts(actions: DashboardActions, c: com.eclipse.launcher.core.design.EclipseColors): List<HomeItem.Shortcut> {
    val i = androidx.compose.material.icons.Icons.Rounded
    return listOf(
        HomeItem.Shortcut("lib", "My games & apps", i.List, Color(0xFF2F7D5B), actions::openLibrary),
        HomeItem.Shortcut("search", "Search", i.Search, Color(0xFF3F64C8), actions::openSearch),
        HomeItem.Shortcut("watch", "Watch", i.Star, Color(0xFFB8455A), actions::openEntertainment),
        HomeItem.Shortcut("stream", "Stream", i.PlayArrow, Color(0xFF7A4CC9), actions::openStream),
        HomeItem.Shortcut("themes", "Theme Studio", i.Edit, Color(0xFFC9813A), actions::openThemeStudio),
        HomeItem.Shortcut("settings", "Settings", i.Settings, Color(0xFF5B6274), actions::openSettings),
    )
}

/** The focused game's screenshot (or blurred cover, or a colour wash) filling the screen behind a home style. */
@Composable
fun GameBackdrop(game: GameEntity?, modifier: Modifier = Modifier, scrim: Brush? = null) {
    val motion = Eclipse.motion
    AnimatedContent(game?.uri, transitionSpec = { fadeIn(tween(motion.ms(350))) togetherWith fadeOut(tween(motion.ms(250))) }, label = "bd", modifier = modifier) { _ ->
        Box(Modifier.fillMaxSize()) {
            when {
                game?.heroPath != null -> AsyncImage(File(game.heroPath), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                game?.coverPath != null -> AsyncImage(File(game.coverPath), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().blur(30.dp))
                game != null -> {
                    val col = placeholderColor(SystemCatalog.byId(game.systemId)?.tint ?: Color(0xFF3A3F55), game.titleKey)
                    Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF07060F), col.copy(alpha = 0.8f), Color(0xFF07060F)))))
                }
                else -> Box(Modifier.fillMaxSize().background(Eclipse.colors.space))
            }
            scrim?.let { Box(Modifier.fillMaxSize().background(it)) }
        }
    }
}


/** The game's SteamGridDB logo when it has one, else its name as text: how consoles show a title over art. */
@Composable
fun GameTitle(game: GameEntity?, text: String, style: androidx.compose.ui.text.TextStyle, color: Color, maxLines: Int = 2, logoHeight: androidx.compose.ui.unit.Dp = 96.dp) {
    val logo = game?.logoPath
    if (logo != null && File(logo).exists())
        AsyncImage(File(logo), text, contentScale = ContentScale.Fit, alignment = androidx.compose.ui.Alignment.CenterStart,
            modifier = Modifier.height(logoHeight).widthIn(max = 420.dp).padding(vertical = 4.dp))
    else androidx.compose.material3.Text(text, style = style, color = color, maxLines = maxLines, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
}


/** Built-in wallpapers: drawn, not downloaded, so they cost nothing and work offline. */
object Wallpapers {
    data class Wall(val id: String, val label: String, val colors: List<Color>)
    val builtIn = listOf(
        Wall("eclipse", "Eclipse", listOf(Color(0xFF05040B), Color(0xFF1B1440), Color(0xFF3A2470))),
        Wall("midnight", "Midnight", listOf(Color(0xFF02040A), Color(0xFF0B1A33), Color(0xFF13325C))),
        Wall("aurora", "Aurora", listOf(Color(0xFF031014), Color(0xFF0C3B3A), Color(0xFF1F6F5C))),
        Wall("dusk", "Dusk", listOf(Color(0xFF120612), Color(0xFF4A1A3A), Color(0xFFB0563F))),
        Wall("ocean", "Ocean", listOf(Color(0xFF020A14), Color(0xFF0A2E52), Color(0xFF1B6FA8))),
        Wall("graphite", "Graphite", listOf(Color(0xFF0B0B0D), Color(0xFF1C1D22), Color(0xFF34363E))),
    )
    fun file(context: android.content.Context) = File(context.filesDir, "wallpaper.img")
}

/** Draws the chosen wallpaper. Returns false for "art" so the caller shows game art instead. */
@Composable
fun WallpaperLayer(id: String, modifier: Modifier = Modifier): Boolean {
    if (id == "custom") {
        val f = Wallpapers.file(androidx.compose.ui.platform.LocalContext.current)
        if (f.exists()) {
            AsyncImage(coil.request.ImageRequest.Builder(androidx.compose.ui.platform.LocalContext.current).data(f).memoryCacheKey("wall-${f.lastModified()}").diskCacheKey("wall-${f.lastModified()}").build(),
                null, contentScale = ContentScale.Crop, modifier = modifier.fillMaxSize())
            Box(modifier.fillMaxSize().background(Brush.verticalGradient(0.4f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.7f))))
            return true
        }
        return false
    }
    val w = Wallpapers.builtIn.firstOrNull { it.id == id } ?: return false
    Box(modifier.fillMaxSize().background(Brush.verticalGradient(w.colors.reversed())))
    Box(modifier.fillMaxSize().background(Brush.radialGradient(listOf(w.colors.last().copy(alpha = 0.45f), Color.Transparent), radius = 1400f)))
    return true
}


/**
 * A system's picture: its own art (pack or the user's) when set, else the cover of a game from it, else its
 * colour with its name. Used by every home style so systems look the same everywhere.
 */
@Composable
fun SystemArtImage(tile: SystemTile, modifier: Modifier = Modifier, showName: Boolean = true, nameSize: androidx.compose.ui.unit.TextUnit = 16.sp) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    Box(modifier.background(Brush.verticalGradient(listOf(tile.system.tint, androidx.compose.ui.graphics.lerp(tile.system.tint, Color.Black, 0.35f))))) {
        val own = tile.art
        val cover = tile.face?.coverPath ?: tile.face?.heroPath
        when {
            own != null -> AsyncImage(coil.request.ImageRequest.Builder(ctx).data(File(own)).memoryCacheKey("sys-${tile.system.id}-${tile.artVersion}").diskCacheKey("sys-${tile.system.id}-${tile.artVersion}").crossfade(true).build(),
                tile.system.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            cover != null -> {
                AsyncImage(File(cover), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.85f))))
            }
        }
        // Pack art already shows the system's name; everything else gets it written on
        if (showName && own == null) androidx.compose.material3.Text(tile.system.name, style = com.eclipse.launcher.core.design.CardTitle.copy(fontSize = nameSize, lineHeight = nameSize * 1.05f),
            color = Color.White, maxLines = 3, modifier = Modifier.align(androidx.compose.ui.Alignment.BottomStart).padding(10.dp))
    }
}

/** Full-screen background for a focused system: its own art if set, else its game art. */
@Composable
fun SystemBackdrop(tile: SystemTile?, modifier: Modifier = Modifier): Boolean {
    val own = tile?.art ?: return false
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val inMs = Eclipse.motion.ms(350); val outMs = Eclipse.motion.ms(250)
    AnimatedContent(own to tile.artVersion, transitionSpec = { fadeIn(tween(inMs)) togetherWith fadeOut(tween(outMs)) }, label = "sysbd", modifier = modifier) { (path, v) ->
        AsyncImage(coil.request.ImageRequest.Builder(ctx).data(File(path)).memoryCacheKey("sys-${tile.system.id}-$v").diskCacheKey("sys-${tile.system.id}-$v").build(),
            null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
    }
    return true
}
