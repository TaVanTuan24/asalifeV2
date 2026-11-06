package io.github.tavantuan24.asalife.feature.home

import android.content.Context
import android.graphics.Rect
import android.os.Build
import android.util.DisplayMetrics
import android.view.View
import android.view.ViewTreeObserver
import android.view.WindowManager
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogProperties

internal actual fun chatSheetDialogProperties(): DialogProperties =
    DialogProperties(
        dismissOnBackPress = true,
        dismissOnClickOutside = false,
        usePlatformDefaultWidth = false,
        // false → Compose sets SOFT_INPUT_ADJUST_NOTHING on API 31+ (ADJUST_RESIZE
        // below) and delivers raw insets. The default true leaves the dialog at
        // ADJUST_UNSPECIFIED, which HyperOS resolves by resizing the window while
        // Compose still applies the IME inset.
        decorFitsSystemWindows = false,
    )

@Composable
internal actual fun rememberChatSheetInsets(): ChatSheetInsetPadding {
    val view = LocalView.current
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val reportedBottom = maxOf(
        WindowInsets.ime.getBottom(density),
        WindowInsets.navigationBars.getBottom(density),
    )
    val safe = WindowInsets.safeDrawing
    val reportedBottomState = rememberUpdatedState(reportedBottom)
    var topPad by remember { mutableIntStateOf(0) }
    var windowBottomPad by remember { mutableIntStateOf(0) }
    var contentBottomPad by remember { mutableIntStateOf(0) }
    DisposableEffect(view) {
        fun publish() {
            val pads = chatSheetPadsPx(view, reportedBottomState.value)
            if (topPad != pads.top) topPad = pads.top
            if (windowBottomPad != pads.windowBottom) windowBottomPad = pads.windowBottom
            if (contentBottomPad != pads.contentBottom) contentBottomPad = pads.contentBottom
        }
        val listener = ViewTreeObserver.OnGlobalLayoutListener { publish() }
        val observer = view.viewTreeObserver
        observer.addOnGlobalLayoutListener(listener)
        publish()
        onDispose {
            if (observer.isAlive) observer.removeOnGlobalLayoutListener(listener)
            else view.viewTreeObserver.removeOnGlobalLayoutListener(listener)
        }
    }
    SideEffect {
        val pads = chatSheetPadsPx(view, reportedBottom)
        if (topPad != pads.top) topPad = pads.top
        if (windowBottomPad != pads.windowBottom) windowBottomPad = pads.windowBottom
        if (contentBottomPad != pads.contentBottom) contentBottomPad = pads.contentBottom
    }
    return ChatSheetInsetPadding(
        windowStart = with(density) { safe.getLeft(density, layoutDirection).toDp() },
        windowTop = with(density) { topPad.toDp() },
        windowEnd = with(density) { safe.getRight(density, layoutDirection).toDp() },
        windowBottom = with(density) { windowBottomPad.toDp() },
        contentBottom = with(density) { contentBottomPad.toDp() },
    )
}

private data class ChatSheetPadsPx(val top: Int, val windowBottom: Int, val contentBottom: Int)

private fun chatSheetPadsPx(view: View, reportedBottomPx: Int): ChatSheetPadsPx {
    if (!view.isAttachedToWindow || view.height <= 0) return ChatSheetPadsPx(0, 0, 0)
    val frame = Rect()
    // HyperOS often resizes the dialog for the IME and still reports the full inset.
    // The visible frame is the part of this view that is actually covered, so a
    // window that already ends on the keyboard is not padded a second time.
    view.getWindowVisibleDisplayFrame(frame)
    if (frame.height() <= 0) return ChatSheetPadsPx(0, 0, 0)
    val location = IntArray(2)
    view.getLocationOnScreen(location)
    val bottom = chatSheetBottomPlacement(
        reportedBottomPx = reportedBottomPx,
        viewBottomOnScreen = location[1] + view.height,
        visibleFrameBottom = frame.bottom,
        displayBottom = displayBottomPx(view),
    )
    return ChatSheetPadsPx(
        top = chatSheetTopPadPx(location[1], frame.top),
        windowBottom = bottom.windowPx,
        contentBottom = bottom.contentPx,
    )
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
