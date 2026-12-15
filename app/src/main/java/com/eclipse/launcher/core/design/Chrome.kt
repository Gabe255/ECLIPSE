package com.eclipse.launcher.core.design

import androidx.compose.ui.focus.FocusRequester
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.text.format.DateFormat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.ui.composed
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import java.util.Date

/**
 * The one focus treatment for tiles: an outline ring with a small gap plus a slight lift.
 * Size the [modifier] for the outer box; the content sits [gap] inside it so the ring never shifts layout.
 */
@Composable
fun Tile(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    radius: Dp = 16.dp,
    gap: Dp = 4.dp,
    lift: Float = 1.03f,
    onFocused: (() -> Unit)? = null,
    ring: Color? = null,
    ringWidth: Dp = 2.5.dp,
    content: @Composable BoxScope.(focused: Boolean) -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val sounds = LocalUiSounds.current
    LaunchedEffect(focused) { if (focused) { sounds?.play(UiSounds.Kind.MOVE); onFocused?.invoke() } }
    val scale by animateFloatAsState(if (focused) lift else 1f, tween(Eclipse.motion.ms(140)), label = "lift")
    val ringColor = ring ?: Eclipse.colors.text
    Box(
        modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .then(if (focused) Modifier.border(ringWidth, ringColor, RoundedCornerShape(radius + gap)) else Modifier)
            .padding(gap)
            .clip(RoundedCornerShape(radius))
            .press(interaction) { sounds?.play(UiSounds.Kind.SELECT); onClick() },
    ) { content(focused) }
}

/** Rounded action button with an optional controller glyph ("Ⓐ Continue"). */
@Composable
fun ActionPill(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, button: String? = null, primary: Boolean = false) {
    val c = Eclipse.colors
    Tile(onClick, modifier.height(50.dp), radius = 21.dp, gap = 4.dp, lift = 1.02f) {
        val bg = if (primary) c.text else c.text.copy(alpha = 0.12f)
        val fg = if (primary) c.space else c.text
        Row(
            Modifier.background(bg).padding(horizontal = 18.dp).height(42.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (button != null) ButtonGlyph(button, inverted = primary)
            Text(label, style = MaterialTheme.typography.labelLarge, color = fg)
        }
    }
}

/** A controller button drawn as a small circle (or pill for long names like START). */
@Composable
fun ButtonGlyph(name: String, inverted: Boolean = false) {
    val c = Eclipse.colors
    val bg = if (inverted) c.space else c.text.copy(alpha = 0.14f)
    val fg = if (inverted) c.text else c.text
    Box(
        Modifier.height(22.dp).then(if (name.length <= 1) Modifier.width(22.dp) else Modifier)
            .clip(RoundedCornerShape(11.dp)).background(bg).padding(horizontal = if (name.length <= 1) 0.dp else 7.dp),
        contentAlignment = Alignment.Center,
    ) { Text(name, style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.sp), color = fg) }
}

/** Footer of controller hints. Left group = actions on the focused item, right group = screen-wide. */
@Composable
fun HintBar(left: List<Pair<String, String>>, right: List<Pair<String, String>> = emptyList(), modifier: Modifier = Modifier) {
    if (!LocalShowHints.current) return
    val c = Eclipse.colors
    Row(modifier.fillMaxWidth().padding(horizontal = 40.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        for ((b, l) in left) { HintItem(b, l); Spacer(Modifier.width(22.dp)) }
        Spacer(Modifier.weight(1f))
        for ((b, l) in right) { Spacer(Modifier.width(22.dp)); HintItem(b, l) }
    }
}

@Composable
private fun HintItem(button: String, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        for (b in button.split(" ")) { ButtonGlyph(b); Spacer(Modifier.width(4.dp)) }
        Spacer(Modifier.width(4.dp))
        Text(label, style = MaterialTheme.typography.labelLarge.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Medium), color = Eclipse.colors.textDim)
    }
}

/** Top bar: crescent mark, text tabs (switched with L1/R1 or touch), optional extras, then status. */
@Composable
fun TopBar(
    tabs: List<String>,
    selected: Int,
    onTab: (Int) -> Unit,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val c = Eclipse.colors
    Row(modifier.fillMaxWidth().padding(start = 40.dp, end = 40.dp, top = 18.dp).height(40.dp), verticalAlignment = Alignment.CenterVertically) {
        if (leading != null) leading() else EclipseMark(Modifier.size(26.dp))
        Spacer(Modifier.width(26.dp))
        tabs.forEachIndexed { i, t ->
            val on = i == selected
            Column(
                Modifier.focusProperties { canFocus = false }.clickable(remember { MutableInteractionSource() }, null) { onTab(i) }
                    .padding(end = 24.dp),
                horizontalAlignment = Alignment.Start,
            ) {
                Text(t, style = MaterialTheme.typography.titleLarge.copy(fontWeight = if (on) androidx.compose.ui.text.font.FontWeight.SemiBold else androidx.compose.ui.text.font.FontWeight.Medium),
                    color = if (on) c.text else c.textDim.copy(alpha = 0.75f))
                Spacer(Modifier.height(5.dp))
                Box(Modifier.height(2.dp).width(if (on) 28.dp else 0.dp).background(c.text, RoundedCornerShape(1.dp)))
            }
        }
        Spacer(Modifier.weight(1f))
        trailing()
        StatusCluster()
    }
}

/** ECLIPSE's mark: a crescent (a disc with a bite taken out), drawn so it works on any background. */
@Composable
fun EclipseMark(modifier: Modifier = Modifier, color: Color = Eclipse.colors.text) {
    Canvas(modifier) {
        val r = size.minDimension / 2
        val disc = Path().apply { addOval(androidx.compose.ui.geometry.Rect(center, r)) }
        val bite = Path().apply { addOval(androidx.compose.ui.geometry.Rect(Offset(center.x + r * 0.42f, center.y - r * 0.32f), r * 0.86f)) }
        drawPath(Path.combine(PathOperation.Difference, disc, bite), color)
    }
}

/** Real battery level and clock. Battery comes from the sticky system broadcast; the clock ticks on the minute. */
@Composable
fun StatusCluster(modifier: Modifier = Modifier, showTime: Boolean = true) {
    val c = Eclipse.colors
    val ctx = LocalContext.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(60_000 - System.currentTimeMillis() % 60_000); now = System.currentTimeMillis() } }
    val battery by produceState<Int?>(null) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
                value = if (level >= 0 && scale > 0) level * 100 / scale else null
            }
        }
        val sticky = ContextCompat.registerReceiver(ctx, receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED)
        sticky?.let { receiver.onReceive(ctx, it) }
        awaitDispose { runCatching { ctx.unregisterReceiver(receiver) } }
    }
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        battery?.let { pct ->
            Canvas(Modifier.size(width = 24.dp, height = 12.dp)) {
                val sw = 1.8.dp.toPx()
                drawRoundRect(c.textDim, size = size.copy(width = size.width - 3.dp.toPx()), cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()), style = Stroke(sw))
                drawRect(c.textDim, topLeft = Offset(size.width - 2.dp.toPx(), size.height * 0.3f), size = androidx.compose.ui.geometry.Size(2.dp.toPx(), size.height * 0.4f))
                val inner = (size.width - 3.dp.toPx() - sw * 2 - 2.dp.toPx()) * pct / 100f
                drawRoundRect(if (pct <= 15) c.warning else c.textDim, topLeft = Offset(sw + 1.dp.toPx(), sw + 1.dp.toPx()),
                    size = androidx.compose.ui.geometry.Size(inner.coerceAtLeast(0f), size.height - sw * 2 - 2.dp.toPx()),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(1.dp.toPx()))
            }
            Spacer(Modifier.width(8.dp))
            Text("$pct%", style = MaterialTheme.typography.titleMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Medium), color = c.textDim)
            Spacer(Modifier.width(18.dp))
        }
        if (showTime) Text(remember(now) { DateFormat.getTimeFormat(ctx).format(Date(now)) }, style = MaterialTheme.typography.titleLarge, color = c.text)
    }
}

/**
 * ECLIPSE's home wallpaper: an evening sky with an eclipsed sun and layered hills, fading into the page.
 * Drawn once with plain shapes (no images, no animation), so it is cheap on battery. [tint] gently shifts
 * the sky toward the focused system's colour.
 */
@Composable
fun EclipseSky(modifier: Modifier = Modifier, tint: Color? = null) {
    val c = Eclipse.colors
    val stars = remember { List(36) { i -> Triple(((i * 73) % 100) / 100f, ((i * 37 + 11) % 55) / 100f, ((i * 53) % 10) / 10f) } }
    Canvas(modifier) {
        val w = size.width; val h = size.height
        val dark = c.isDark
        val top = if (dark) Color(0xFF121831) else Color(0xFFD9E1F4)
        val mid = (if (dark) Color(0xFF29234D) else Color(0xFFE9DCEC)).let { if (tint != null) lerp(it, tint, 0.22f) else it }
        val low = if (dark) Color(0xFF382B52) else Color(0xFFF5E0D3)
        drawRect(Brush.verticalGradient(listOf(top, mid, low)))
        if (dark) for ((x, y, s) in stars) drawCircle(Color.White.copy(alpha = 0.25f + s * 0.45f), radius = 0.8f + s * 1.2f, center = Offset(x * w, y * h))
        val center = Offset(w * 0.76f, h * 0.34f)
        val r = h * 0.15f
        drawCircle(
            Brush.radialGradient(0.55f to Color(0xFFFFE9C4).copy(alpha = 0.9f), 0.62f to Color(0xFFFFB877).copy(alpha = 0.35f), 1f to Color.Transparent,
                center = center, radius = r * 1.8f),
            radius = r * 1.8f, center = center,
        )
        drawCircle(if (dark) Color(0xFF0E0F1C) else Color(0xFF3B3653), radius = r, center = center)
        fun hills(points: List<Pair<Float, Float>>, color: Color) {
            val p = Path().apply {
                moveTo(0f, h * points.first().second)
                for ((x, y) in points) lineTo(w * x, h * y)
                lineTo(w, h); lineTo(0f, h); close()
            }
            drawPath(p, color)
        }
        hills(listOf(0f to .75f, .14f to .575f, .26f to .7f, .41f to .5f, .55f to .675f, .67f to .55f, .81f to .725f, .92f to .6f, 1f to .675f),
            if (dark) Color(0xFF231D3D) else Color(0xFFCBC4DF))
        hills(listOf(0f to .85f, .17f to .725f, .33f to .825f, .5f to .7f, .69f to .84f, .86f to .75f, 1f to .825f),
            if (dark) Color(0xFF17142A) else Color(0xFFB3ABCB))
        drawRect(Brush.verticalGradient(0.45f to Color.Transparent, 1f to c.space))
    }
}

/**
 * Remembers which item in a row or grid had focus, so moving away and back (up to the tabs, down to the dock)
 * lands on the same item instead of whichever one happens to be closest.
 */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
fun Modifier.keepFocus(): Modifier = this.focusRestorer()


/** False when the user turned off the button prompts in Settings → Controls. */
val LocalShowHints = androidx.compose.runtime.staticCompositionLocalOf { true }

/**
 * One focus stop that opens with A / Enter / D-pad centre or a tap. Use instead of clickable + focusable together:
 * those make two nested focus stops, so the first D-pad press only moved focus inside the same tile and felt "stuck".
 */
fun Modifier.press(interaction: MutableInteractionSource, onClick: () -> Unit): Modifier = composed {
    val click by rememberUpdatedState(onClick)
    var down by remember { mutableStateOf(false) }
    this
        .semantics { role = Role.Button; onClick { click(); true } }
        .onKeyEvent { e ->
            val k = e.key
            if (k != Key.Enter && k != Key.NumPadEnter && k != Key.DirectionCenter && k != Key.ButtonA) return@onKeyEvent false
            when (e.type) {
                KeyEventType.KeyDown -> { down = true; true }
                KeyEventType.KeyUp -> { if (down) { down = false; click() }; true }
                else -> false
            }
        }
        .pointerInput(Unit) { detectTapGestures(onTap = { click() }) }
        .focusable(interactionSource = interaction)
}

/** Gives focus once the target is on screen: lazy rows and grids place their items a frame or two after composition. */
suspend fun FocusRequester.grab() {
    repeat(30) {
        // requestFocus throws before the target exists and, in newer Compose, returns false while it can't take focus yet
        val ok: Any? = runCatching { requestFocus() as Any? }.getOrNull()
        if (ok != null && ok != false) return
        androidx.compose.runtime.withFrameNanos { }
    }
}
