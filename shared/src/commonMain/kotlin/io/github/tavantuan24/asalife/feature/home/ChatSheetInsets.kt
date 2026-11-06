package io.github.tavantuan24.asalife.feature.home

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.DialogProperties

/**
 * Dialog window flags for the chat sheet. Android turns decor fitting off so the
 * IME is not applied by the dialog window and again by Compose.
 */
internal expect fun chatSheetDialogProperties(): DialogProperties

/**
 * Insets the sheet's layout box once, above the status bar and the keyboard.
 * Do not also call [androidx.compose.foundation.layout.imePadding] on the sheet.
 */
@Composable
internal expect fun Modifier.chatSheetAboveSystemUi(): Modifier

/**
 * How far to lift the sheet above the bottom of its window.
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

/** Status-bar overlap of a dialog view that draws behind the system bars. */
internal fun chatSheetTopPadPx(viewTopOnScreen: Int, visibleFrameTop: Int): Int =
    (visibleFrameTop - viewTopOnScreen).coerceAtLeast(0)
