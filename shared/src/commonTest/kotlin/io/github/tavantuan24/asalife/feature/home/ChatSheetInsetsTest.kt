package io.github.tavantuan24.asalife.feature.home

import kotlin.test.Test
import kotlin.test.assertEquals

class ChatSheetInsetsTest {
    @Test
    fun resizedWindow_withLeftoverImeInset_doesNotPadAgain() {
        // HyperOS gap: dialog already ends at the keyboard, but the IME inset is still reported.
        assertEquals(
            0,
            chatSheetBottomPadPx(
                reportedBottomPx = 900,
                viewBottomOnScreen = 1500,
                visibleFrameBottom = 1500,
                displayBottom = 2400,
            ),
        )
    }

    @Test
    fun resizedWindow_withInflatedImeInset_doesNotPadAgain() {
        assertEquals(
            0,
            chatSheetBottomPadPx(
                reportedBottomPx = 1800,
                viewBottomOnScreen = 1500,
                visibleFrameBottom = 1500,
                displayBottom = 2400,
            ),
        )
    }

    @Test
    fun fullScreenWindow_padsByTheVisibleKeyboard() {
        assertEquals(
            900,
            chatSheetBottomPadPx(
                reportedBottomPx = 900,
                viewBottomOnScreen = 2400,
                visibleFrameBottom = 1500,
                displayBottom = 2400,
            ),
        )
    }

    @Test
    fun fullScreenWindow_ignoresAnInsetLargerThanTheVisibleKeyboard() {
        assertEquals(
            900,
            chatSheetBottomPadPx(
                reportedBottomPx = 1800,
                viewBottomOnScreen = 2400,
                visibleFrameBottom = 1500,
                displayBottom = 2400,
            ),
        )
    }

    @Test
    fun fullScreenWindow_usesTheInsetWhenTheVisibleFrameDoesNotMove() {
        assertEquals(
            900,
            chatSheetBottomPadPx(
                reportedBottomPx = 900,
                viewBottomOnScreen = 2400,
                visibleFrameBottom = 2400,
                displayBottom = 2400,
            ),
        )
    }

    @Test
    fun closedKeyboard_padsForTheNavigationBarOverlapOnly() {
        assertEquals(
            120,
            chatSheetBottomPadPx(
                reportedBottomPx = 120,
                viewBottomOnScreen = 2400,
                visibleFrameBottom = 2280,
                displayBottom = 2400,
            ),
        )
        assertEquals(
            0,
            chatSheetBottomPadPx(
                reportedBottomPx = 120,
                viewBottomOnScreen = 2280,
                visibleFrameBottom = 2280,
                displayBottom = 2400,
            ),
        )
    }

    @Test
    fun unlaidOutView_doesNotPad() {
        assertEquals(
            0,
            chatSheetBottomPadPx(
                reportedBottomPx = 0,
                viewBottomOnScreen = 0,
                visibleFrameBottom = 0,
                displayBottom = 2400,
            ),
        )
    }

    @Test
    fun topPad_isOnlyTheStatusBarOverlap() {
        assertEquals(80, chatSheetTopPadPx(viewTopOnScreen = 0, visibleFrameTop = 80))
        assertEquals(0, chatSheetTopPadPx(viewTopOnScreen = 80, visibleFrameTop = 80))
        assertEquals(0, chatSheetTopPadPx(viewTopOnScreen = 100, visibleFrameTop = 80))
    }
}
