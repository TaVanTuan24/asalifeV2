package io.github.tavantuan24.asalife.overlay

import android.content.Context
import android.graphics.PixelFormat
import android.graphics.Rect
import android.os.Build
import android.provider.Settings
import android.util.Log
import android.view.Choreographer
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.dp
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import io.github.tavantuan24.asalife.R
import io.github.tavantuan24.asalife.app.theme.AsaV2Theme
import io.github.tavantuan24.asalife.domain.overlay.BubbleFreePosition
import io.github.tavantuan24.asalife.domain.overlay.BubbleInsets
import io.github.tavantuan24.asalife.domain.overlay.BubblePosition
import io.github.tavantuan24.asalife.domain.overlay.BubbleQuickAction
import io.github.tavantuan24.asalife.domain.overlay.BubbleScreen
import io.github.tavantuan24.asalife.domain.overlay.BubbleSize
import io.github.tavantuan24.asalife.domain.overlay.FloatingAsaAppearance
import io.github.tavantuan24.asalife.feature.home.DialogueLineId
import io.github.tavantuan24.asalife.feature.onboarding.rememberReducedMotion
import io.github.tavantuan24.asalife.feature.overlay.FloatingAsaBubble
import io.github.tavantuan24.asalife.feature.overlay.QuickActionsPanel
import kotlin.math.roundToInt

class BubbleUiController {
    var size by mutableStateOf(BubbleSize.M)
    var appearance by mutableStateOf<FloatingAsaAppearance?>(null)
}

class OverlayWindowHost(
    private val context: Context,
    private val windowManager: WindowManager,
    private val lifecycleOwner: OverlayLifecycleOwner,
    private val onPlaced: (BubbleFreePosition) -> Unit,
    private val onTap: () -> Unit,
    private val onAction: (BubbleQuickAction) -> Unit,
    private val onWindowFailure: () -> Unit = {},
) {
    val ui = BubbleUiController()
    var freePosition = BubbleFreePosition(1f, BubblePosition.DEFAULT_Y_FRACTION)

    private var bubbleView: View? = null
    private var panelView: View? = null
    private var panelHeightLimit by mutableStateOf(0.dp)
    private var destroyed = false
    private var dragging = false
    private var pendingDx = 0f
    private var pendingDy = 0f
    private var framePosted = false
    private val frameCallback = Choreographer.FrameCallback { applyPendingDrag() }

    fun showRemembered(): Boolean {
        val point = BubblePosition.restoreFree(freePosition, bubblePx(), readScreen())
        return show(point.x, point.y)
    }

    internal fun show(x: Int, y: Int): Boolean {
        if (destroyed || !Settings.canDrawOverlays(context)) return false
        val existing = bubbleView
        if (existing != null) {
            val params = currentParams() ?: return false
            params.x = x
            params.y = y
            return runWindow { windowManager.updateViewLayout(existing, params) }
        }
        lifecycleOwner.create()
        val created = createView {
            AsaV2Theme {
                FloatingAsaBubble(
                    size = ui.size,
                    motionAllowed = !rememberReducedMotion(),
                    onTap = onTap,
                    onDragStart = ::startDrag,
                    onDrag = ::queueDrag,
                    onDragEnd = ::finishDrag,
                    onDragCancel = ::cancelDrag,
                    appearance = ui.appearance,
                )
            }
        }
        if (!runWindow { windowManager.addView(created, layoutParams(x, y)) }) {
            created.disposeComposition()
            return false
        }
        bubbleView = created
        return true
    }

    fun hide() {
        closePanel()
        resetDrag()
        val current = bubbleView ?: return
        bubbleView = null
        runWindow { windowManager.removeView(current) }
    }

    fun destroy() {
        destroyed = true
        hide()
        lifecycleOwner.destroy()
    }

    fun relayout(): Boolean {
        if (bubbleView == null) return true
        resetDrag()
        if (!showRemembered()) return false
        layoutPanel()
        return true
    }

    private fun startDrag() {
        if (bubbleView == null) return
        dragging = true
        closePanel()
    }

    fun queueDrag(dx: Float, dy: Float) {
        if (bubbleView == null) return
        if (!dragging) startDrag()
        pendingDx += dx
        pendingDy += dy
        if (framePosted) return
        framePosted = true
        Choreographer.getInstance().postFrameCallback(frameCallback)
    }

    fun finishDrag() {
        if (!dragging) return
        Choreographer.getInstance().removeFrameCallback(frameCallback)
        applyPendingDrag()
        val layout = currentParams()
        resetDrag()
        if (layout == null) return
        freePosition = BubblePosition.toFree(layout.x, layout.y, bubblePx(), readScreen())
        onPlaced(freePosition)
    }

    internal fun cancelDrag() {
        if (!dragging) return
        resetDrag()
        if (bubbleView != null && !showRemembered()) onWindowFailure()
    }

    private fun applyPendingDrag() {
        framePosted = false
        val dx = pendingDx.roundToInt()
        val dy = pendingDy.roundToInt()
        pendingDx -= dx
        pendingDy -= dy
        val params = currentParams() ?: return
        if (dx == 0 && dy == 0) return
        val point = BubblePosition.clamp(params.x + dx, params.y + dy, bubblePx(), readScreen())
        if (!show(point.x, point.y)) onWindowFailure()
    }

    private fun resetDrag() {
        Choreographer.getInstance().removeFrameCallback(frameCallback)
        framePosted = false
        dragging = false
        pendingDx = 0f
        pendingDy = 0f
    }

    fun isAttached(): Boolean = bubbleView != null
    fun isPanelOpen(): Boolean = panelView != null
    fun currentParams(): WindowManager.LayoutParams? = bubbleView?.layoutParams as? WindowManager.LayoutParams
    internal fun panelParams(): WindowManager.LayoutParams? = panelView?.layoutParams as? WindowManager.LayoutParams

    fun openPanel(line: DialogueLineId) {
        val bounds = availablePanelBounds() ?: return
        if (isPanelOpen() || dragging) return
        val params = layoutParams(bounds.left, bounds.top).also { placePanel(it, bounds) }
        val created = createView {
            AsaV2Theme {
                QuickActionsPanel(
                    onAction = onAction,
                    modifier = Modifier.heightIn(max = panelHeightLimit),
                    onClose = ::closePanel,
                    greeting = line,
                )
            }
        }
        if (runWindow { windowManager.addView(created, params) }) {
            panelView = created
        } else {
            created.disposeComposition()
        }
    }

    fun closePanel() {
        val panel = panelView ?: return
        panelView = null
        runWindow { windowManager.removeView(panel) }
    }

    private fun layoutPanel() {
        val panel = panelView ?: return
        val params = panelParams() ?: return
        val bounds = availablePanelBounds()
        if (bounds == null) {
            closePanel()
            return
        }
        placePanel(params, bounds)
        if (!runWindow { windowManager.updateViewLayout(panel, params) }) closePanel()
    }

    private fun placePanel(params: WindowManager.LayoutParams, bounds: Rect) {
        // Reserve space before drawing so the targets stay put as text is measured.
        val height = bounds.height().coerceAtMost((280 * density()).roundToInt())
        val bubbleY = currentParams()?.y ?: bounds.top
        panelHeightLimit = (height / density()).dp
        params.x = bounds.left
        params.y = bubbleY.coerceIn(bounds.top, bounds.bottom - height)
        params.width = bounds.width()
    }

    private fun availablePanelBounds(): Rect? {
        val params = currentParams() ?: return null
        return floatingPanelBounds(readScreen(), params.x, params.y, bubblePx(), density())
    }

    private fun createView(content: @Composable () -> Unit): ComposeView =
        ComposeView(android.view.ContextThemeWrapper(context, R.style.Theme_AsaLife)).apply {
            id = View.generateViewId()
            setViewTreeLifecycleOwner(lifecycleOwner)
            setViewTreeViewModelStoreOwner(lifecycleOwner)
            setViewTreeSavedStateRegistryOwner(lifecycleOwner)
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setContent(content)
        }

    private fun density(): Float = context.resources.displayMetrics.density
    private fun bubblePx(): Int = (ui.size.dp * density()).roundToInt().coerceAtLeast(1)
    private fun readScreen(): BubbleScreen = readBubbleScreen(windowManager, context.resources)

    private fun layoutParams(x: Int, y: Int): WindowManager.LayoutParams =
        WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            OVERLAY_FLAGS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.LEFT
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                // The positions already account for system bars and cutouts.
                flags = flags or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                setFitInsetsTypes(0)
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            }
            this.x = x
            this.y = y
        }

    private inline fun runWindow(block: () -> Unit): Boolean = try {
        block()
        true
    } catch (error: RuntimeException) {
        Log.i(FloatingAsaHub.TAG, "Window operation failed", error)
        false
    }

    companion object {
        const val OVERLAY_FLAGS: Int =
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
    }
}

internal fun floatingPanelBounds(screen: BubbleScreen, bubbleX: Int, bubbleY: Int, bubble: Int, density: Float): Rect? {
    val safe = Rect(
        screen.insets.left,
        screen.insets.top,
        screen.widthPx - screen.insets.right,
        screen.heightPx - screen.insets.bottom,
    )
    val gap = (4 * density).roundToInt()
    val preferred = (220 * density).roundToInt()
    val maxWidth = (280 * density).roundToInt()
    val left = Rect(safe.left, safe.top, (bubbleX - gap).coerceAtLeast(safe.left), safe.bottom)
    val right = Rect((bubbleX + bubble + gap).coerceAtMost(safe.right), safe.top, safe.right, safe.bottom)
    val above = Rect(safe.left, safe.top, safe.right, (bubbleY - gap).coerceAtLeast(safe.top))
    val below = Rect(safe.left, (bubbleY + bubble + gap).coerceAtMost(safe.bottom), safe.right, safe.bottom)
    val side = if (left.width() >= right.width()) left else right
    val vertical = if (above.height() >= below.height()) above else below
    val area = when {
        side.width() >= preferred -> side
        vertical.height() >= (144 * density).roundToInt() -> vertical
        else -> if (side.width() * side.height() >= vertical.width() * vertical.height()) side else vertical
    }
    if (area.width() < (96 * density).roundToInt() || area.height() < (48 * density).roundToInt()) return null
    val width = area.width().coerceAtMost(maxWidth)
    val x = when (area) {
        left -> area.right - width
        right -> area.left
        else -> (bubbleX + (bubble - width) / 2).coerceIn(area.left, area.right - width)
    }
    return Rect(x, area.top, x + width, area.bottom)
}

internal fun readBubbleScreen(windowManager: WindowManager, resources: android.content.res.Resources): BubbleScreen {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        val metrics = windowManager.currentWindowMetrics
        val bounds = metrics.bounds
        val insets = metrics.windowInsets.getInsetsIgnoringVisibility(
            android.view.WindowInsets.Type.systemBars() or android.view.WindowInsets.Type.displayCutout(),
        )
        return BubbleScreen(
            widthPx = bounds.width(),
            heightPx = bounds.height(),
            insets = BubbleInsets(insets.left, insets.top, insets.right, insets.bottom),
        )
    }
    @Suppress("DEPRECATION")
    val display = windowManager.defaultDisplay
    val point = android.graphics.Point()
    @Suppress("DEPRECATION")
    display.getRealSize(point)
    val statusId = resources.getIdentifier("status_bar_height", "dimen", "android")
    val status = if (statusId > 0) resources.getDimensionPixelSize(statusId) else 0
    val navId = resources.getIdentifier("navigation_bar_height", "dimen", "android")
    val nav = if (navId > 0) resources.getDimensionPixelSize(navId) else 0
    return BubbleScreen(point.x, point.y, BubbleInsets(top = status, bottom = nav))
}
