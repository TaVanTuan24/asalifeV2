package io.github.tavantuan24.asalife.overlay

import android.graphics.Rect
import android.view.WindowManager
import io.github.tavantuan24.asalife.domain.overlay.BubbleFreePosition
import io.github.tavantuan24.asalife.domain.overlay.BubbleScreen
import io.github.tavantuan24.asalife.domain.overlay.BubbleInsets
import io.github.tavantuan24.asalife.domain.overlay.BubblePosition
import io.github.tavantuan24.asalife.domain.overlay.BubbleSize
import io.github.tavantuan24.asalife.feature.home.DialogueLineId
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import kotlin.math.roundToInt
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSettings

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestAsaLifeApplication::class, qualifiers = "w360dp-h640dp-mdpi")
class OverlayWindowHostTest {
    @Test
    fun openingAndClosingPanel_keepsTheBubbleAtTheSameCoordinates() {
        withHost { host, screen, bubble, saved ->
            val safe = BubblePosition.bounds(bubble, screen)
            for (size in BubbleSize.entries) {
                host.ui.size = size
                for (position in listOf(BubbleFreePosition(.5f, .5f), BubbleFreePosition(1f, 1f), BubbleFreePosition(0f, 0f))) {
                    host.freePosition = position
                    assertTrue(host.showRemembered())
                    val before = assertNotNull(host.currentParams())
                    val x = before.x
                    val y = before.y
                    val sizePx = size.dp * bubble / BubbleSize.M.dp
                    host.openPanel(DialogueLineId.TAP_1)
                    val panel = assertNotNull(host.panelParams())
                    assertTrue(panel.x >= safe.minX && panel.y >= safe.minY)
                    assertTrue(panel.x + panel.width <= screen.widthPx - screen.insets.right)
                    assertTrue(
                        panel.x + panel.width <= x || panel.x >= x + sizePx || panel.y >= y + sizePx || panel.y < y,
                        "panel should be positioned beside, above or below the bubble",
                    )
                    assertEquals(x, host.currentParams()?.x)
                    assertEquals(y, host.currentParams()?.y)
                    host.closePanel()
                    assertFalse(host.isPanelOpen())
                    assertEquals(position, host.freePosition)
                }
            }
            assertTrue(saved.isEmpty(), "opening and closing the panel must not save placement")
        }
    }

    @Test
    fun releaseFlushesTheQueuedFrame_andCancelRestoresTheLastPosition() {
        withHost { host, screen, bubble, saved ->
            host.freePosition = BubbleFreePosition(.5f, .5f)
            assertTrue(host.showRemembered())
            val start = BubblePosition.restoreFree(host.freePosition, bubble, screen)
            host.openPanel(DialogueLineId.TAP_1)
            host.queueDrag(25f, 15f)
            assertFalse(host.isPanelOpen())
            host.finishDrag()
            assertEquals(listOf(BubblePosition.toFree(start.x + 25, start.y + 15, bubble, screen)), saved)
            val endX = host.currentParams()?.x
            val endY = host.currentParams()?.y
            host.queueDrag(-10f, -5f)
            host.cancelDrag()
            assertEquals(endX, host.currentParams()?.x)
            assertEquals(endY, host.currentParams()?.y)
            host.finishDrag()
            assertEquals(1, saved.size)
        }
    }

    @Test
    fun availablePanelSpace_fitsAllSizesAndEdgesAcrossScreenShapes() {
        val screens = listOf(
            BubbleScreen(360, 640, BubbleInsets(top = 28, bottom = 20)),
            BubbleScreen(411, 891, BubbleInsets(top = 36, bottom = 20)),
            BubbleScreen(640, 360, BubbleInsets(left = 36, top = 20, right = 16, bottom = 20)),
        )
        for (screen in screens) {
            val safe = Rect(screen.insets.left, screen.insets.top, screen.widthPx - screen.insets.right, screen.heightPx - screen.insets.bottom)
            for (size in BubbleSize.entries) {
                for (x in listOf(0f, 0.5f, 1f)) {
                    for (y in listOf(0f, 0.5f, 1f)) {
                        val anchor = BubblePosition.restoreFree(BubbleFreePosition(x, y), size.dp, screen)
                        val panel = assertNotNull(floatingPanelBounds(screen, anchor.x, anchor.y, size.dp, density = 1f))
                        assertTrue(safe.contains(panel))
                        assertFalse(Rect.intersects(panel, Rect(anchor.x, anchor.y, anchor.x + size.dp, anchor.y + size.dp)))
                    }
                }
            }
        }
    }

    private fun withHost(check: (OverlayWindowHost, BubbleScreen, Int, List<BubbleFreePosition>) -> Unit) {
        ShadowSettings.setCanDrawOverlays(true)
        val app = RuntimeEnvironment.getApplication() as TestAsaLifeApplication
        val windowManager = app.getSystemService(WindowManager::class.java)
        val saved = mutableListOf<BubbleFreePosition>()
        val host = OverlayWindowHost(
            context = app,
            windowManager = windowManager,
            lifecycleOwner = OverlayLifecycleOwner(),
            onPlaced = { saved += it },
            onTap = {},
            onAction = {},
        )
        val screen = readBubbleScreen(windowManager, app.resources)
        val bubble = (BubbleSize.M.dp * app.resources.displayMetrics.density).roundToInt()
        try {
            check(host, screen, bubble, saved)
        } finally {
            host.destroy()
        }
    }
}
