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
        assertEquals(0, chatSheetTopPadPx(viewTopOnScreen = 0, visibleFrameTop = 2))
        assertEquals(0, chatSheetTopPadPx(viewTopOnScreen = 80, visibleFrameTop = 80))
        assertEquals(0, chatSheetTopPadPx(viewTopOnScreen = 100, visibleFrameTop = 80))
    }

    @Test
    fun frameSlop_shrinksTheWindow_andRealInsetsPadContent() {
        val slop = chatSheetBottomPlacement(
            reportedBottomPx = 0,
            viewBottomOnScreen = 3601,
            visibleFrameBottom = 3600,
            displayBottom = 3600,
        )
        assertEquals(1, slop.windowPx)
        assertEquals(0, slop.contentPx)

        val nav = chatSheetBottomPlacement(
            reportedBottomPx = 120,
            viewBottomOnScreen = 2400,
            visibleFrameBottom = 2280,
            displayBottom = 2400,
        )
        assertEquals(0, nav.windowPx)
        assertEquals(120, nav.contentPx)
    }

    @Test
    fun height_appliesTheFractionOnlyAboveTheInset() {
        // 40% of the area above a 900px keyboard, plus the band the surface paints under.
        assertEquals(1500f, chatSheetHeightPx(0.40f, windowHeightPx = 2400f, contentBottomPx = 900f), 0.01f)
        assertEquals(600f, chatSheetHeightPx(0.40f, 2400f, 900f) - 900f, 0.01f)
        // 90% of that same visible area.
        assertEquals(2250f, chatSheetHeightPx(0.90f, windowHeightPx = 2400f, contentBottomPx = 900f), 0.01f)
        // No inset: the fraction is of the window, as before.
        assertEquals(960f, chatSheetHeightPx(ChatSheetCompactFraction, windowHeightPx = 2400f, contentBottomPx = 0f), 0.01f)
        assertEquals(2160f, chatSheetHeightPx(ChatSheetExpandedFraction, windowHeightPx = 2400f, contentBottomPx = 0f), 0.01f)
        // An inset taller than the window cannot make the sheet taller than the window.
        assertEquals(2400f, chatSheetHeightPx(0.40f, windowHeightPx = 2400f, contentBottomPx = 3000f), 0.01f)
    }
}
