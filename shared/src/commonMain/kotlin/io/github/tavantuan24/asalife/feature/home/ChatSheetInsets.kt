package io.github.tavantuan24.asalife.feature.home

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties

/**
 * Dialog window flags for the chat sheet. Android turns decor fitting off so the
 * IME is not applied by the dialog window and again by Compose.
 */
internal expect fun chatSheetDialogProperties(): DialogProperties

/**
 * Where the chat sheet spends system insets.
 *
 * [windowStart], [windowTop], and [windowEnd] shrink the sheet itself (status bar
 * and side cutouts). [windowBottom] is only the 1-2px dialog-frame miss, which
 * would otherwise change the sheet's measured height. [contentBottom] pads the
 * column inside the surface, so the sheet background still draws under the
 * navigation bar and the keyboard.
 */
internal data class ChatSheetInsetPadding(
    val windowStart: Dp = 0.dp,
    val windowTop: Dp = 0.dp,
    val windowEnd: Dp = 0.dp,
    val windowBottom: Dp = 0.dp,
    val contentBottom: Dp = 0.dp,
)

@Composable
internal expect fun rememberChatSheetInsets(): ChatSheetInsetPadding

/**
 * How far to lift the sheet content above the bottom of its window.
 *
 * [reportedBottomPx] is the IME or navigation-bar inset Compose observed.
 * [viewBottomOnScreen] and [visibleFrameBottom] are screen coordinates of the
 * dialog view and of the visible display frame. [displayBottom] is the physical
 * display bottom, not a window that has already shrunk for the keyboard.
 *
 * A dialog that both resizes and reports an IME inset would otherwise pad twice
 * and leave a blank band above the keyboard. When the view already ends at the
 * visible frame, the returned padding is zero.
 */
internal fun chatSheetBottomPadPx(
    reportedBottomPx: Int,
    viewBottomOnScreen: Int,
    visibleFrameBottom: Int,
    displayBottom: Int,
): Int {
    val coveredByFrame = (viewBottomOnScreen - visibleFrameBottom).coerceAtLeast(0)
    if (coveredByFrame > 0) {
        return if (reportedBottomPx > 0) minOf(coveredByFrame, reportedBottomPx) else coveredByFrame
    }
    val gapUnderView = (displayBottom - viewBottomOnScreen).coerceAtLeast(0)
    if (gapUnderView > 0) return 0
    return reportedBottomPx.coerceAtLeast(0)
}

/**
 * A 1-2px miss is the dialog view measuring past the screen (b/193978485), so it
 * shrinks the layout box. A real inset stays in the content so the surface can
 * paint under the navigation bar.
 */
internal fun chatSheetBottomPlacement(
    reportedBottomPx: Int,
    viewBottomOnScreen: Int,
    visibleFrameBottom: Int,
    displayBottom: Int,
): ChatSheetBottomPlacement {
    val raw = chatSheetBottomPadPx(
        reportedBottomPx,
        viewBottomOnScreen,
        visibleFrameBottom,
        displayBottom,
    )
    return if (raw <= FRAME_SLOP_PX) {
        ChatSheetBottomPlacement(windowPx = raw, contentPx = 0)
    } else {
        ChatSheetBottomPlacement(windowPx = 0, contentPx = raw)
    }
}

internal data class ChatSheetBottomPlacement(val windowPx: Int, val contentPx: Int)

/**
 * Sheet height in pixels.
 *
 * [fraction] is applied only to the area above [contentBottomPx]. The inset is
 * added back so the surface still paints under the keyboard or navigation bar:
 * `contentBottom + fraction * (window - contentBottom)`.
 */
internal fun chatSheetHeightPx(fraction: Float, windowHeightPx: Float, contentBottomPx: Float): Float {
    val window = windowHeightPx.coerceAtLeast(0f)
    val inset = contentBottomPx.coerceIn(0f, window)
    val shown = fraction.coerceIn(0f, 1f)
    return inset + shown * (window - inset)
}

/** Status-bar overlap of a dialog view that draws behind the system bars. */
internal fun chatSheetTopPadPx(viewTopOnScreen: Int, visibleFrameTop: Int): Int {
    val overlap = (visibleFrameTop - viewTopOnScreen).coerceAtLeast(0)
    return if (overlap <= FRAME_SLOP_PX) 0 else overlap
}

private const val FRAME_SLOP_PX = 2
