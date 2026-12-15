package com.eclipse.launcher.feature.keys

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Bundle
import android.view.Display
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * ECLIPSE Keys: the keyboard and trackpad on the second screen drive the main screen.
 * The trackpad moves a pointer drawn over the main screen and taps or scrolls with Android's gesture API.
 * The keyboard types into the text field that has focus there. Apps that read raw key presses (most games)
 * don't see these as key presses; Android only lets a keyboard app do that.
 * Only acts when the user touches the pad; it never reads or keeps screen contents.
 */
class KeysService : AccessibilityService() {

    private var wm: WindowManager? = null
    private var cursor: CursorView? = null
    private var display: Display? = null
    private var x = 0f; private var y = 0f; private var w = 1f; private var h = 1f

    override fun onServiceConnected() { instance = this; _on.value = true }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}
    override fun onDestroy() { hideCursor(); instance = null; _on.value = false; super.onDestroy() }

    /** Points the pointer at the display that isn't [padDisplay] (the main screen when the pad is on the bottom screen). */
    fun attach(padDisplay: Int) {
        val dm = getSystemService(DisplayManager::class.java)
        val target = dm.displays.firstOrNull { it.displayId != padDisplay } ?: dm.getDisplay(Display.DEFAULT_DISPLAY)
        if (target.displayId == display?.displayId && cursor != null) return
        hideCursor()
        display = target
        val ctx: Context = createDisplayContext(target)
        val m = ctx.getSystemService(WindowManager::class.java)
        if (android.os.Build.VERSION.SDK_INT >= 30) { val b = m.currentWindowMetrics.bounds; w = b.width().toFloat(); h = b.height().toFloat() }
        else { val pt = android.graphics.Point(); @Suppress("DEPRECATION") target.getRealSize(pt); w = pt.x.toFloat(); h = pt.y.toFloat() }
        x = w / 2; y = h / 2
        val v = CursorView(ctx)
        val lp = WindowManager.LayoutParams(
            CURSOR, CURSOR, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.TOP or Gravity.START }
        runCatching { m.addView(v, lp) }.onSuccess { wm = m; cursor = v; place() }
    }

    fun hideCursor() { cursor?.let { c -> runCatching { wm?.removeView(c) } }; cursor = null; wm = null }

    fun move(dx: Float, dy: Float) { x = (x + dx).coerceIn(0f, w - 1); y = (y + dy).coerceIn(0f, h - 1); place() }

    private fun place() {
        val c = cursor ?: return
        val lp = c.layoutParams as? WindowManager.LayoutParams ?: return
        lp.x = (x - CURSOR / 2).toInt(); lp.y = (y - CURSOR / 2).toInt()
        runCatching { wm?.updateViewLayout(c, lp) }
    }

    fun tap(long: Boolean = false) = gesture(Path().apply { moveTo(x, y) }, if (long) 650 else 40)

    fun scroll(dy: Float) {
        val endY = (y - dy).coerceIn(0f, h - 1)
        gesture(Path().apply { moveTo(x, y); lineTo(x, endY) }, 180)
    }

    private fun gesture(path: Path, ms: Long) {
        val b = GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(path, 0, ms))
        if (Build.VERSION.SDK_INT >= 30) display?.let { b.setDisplayId(it.displayId) }
        dispatchGesture(b.build(), null, null)
    }

    /** Types into the focused text field on the main screen. Returns false when nothing there takes text. */
    fun type(text: String): Boolean = edit { old -> old + text }

    fun backspace(): Boolean = edit { old -> old.dropLast(1) }

    fun enter(): Boolean {
        val node = focused() ?: return false
        return if (Build.VERSION.SDK_INT >= 30) node.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id) else type("\n")
    }

    private fun edit(change: (String) -> String): Boolean {
        val node = focused() ?: return false
        val old = node.text?.toString()?.takeUnless { node.isShowingHintText } ?: ""
        val args = Bundle().apply { putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, change(old)) }
        return node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    private fun focused(): AccessibilityNodeInfo? {
        val id = display?.displayId ?: Display.DEFAULT_DISPLAY
        val roots = if (Build.VERSION.SDK_INT >= 30) windowsOnAllDisplays.get(id).orEmpty().mapNotNull { it.root } else listOfNotNull(rootInActiveWindow)
        return roots.firstNotNullOfOrNull { it.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) }?.takeIf { it.isEditable }
    }

    fun back() = performGlobalAction(GLOBAL_ACTION_BACK)
    fun home() = performGlobalAction(GLOBAL_ACTION_HOME)
    fun recents() = performGlobalAction(GLOBAL_ACTION_RECENTS)

    private class CursorView(ctx: Context) : View(ctx) {
        private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() }
        private val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xCC000000.toInt(); style = Paint.Style.STROKE; strokeWidth = 3f }
        override fun onDraw(canvas: Canvas) {
            val p = Path().apply { moveTo(CURSOR / 2f, CURSOR / 2f); rLineTo(0f, 30f); rLineTo(8f, -8f); rLineTo(8f, 14f); rLineTo(6f, -3f); rLineTo(-8f, -14f); rLineTo(11f, 0f); close() }
            canvas.drawPath(p, fill); canvas.drawPath(p, edge)
        }
    }

    companion object {
        private const val CURSOR = 96
        @Volatile var instance: KeysService? = null; private set
        private val _on = MutableStateFlow(false)
        val on: StateFlow<Boolean> = _on
    }
}
