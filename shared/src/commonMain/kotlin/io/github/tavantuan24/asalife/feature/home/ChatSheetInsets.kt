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
 * Largest bottom inset among the dialog IME, the host activity IME, and the
 * navigation bar. They describe the same screen edge, so they are not added.
 *
 * HyperOS dialog windows often report a zero IME inset while the activity
 * window still has the keyboard height.
 */
internal fun chatSheetReportedBottomPx(dialogImePx: Int, hostImePx: Int, navigationPx: Int): Int =
    maxOf(dialogImePx, hostImePx, navigationPx, 0)

/**
 * How far to lift the sheet content above the bottom of its window.
 *
 * [reportedBottomPx] is the largest IME or navigation inset observed on the
 * dialog or the host activity. [viewBottomOnScreen] and [visibleFrameBottom]
 * are screen coordinates of the dialog view and of the visible display frame.
 * [displayBottom] is the physical display bottom. [restingViewBottom] is the
 * lowest screen position this view has reached.
 *
 * The visible-frame overlap is the part of the view the user cannot see. An overlap
 * larger than a couple of pixels is not reduced to a smaller reported inset:
 * HyperOS reports only the navigation bar for the dialog while the frame shows
 * Gboard covering the composer. A 1-2px miss is the dialog measuring past the
 * screen and does not replace a real IME inset.
 *
 * When the view has moved up from [restingViewBottom], or it already ends at
 * the visible frame with a gap above the physical bottom, the window resized
 * for the keyboard. Padding again would leave a blank band above Gboard.
 * A partial resize still pads the overlap that remains.
 */
internal fun chatSheetBottomPadPx(
    reportedBottomPx: Int,
    viewBottomOnScreen: Int,
    visibleFrameBottom: Int,
    displayBottom: Int,
    restingViewBottom: Int = viewBottomOnScreen,
): Int {
    val coveredByFrame = (viewBottomOnScreen - visibleFrameBottom).coerceAtLeast(0)
    val lifted = (restingViewBottom - viewBottomOnScreen).coerceAtLeast(0)
    val gapUnderView = (displayBottom - viewBottomOnScreen).coerceAtLeast(0)
    val resizedForIme = lifted > FRAME_SLOP_PX ||
        (gapUnderView > FRAME_SLOP_PX && coveredByFrame <= FRAME_SLOP_PX)
    // A 1-2px miss is the dialog measuring past the screen, not the keyboard.
    // Returning it here used to hide a real IME inset and leave Gboard on the composer.
    if (coveredByFrame > FRAME_SLOP_PX) return coveredByFrame
    if (resizedForIme) return 0
    if (reportedBottomPx > FRAME_SLOP_PX) return reportedBottomPx
    return coveredByFrame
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
    restingViewBottom: Int = viewBottomOnScreen,
): ChatSheetBottomPlacement {
    val raw = chatSheetBottomPadPx(
        reportedBottomPx,
        viewBottomOnScreen,
        visibleFrameBottom,
        displayBottom,
        restingViewBottom,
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
