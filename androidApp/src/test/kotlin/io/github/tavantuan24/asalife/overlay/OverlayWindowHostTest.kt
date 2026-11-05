package io.github.tavantuan24.asalife.overlay

import android.os.Looper
import android.view.WindowManager
import io.github.tavantuan24.asalife.domain.overlay.BubbleFreePosition
import io.github.tavantuan24.asalife.domain.overlay.BubblePosition
import io.github.tavantuan24.asalife.domain.overlay.BubbleSize
import io.github.tavantuan24.asalife.feature.home.DialogueLineId
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import kotlin.math.roundToInt
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSettings

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestAsaLifeApplication::class, qualifiers = "w360dp-h640dp-mdpi")
class OverlayWindowHostTest {
    @Test
    fun panelNearTheRightEdge_keepsTheWindowOnScreen_withoutSaving() {
        ShadowSettings.setCanDrawOverlays(true)
        val app = RuntimeEnvironment.getApplication() as TestAsaLifeApplication
        val windowManager = app.getSystemService(WindowManager::class.java)
        var placements = 0
        val host = OverlayWindowHost(
            context = app,
            windowManager = windowManager,
            lifecycleOwner = OverlayLifecycleOwner(),
            onRevoked = {},
            onPlaced = { placements += 1 },
            onTap = {},
            onAction = {},
        )
        val screen = readBubbleScreen(windowManager, app.resources)
        val bubble = (BubbleSize.M.dp * app.resources.displayMetrics.density).roundToInt().coerceAtLeast(1)
        host.freePosition = BubbleFreePosition(1f, 1f)
        host.showRemembered()
        shadowOf(Looper.getMainLooper()).idle()
        repeat(6) {
            host.queueDrag(120f, 80f)
            shadowOf(Looper.getMainLooper()).idle()
        }
        host.finishDrag()
        val placementsAfterDrag = placements
        val saved = host.freePosition
        assertTrue(placementsAfterDrag >= 1)
        val edgeX = host.currentParams()!!.x
        val edgeY = host.currentParams()!!.y
        val safeWidth = screen.widthPx - screen.insets.left - screen.insets.right
        val safeHeight = screen.heightPx - screen.insets.top - screen.insets.bottom
        val contentW = (bubble + 180).coerceAtMost(safeWidth)
        val contentH = (bubble + 140).coerceAtMost(safeHeight)
        assertTrue(edgeX + contentW > screen.widthPx - screen.insets.right)
        assertTrue(edgeY + contentH > screen.heightPx - screen.insets.bottom)

        host.ui.panelOpen = true
        host.ui.line = DialogueLineId.TAP_1
        shadowOf(Looper.getMainLooper()).idle()
        host.noteMeasuredContent(contentW, contentH)
        val opened = host.currentParams()!!
        assertTrue(opened.x >= screen.insets.left)
        assertTrue(opened.y >= screen.insets.top)
        assertTrue(opened.x + contentW <= screen.widthPx - screen.insets.right)
        assertTrue(opened.y + contentH <= screen.heightPx - screen.insets.bottom)
        assertTrue(opened.x < edgeX)
        assertTrue(opened.y < edgeY)
        assertEquals(placementsAfterDrag, placements)
        assertEquals(saved, host.freePosition)

        host.ui.panelOpen = false
        host.ui.line = null
        host.noteMeasuredContent(bubble, bubble)
        val restored = BubblePosition.restoreFree(saved, bubble, screen)
        val closed = host.currentParams()!!
        assertEquals(restored.x, closed.x)
        assertEquals(restored.y, closed.y)
        assertEquals(placementsAfterDrag, placements)
        host.destroy()
        shadowOf(Looper.getMainLooper()).idle()
    }
}
