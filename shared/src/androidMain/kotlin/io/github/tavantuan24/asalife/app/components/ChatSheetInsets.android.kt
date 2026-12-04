package io.github.tavantuan24.asalife.app.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Rect
import android.os.Build
import android.util.DisplayMetrics
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.view.Window
import android.view.WindowManager
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider

internal actual fun chatSheetDialogProperties(): DialogProperties =
    DialogProperties(
        dismissOnBackPress = true,
        dismissOnClickOutside = false,
        usePlatformDefaultWidth = false,
        // false keeps the dialog edge-to-edge so the decor does not apply the
        // IME inset a second time. Compose then selects ADJUST_NOTHING on API 31+.
        // HyperOS treats that as "do not resize and do not deliver IME insets",
        // which is why Gboard covered the composer. The sheet puts ADJUST_RESIZE
        // back on this dialog window only; the activity window is left alone.
        decorFitsSystemWindows = false,
    )

@Composable
internal actual fun rememberChatSheetInsets(): ChatSheetInsetPadding {
    val view = LocalView.current
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val composeIme = WindowInsets.ime.getBottom(density)
    val composeNav = WindowInsets.navigationBars.getBottom(density)
    val safe = WindowInsets.safeDrawing
    val memory = remember { ChatSheetInsetMemory() }
    var geometry by remember { mutableStateOf(ChatSheetGeometry()) }
    DisposableEffect(view) {
        fun publish() {
            if (memory.disposed) return
            val next = readChatSheetGeometry(view)
            if (next.ready && next.viewBottom > memory.restingViewBottom) {
                memory.restingViewBottom = next.viewBottom
            }
            geometry = next.copy(
                hostIme = maxOf(next.hostIme, memory.hostImeFromProbe),
                restingViewBottom = memory.restingViewBottom,
            )
        }
        val layoutListener = ViewTreeObserver.OnGlobalLayoutListener { publish() }
        val preDrawListener = ViewTreeObserver.OnPreDrawListener {
            publish()
            true
        }
        val watches = ArrayList<Triple<View, ViewTreeObserver, Boolean>>(2)
        fun watch(target: View, preDraw: Boolean) {
            if (watches.any { it.first === target }) return
            val observer = target.viewTreeObserver
            observer.addOnGlobalLayoutListener(layoutListener)
            if (preDraw) observer.addOnPreDrawListener(preDrawListener)
            watches += Triple(target, observer, preDraw)
        }
        watch(view, preDraw = true)
        hostDecor(view)?.let { watch(it, preDraw = false) }
        val probe = installHostImeProbe(view, memory, onChange = { publish() })
        publish()
        onDispose {
            memory.disposed = true
            watches.forEach { (target, observer, preDraw) ->
                val live = if (observer.isAlive) observer else target.viewTreeObserver
                live.removeOnGlobalLayoutListener(layoutListener)
                if (preDraw) live.removeOnPreDrawListener(preDrawListener)
            }
            (probe?.parent as? ViewGroup)?.removeView(probe)
        }
    }
    // Runs after Dialog's own SideEffect, which would otherwise put
    // ADJUST_NOTHING back on every recomposition.
    SideEffect {
        dialogWindow(view)?.let {
            ensureChatSheetAdjustResize(it)
            // Asa stays on screen behind the chat, so the platform dim must not grey her out.
            it.setDimAmount(0f)
        }
    }
    val reported = chatSheetReportedBottomPx(
        dialogImePx = maxOf(composeIme, geometry.dialogIme),
        hostImePx = geometry.hostIme,
        navigationPx = composeNav,
    )
    val bottom = if (geometry.ready) {
        chatSheetBottomPlacement(
            reportedBottomPx = reported,
            viewBottomOnScreen = geometry.viewBottom,
            visibleFrameBottom = geometry.frameBottom,
            displayBottom = geometry.displayBottom,
            restingViewBottom = geometry.restingViewBottom,
        )
    } else {
        ChatSheetBottomPlacement(windowPx = 0, contentPx = 0)
    }
    val topPad = if (geometry.ready) chatSheetTopPadPx(geometry.viewTop, geometry.frameTop) else 0
    return ChatSheetInsetPadding(
        windowStart = with(density) { safe.getLeft(density, layoutDirection).toDp() },
        windowTop = with(density) { topPad.toDp() },
        windowEnd = with(density) { safe.getRight(density, layoutDirection).toDp() },
        windowBottom = with(density) { bottom.windowPx.toDp() },
        contentBottom = with(density) { bottom.contentPx.toDp() },
    )
}

private class ChatSheetInsetMemory {
    var restingViewBottom: Int = 0
    var hostImeFromProbe: Int = 0
    var disposed: Boolean = false
}

private data class ChatSheetGeometry(
    val ready: Boolean = false,
    val viewTop: Int = 0,
    val viewBottom: Int = 0,
    val frameTop: Int = 0,
    val frameBottom: Int = 0,
    val displayBottom: Int = 0,
    val dialogIme: Int = 0,
    val hostIme: Int = 0,
    val restingViewBottom: Int = 0,
)

private fun readChatSheetGeometry(view: View): ChatSheetGeometry {
    if (!view.isAttachedToWindow || view.height <= 0) return ChatSheetGeometry()
    val frame = Rect()
    view.getWindowVisibleDisplayFrame(frame)
    if (frame.height() <= 0) return ChatSheetGeometry()
    val location = IntArray(2)
    view.getLocationOnScreen(location)
    val host = hostDecor(view)
    return ChatSheetGeometry(
        ready = true,
        viewTop = location[1],
        viewBottom = location[1] + view.height,
        frameTop = frame.top,
        frameBottom = frame.bottom,
        displayBottom = displayBottomPx(view),
        dialogIme = imeBottomPx(view),
        hostIme = if (host != null && host !== view.rootView) imeBottomPx(host) else 0,
    )
}

/**
 * HyperOS does not dispatch [android.view.WindowInsets.Type.ime] to a dialog
 * left on [WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING], so Compose's
 * IME inset stays 0 and the keyboard draws on top of the composer. Resize is
 * deprecated on API 30+ but still the mode that makes this dialog shrink, or
 * that makes the platform deliver the inset. The activity window is not touched.
 */
private fun ensureChatSheetAdjustResize(window: Window) {
    val adjust = window.attributes.softInputMode and WindowManager.LayoutParams.SOFT_INPUT_MASK_ADJUST
    @Suppress("DEPRECATION")
    if (adjust == WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE) return
    @Suppress("DEPRECATION")
    window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
}

private fun dialogWindow(view: View): Window? {
    var current: View? = view
    while (current != null) {
        val provider = current as? DialogWindowProvider
        if (provider != null) return provider.window
        current = current.parent as? View
    }
    return null
}

private fun hostDecor(view: View): View? = view.context.findActivity()?.window?.decorView

/**
 * A zero-size child of the activity content. It observes IME insets on the
 * host window without replacing the listener Compose already installed, which
 * would drop insets for the rest of the activity.
 *
 * HyperOS delivers the keyboard height to that host window while the dialog
 * window's own IME inset stays 0. The probe is not focusable and does not
 * change the activity's size, so the Live2D stage does not move.
 */
private fun installHostImeProbe(view: View, memory: ChatSheetInsetMemory, onChange: () -> Unit): View? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
    val activity = view.context.findActivity() ?: return null
    val content = activity.findViewById<ViewGroup>(android.R.id.content) ?: return null
    val probe = View(content.context).apply {
        layoutParams = ViewGroup.LayoutParams(0, 0)
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        isFocusable = false
        setOnApplyWindowInsetsListener { _, insets ->
            val ime = insets.getInsets(android.view.WindowInsets.Type.ime()).bottom
            if (!memory.disposed && ime != memory.hostImeFromProbe) {
                memory.hostImeFromProbe = ime
                onChange()
            }
            insets
        }
    }
    content.addView(probe)
    probe.requestApplyInsets()
    return probe
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun imeBottomPx(view: View): Int {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return 0
    val insets = view.rootWindowInsets ?: return 0
    return insets.getInsets(android.view.WindowInsets.Type.ime()).bottom
}

private fun displayBottomPx(view: View): Int {
    val manager = view.context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return 0
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        manager.maximumWindowMetrics.bounds.bottom
    } else {
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        manager.defaultDisplay.getRealMetrics(metrics)
        metrics.heightPixels
    }
}
