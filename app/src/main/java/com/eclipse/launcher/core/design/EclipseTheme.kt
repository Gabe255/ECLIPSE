package com.eclipse.launcher.core.design

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

enum class ThemeMode { SYSTEM, DARK, LIGHT }

/** Accent choices offered in Theme Studio. Red is deliberately not a brand accent. */
enum class Accent(val label: String, val color: Color) {
    NEBULA("Nebula", Color(0xFF8B7CFF)),
    AURORA("Aurora", Color(0xFF5CC8FF)),
    COMET("Comet", Color(0xFF7CF2D6)),
    SOLAR("Solar", Color(0xFFFFC86B)),
    STARDUST("Stardust", Color(0xFFE6A8FF)),
    ICE("Ice", Color(0xFFBFD4FF)),
}

/**
 * ECLIPSE design tokens. Every screen reads colours from here, so switching light/dark/accent
 * updates the whole app instead of individual screens.
 */
@Immutable
data class EclipseColors(
    val isDark: Boolean,
    val void: Color,          // deepest background
    val space: Color,         // main background
    val nebulaA: Color,       // background glow 1
    val nebulaB: Color,       // background glow 2
    val surface: Color,       // cards, panels
    val surfaceHigh: Color,   // focused/raised cards
    val stroke: Color,        // hairline borders
    val text: Color,
    val textDim: Color,
    val textFaint: Color,
    val accent: Color,
    val accentSoft: Color,
    val onAccent: Color,
    val star: Color,
    val success: Color,
    val warning: Color,
)

fun eclipseColors(dark: Boolean, accent: Color): EclipseColors = if (dark) EclipseColors(
    isDark = true,
    void = Color(0xFF07060F),
    space = Color(0xFF0C0A1C),
    nebulaA = lerp(Color(0xFF2A1B5C), accent, 0.25f),
    nebulaB = Color(0xFF0E2A4A),
    surface = Color(0xFF15132A),
    surfaceHigh = Color(0xFF221F40),
    stroke = Color(0x22FFFFFF),
    text = Color(0xFFF2F0FF),
    textDim = Color(0xFFB4AFD6),
    textFaint = Color(0xFF6E6993),
    accent = accent,
    accentSoft = accent.copy(alpha = 0.18f),
    onAccent = Color(0xFF0B0A1A),
    star = Color(0xFFFFFFFF),
    success = Color(0xFF7CF2B0),
    warning = Color(0xFFFFC86B),
) else EclipseColors(
    isDark = false,
    void = Color(0xFFE9E7F7),
    space = Color(0xFFF5F4FC),
    nebulaA = lerp(Color(0xFFD9D2FF), accent, 0.2f),
    nebulaB = Color(0xFFCFE6FF),
    surface = Color(0xFFFFFFFF),
    surfaceHigh = Color(0xFFEDEBFA),
    stroke = Color(0x1F1A1640),
    text = Color(0xFF16132E),
    textDim = Color(0xFF4F4A73),
    textFaint = Color(0xFF8C88AA),
    accent = lerp(accent, Color(0xFF2A1B70), 0.35f),
    accentSoft = accent.copy(alpha = 0.16f),
    onAccent = Color(0xFFFFFFFF),
    star = Color(0xFF8B7CFF),
    success = Color(0xFF1E9E63),
    warning = Color(0xFFB7791F),
)

@Immutable
data class EclipseMotion(val reduced: Boolean) {
    /** Scales animation durations; 0 means effectively instant. */
    fun ms(normal: Int): Int = if (reduced) 0 else normal
}

val LocalEclipseColors = staticCompositionLocalOf { eclipseColors(true, Accent.NEBULA.color) }
val LocalEclipseMotion = staticCompositionLocalOf { EclipseMotion(false) }

object Eclipse {
    val colors: EclipseColors @Composable get() = LocalEclipseColors.current
    val motion: EclipseMotion @Composable get() = LocalEclipseMotion.current
}

@Composable
fun EclipseTheme(
    mode: ThemeMode = ThemeMode.SYSTEM,
    accent: Color = Accent.NEBULA.color,
    reducedMotion: Boolean = false,
    content: @Composable () -> Unit,
) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }
    val c = eclipseColors(dark, accent)
    val material = if (dark) darkColorScheme(
        primary = c.accent, onPrimary = c.onAccent, background = c.space, onBackground = c.text,
        surface = c.surface, onSurface = c.text, surfaceVariant = c.surfaceHigh, onSurfaceVariant = c.textDim,
        outline = c.stroke,
    ) else lightColorScheme(
        primary = c.accent, onPrimary = c.onAccent, background = c.space, onBackground = c.text,
        surface = c.surface, onSurface = c.text, surfaceVariant = c.surfaceHigh, onSurfaceVariant = c.textDim,
        outline = c.stroke,
    )
    CompositionLocalProvider(
        LocalEclipseColors provides c,
        LocalEclipseMotion provides EclipseMotion(reducedMotion),
    ) {
        MaterialTheme(colorScheme = material, typography = EclipseType, content = content)
    }
}
