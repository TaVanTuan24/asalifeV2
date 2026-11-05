package io.github.tavantuan24.asalife.domain.overlay

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BubblePositionTest {
    @Test
    fun corners_areClampedInsideTheScreen() {
        val screen = BubbleScreen(100, 200)
        assertEquals(BubblePoint(0, 0), BubblePosition.clamp(-40, -10, 10, screen))
        assertEquals(BubblePoint(90, 190), BubblePosition.clamp(10_000, 10_000, 10, screen))
    }

    @Test
    fun cutoutInsets_keepTheBubbleInTheSafeArea() {
        val screen = BubbleScreen(
            widthPx = 200,
            heightPx = 400,
            insets = BubbleInsets(left = 20, top = 30, right = 10, bottom = 40),
        )
        assertEquals(BubblePoint(20, 30), BubblePosition.clamp(0, 0, 10, screen))
        assertEquals(BubblePoint(180, 350), BubblePosition.clamp(999, 999, 10, screen))
    }

    @Test
    fun snap_picksTheNearestEdgeAndARelativeHeight() {
        val screen = BubbleScreen(200, 400, BubbleInsets(top = 40, bottom = 40))
        val left = BubblePosition.snapToEdge(0, 40, 20, screen)
        assertEquals(BubbleEdge.LEFT, left.edge)
        assertEquals(0f, left.yFraction)
        val right = BubblePosition.snapToEdge(180, 340, 20, screen)
        assertEquals(BubbleEdge.RIGHT, right.edge)
        assertEquals(1f, right.yFraction)
    }

    @Test
    fun landscapeAnchor_restoresInsideAPortraitSafeArea() {
        val landscape = BubbleScreen(800, 400, BubbleInsets(left = 48, right = 48, top = 12, bottom = 12))
        val saved = BubblePosition.snapToEdge(700, 300, 96, landscape)
        assertEquals(BubbleEdge.RIGHT, saved.edge)
        val portrait = BubbleScreen(400, 800, BubbleInsets(top = 80, bottom = 48, left = 0, right = 0))
        val restored = BubblePosition.restore(saved, 96, portrait)
        val box = BubblePosition.bounds(96, portrait)
        assertTrue(restored.x in box.minX..box.maxX)
        assertTrue(restored.y in box.minY..box.maxY)
        assertEquals(box.maxX, restored.x)
    }

    @Test
    fun yFractionZeroAndOne_useTheSafeVerticalEdges() {
        val screen = BubbleScreen(200, 400, BubbleInsets(top = 10, bottom = 20))
        val top = BubblePosition.restore(BubbleAnchor(BubbleEdge.LEFT, 0f), 20, screen)
        val bottom = BubblePosition.restore(BubbleAnchor(BubbleEdge.RIGHT, 1f), 20, screen)
        assertEquals(BubblePoint(0, 10), top)
        assertEquals(BubblePoint(180, 360), bottom)
        val overflow = BubblePosition.restore(BubbleAnchor(BubbleEdge.RIGHT, 4f), 20, screen)
        val underflow = BubblePosition.restore(BubbleAnchor(BubbleEdge.LEFT, -2f), 20, screen)
        assertEquals(bottom, overflow)
        assertEquals(top.y, underflow.y)
    }

    @Test
    fun largeBubbleOnASmallScreen_staysOnScreen() {
        val tiny = BubbleScreen(50, 40)
        assertEquals(BubblePoint(0, 0), BubblePosition.clamp(10, 10, 128, tiny))
        assertEquals(BubblePoint(0, 0), BubblePosition.restore(BubbleAnchor(BubbleEdge.RIGHT, 1f), 128, tiny))
        val almost = BubbleScreen(100, 80)
        val point = BubblePosition.restore(BubbleAnchor(BubbleEdge.RIGHT, 1f), 128, almost)
        assertEquals(BubblePoint(0, 0), point)
    }

    @Test
    fun sizeLarge_onAScreenSmallerThanTheSafeArea_usesTheScreen() {
        val screen = BubbleScreen(100, 100, BubbleInsets(40, 40, 40, 40))
        val restored = BubblePosition.restore(BubbleAnchor(BubbleEdge.RIGHT, 1f), 80, screen)
        val box = BubblePosition.bounds(80, screen)
        assertEquals(0, box.minX)
        assertEquals(20, box.maxX)
        assertTrue(restored.x in box.minX..box.maxX)
        assertTrue(restored.y in box.minY..box.maxY)
        assertEquals(box.maxX, restored.x)
        assertEquals(box.maxY, restored.y)
    }

    @Test
    fun changingSize_keepsTheSavedEdge() {
        val screen = BubbleScreen(400, 800, BubbleInsets(top = 24, bottom = 24))
        val anchor = BubbleAnchor(BubbleEdge.LEFT, 0.25f)
        val medium = BubblePosition.restore(anchor, BubbleSize.M.dp, screen)
        val large = BubblePosition.restore(anchor, BubbleSize.L.dp, screen)
        assertEquals(0, medium.x)
        assertEquals(0, large.x)
        assertTrue(medium.y >= screen.insets.top)
        assertTrue(large.y >= screen.insets.top)
        val right = BubblePosition.restore(anchor.copy(edge = BubbleEdge.RIGHT), BubbleSize.L.dp, screen)
        assertEquals(screen.widthPx - BubbleSize.L.dp, right.x)
    }

    @Test
    fun freeRoundTrip_keepsAPointInsideTheSafeArea() {
        val screen = BubbleScreen(400, 800, BubbleInsets(left = 10, top = 20, right = 12, bottom = 30))
        val saved = BubblePosition.toFree(120, 300, 40, screen)
        val restored = BubblePosition.restoreFree(saved, 40, screen)
        assertEquals(BubblePoint(120, 300), restored)
    }

    @Test
    fun freePosition_staysInsideAfterRotationAndCutout() {
        val landscape = BubbleScreen(800, 400, BubbleInsets(left = 48, right = 48, top = 12, bottom = 12))
        val saved = BubblePosition.toFree(500, 180, 96, landscape)
        val portrait = BubbleScreen(400, 800, BubbleInsets(top = 80, bottom = 48, left = 8, right = 8))
        val restored = BubblePosition.restoreFree(saved, 96, portrait)
        val box = BubblePosition.bounds(96, portrait)
        assertTrue(restored.x in box.minX..box.maxX)
        assertTrue(restored.y in box.minY..box.maxY)
    }

    @Test
    fun legacyEdge_mapsLeftToZeroAndRightToOne() {
        assertEquals(0f, BubblePosition.legacyXFraction(BubbleEdge.LEFT))
        assertEquals(1f, BubblePosition.legacyXFraction(BubbleEdge.RIGHT))
        val screen = BubbleScreen(200, 400, BubbleInsets(top = 10, bottom = 20))
        val fromRight = BubblePosition.restoreFree(BubbleFreePosition(1f, 0.3f), 20, screen)
        assertEquals(180, fromRight.x)
        assertTrue(fromRight.y in 10..360)
    }

    @Test
    fun expandedOnTheRight_staysInsideTheCutout() {
        val screen = BubbleScreen(360, 640, BubbleInsets(left = 8, top = 24, right = 12, bottom = 16))
        val bubble = BubbleSize.L.dp
        val collapsed = BubblePosition.clamp(10_000, 10_000, bubble, screen)
        val contentW = bubble + 160
        val contentH = bubble + 96
        val placed = BubblePosition.clampExpanded(
            collapsed.x,
            collapsed.y,
            bubble,
            contentW,
            contentH,
            screen,
        )
        assertTrue(placed.x >= screen.insets.left)
        assertTrue(placed.y >= screen.insets.top)
        assertTrue(placed.x + contentW <= screen.widthPx - screen.insets.right)
        assertTrue(placed.y + contentH <= screen.heightPx - screen.insets.bottom)
        assertTrue(placed.x < collapsed.x)
        assertTrue(placed.y < collapsed.y)
    }

    @Test
    fun expandedOnTheLeft_keepsTheOriginWhenThePanelFits() {
        val screen = BubbleScreen(360, 640, BubbleInsets(left = 8, top = 24, right = 12, bottom = 16))
        val bubble = BubbleSize.L.dp
        val collapsed = BubblePosition.clamp(0, 40, bubble, screen)
        val contentW = bubble + 80
        val contentH = bubble + 40
        val placed = BubblePosition.clampExpanded(
            collapsed.x,
            collapsed.y,
            bubble,
            contentW,
            contentH,
            screen,
        )
        assertEquals(collapsed, placed)
        assertTrue(placed.x + contentW <= screen.widthPx - screen.insets.right)
        assertTrue(placed.y + contentH <= screen.heightPx - screen.insets.bottom)
    }

    @Test
    fun expandedContent_matchesBubbleClampWhenItIsTheBubble() {
        val screen = BubbleScreen(360, 640, BubbleInsets(left = 4, top = 8, right = 6, bottom = 10))
        val bubble = BubbleSize.L.dp
        assertEquals(
            BubblePosition.clamp(12, 20, bubble, screen),
            BubblePosition.clampExpanded(12, 20, bubble, bubble, bubble, screen),
        )
        assertEquals(
            BubblePosition.clamp(-4, 900, bubble, screen),
            BubblePosition.clampExpanded(-4, 900, bubble, 0, 0, screen),
        )
    }

    @Test
    fun sizeLarge_freePositionOnASmallScreen_staysOnScreen() {
        val tiny = BubbleScreen(80, 70, BubbleInsets(10, 10, 10, 10))
        val saved = BubblePosition.toFree(40, 40, BubbleSize.L.dp, tiny)
        val restored = BubblePosition.restoreFree(saved, BubbleSize.L.dp, tiny)
        val box = BubblePosition.bounds(BubbleSize.L.dp, tiny)
        assertTrue(restored.x in box.minX..box.maxX)
        assertTrue(restored.y in box.minY..box.maxY)
    }
}
