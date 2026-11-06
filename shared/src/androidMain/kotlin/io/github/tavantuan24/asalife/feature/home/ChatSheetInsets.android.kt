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
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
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
internal actual fun Modifier.chatSheetAboveSystemUi(): Modifier {
    val view = LocalView.current
    val density = LocalDensity.current
    val reportedBottom = maxOf(
        WindowInsets.ime.getBottom(density),
        WindowInsets.navigationBars.getBottom(density),
    )
    var topPad by remember { mutableIntStateOf(0) }
    var bottomPad by remember { mutableIntStateOf(0) }
    DisposableEffect(view, reportedBottom) {
        fun publish() {
            val pads = chatSheetPadsPx(view, reportedBottom)
            if (topPad != pads.top) topPad = pads.top
            if (bottomPad != pads.bottom) bottomPad = pads.bottom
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
    return padding(
        top = with(density) { topPad.toDp() },
        bottom = with(density) { bottomPad.toDp() },
    )
}

private data class ChatSheetPadsPx(val top: Int, val bottom: Int)

private fun chatSheetPadsPx(view: View, reportedBottomPx: Int): ChatSheetPadsPx {
    if (!view.isAttachedToWindow || view.height <= 0) return ChatSheetPadsPx(0, 0)
    val frame = Rect()
    view.getWindowVisibleDisplayFrame(frame)
    if (frame.height() <= 0) return ChatSheetPadsPx(0, 0)
    val location = IntArray(2)
    view.getLocationOnScreen(location)
    return ChatSheetPadsPx(
        top = chatSheetTopPadPx(location[1], frame.top),
        bottom = chatSheetBottomPadPx(
            reportedBottomPx = reportedBottomPx,
            viewBottomOnScreen = location[1] + view.height,
            visibleFrameBottom = frame.bottom,
            displayBottom = displayBottomPx(view),
        ),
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
