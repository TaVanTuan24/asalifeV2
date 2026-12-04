package io.github.tavantuan24.asalife.feature.home

import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import io.github.tavantuan24.asalife.app.components.chatSheetBottomPadPx
import io.github.tavantuan24.asalife.app.components.chatSheetBottomPlacement
import io.github.tavantuan24.asalife.app.components.chatSheetReportedBottomPx
import io.github.tavantuan24.asalife.app.components.chatSheetTopPadPx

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
    fun visibleKeyboard_isNotClampedToASmallerDialogInset() {
        // HyperOS cover: the dialog IME inset is missing and only the nav bar
        // is reported, while the visible frame shows Gboard over the composer.
        assertEquals(
            900,
            chatSheetBottomPadPx(
                reportedBottomPx = 120,
                viewBottomOnScreen = 2400,
                visibleFrameBottom = 1500,
                displayBottom = 2400,
            ),
        )
        assertEquals(
            900,
            chatSheetBottomPadPx(
                reportedBottomPx = 0,
                viewBottomOnScreen = 2400,
                visibleFrameBottom = 1500,
                displayBottom = 2400,
            ),
        )
    }

    @Test
    fun resizedWindow_withShrunkDisplayMetrics_doesNotPadAgain() {
        // maximumWindowMetrics on some HyperOS builds follows the resized window,
        // so the physical gap disappears while the IME inset is still reported.
        assertEquals(
            0,
            chatSheetBottomPadPx(
                reportedBottomPx = 900,
                viewBottomOnScreen = 1500,
                visibleFrameBottom = 1500,
                displayBottom = 1500,
                restingViewBottom = 2400,
            ),
        )
    }

    @Test
    fun partialResize_padsOnlyTheOverlapThatRemains() {
        assertEquals(
            500,
            chatSheetBottomPadPx(
                reportedBottomPx = 900,
                viewBottomOnScreen = 2000,
                visibleFrameBottom = 1500,
                displayBottom = 2400,
                restingViewBottom = 2400,
            ),
        )
    }

    @Test
    fun frameSlop_doesNotHideARealImeInset() {
        // Robolectric and some dialogs measure 1px past the screen (b/193978485).
        // That miss must not replace the keyboard height.
        assertEquals(
            600,
            chatSheetBottomPadPx(
                reportedBottomPx = 600,
                viewBottomOnScreen = 2674,
                visibleFrameBottom = 2673,
                displayBottom = 2673,
                restingViewBottom = 2674,
            ),
        )
        val placed = chatSheetBottomPlacement(
            reportedBottomPx = 600,
            viewBottomOnScreen = 2674,
            visibleFrameBottom = 2673,
            displayBottom = 2673,
            restingViewBottom = 2674,
        )
        assertEquals(0, placed.windowPx)
        assertEquals(600, placed.contentPx)
    }

    @Test
    fun reportedBottom_prefersTheHostImeWhenTheDialogInsetIsZero() {
        assertEquals(900, chatSheetReportedBottomPx(dialogImePx = 0, hostImePx = 900, navigationPx = 120))
        assertEquals(900, chatSheetReportedBottomPx(dialogImePx = 900, hostImePx = 900, navigationPx = 120))
        assertEquals(120, chatSheetReportedBottomPx(dialogImePx = 0, hostImePx = 0, navigationPx = 120))
        assertEquals(0, chatSheetReportedBottomPx(dialogImePx = -4, hostImePx = 0, navigationPx = 0))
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
    fun asaChin_isFoundForTallAndShortStages() {
        val live2d = ChatAsaFigure.Live2D
        // Short stage (keyboard up): the canvas fills the height, chin at 16% of it.
        assertEquals(0.16f * 300f, live2d.chinY(width = 1080f, height = 300f), 0.01f)
        // Tall stage: the canvas fills the width (1440px tall) and is centred, 60px down.
        assertEquals(60f + 0.16f * 1440f, live2d.chinY(width = 1080f, height = 1560f), 0.01f)
        // The sprite stands on the stage's bottom edge at spriteScale: 500/448 here, a 428.6px body.
        val body = 384f * (500f / 448f)
        assertEquals(500f - 0.60f * body, ChatAsaFigure.Sprite.chinY(width = 1080f, height = 500f), 0.05f)
        // A roomy stage snaps to a whole pixel scale (2x), so the chibi is smaller and sits lower.
        assertEquals(1000f - 0.60f * 768f, ChatAsaFigure.Sprite.chinY(width = 1080f, height = 1000f), 0.05f)
    }

    @Test
    fun asaMove_fitsTheHomeStageIntoTheChatArea() {
        val figure = ChatAsaFigure.Live2D
        // Home stage 1080x2064 draws the canvas 1080 wide; a 1080x540 area draws it 405 wide.
        val home = androidx.compose.ui.geometry.Rect(0f, 0f, 1080f, 2064f)
        val area = androidx.compose.ui.geometry.Rect(0f, 280f, 1080f, 820f)
        val move = figure.moveInto(home, area)
        assertEquals(405f / 1080f, move.scale, 0.001f)
        assertEquals(0f, move.dx, 0.01f)
        assertEquals(550f - 1032f, move.dy, 0.01f)
        // Nothing measured yet: Asa stays where she is.
        assertEquals(ChatFigureMove.None, figure.moveInto(androidx.compose.ui.geometry.Rect.Zero, area))
    }

    @Test
    fun asaArea_staysTheTallestStageWhenTheKeyboardOpens() {
        val figure = ChatAsaFigure.Live2D
        // Keyboard closed: stage 1080 wide from y=180 to 1500. Chin at 180 + 0.16 * 1320 = 391.2.
        val open = androidx.compose.ui.geometry.Rect(0f, 180f, 1080f, 1500f)
        val typing = androidx.compose.ui.geometry.Rect(0f, 180f, 1080f, 620f)
        val tallest = tallestStage(tallestStage(null, open), typing)
        assertEquals(open, tallest, "a shorter stage does not replace the tallest")
        assertEquals(open, chatAsaArea(tallest, typing, figure, faceRoom = 66f), "the face clears the box: keep her size")
        // A box reaching up to y=400 would cover her chin: same size, moved up until the chin is 66 above it.
        val squeezed = androidx.compose.ui.geometry.Rect(0f, 180f, 1080f, 400f)
        assertEquals(open.translate(0f, 400f - 66f - (180f + figure.chinY(1080f, 1320f))), chatAsaArea(tallest, squeezed, figure, faceRoom = 66f))
        // Rotation (new width) starts over.
        val wide = androidx.compose.ui.geometry.Rect(0f, 120f, 2400f, 700f)
        assertEquals(wide, tallestStage(tallest, wide))
        assertEquals(wide, chatAsaArea(tallest, wide, figure, faceRoom = 66f))
    }

    @Test
    fun storyBox_capLeavesRoomForTheComposerAndGrowsForACard() {
        assertEquals(220.dp, storyBoxMax(840.dp, hasCard = false))
        assertEquals(320.dp, storyBoxMax(840.dp, hasCard = true))
        assertEquals(276.dp, storyBoxMax(500.dp, hasCard = true), "keyboard up: what is left")
        assertEquals(120.dp, storyBoxMax(300.dp, hasCard = true), "never below the floor")
    }
}
