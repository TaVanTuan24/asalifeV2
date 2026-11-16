package io.github.tavantuan24.asalife.overlay

import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.provider.Settings
import android.util.Log
import android.view.Choreographer
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import io.github.tavantuan24.asalife.R
import io.github.tavantuan24.asalife.app.theme.AsaV2Theme
import io.github.tavantuan24.asalife.domain.overlay.BubbleEdge
import io.github.tavantuan24.asalife.domain.overlay.BubbleFreePosition
import io.github.tavantuan24.asalife.domain.overlay.BubbleInsets
import io.github.tavantuan24.asalife.domain.overlay.BubblePosition
import io.github.tavantuan24.asalife.domain.overlay.BubbleScreen
import io.github.tavantuan24.asalife.domain.overlay.BubbleSize
import io.github.tavantuan24.asalife.domain.overlay.FloatingAsaAppearance
import io.github.tavantuan24.asalife.feature.home.DialogueLineId
import io.github.tavantuan24.asalife.feature.overlay.FloatingAsaBubble
import kotlin.math.roundToInt

class BubbleUiController {
    var size by mutableStateOf(BubbleSize.M)
    var edge by mutableStateOf(BubbleEdge.RIGHT)
    var panelOpen by mutableStateOf(false)
    var line by mutableStateOf<DialogueLineId?>(null)
    var motionAllowed by mutableStateOf(true)
    var appearance by mutableStateOf<FloatingAsaAppearance?>(null)
}

class OverlayWindowHost(
    private val context: Context,
    private val windowManager: WindowManager,
    private val lifecycleOwner: OverlayLifecycleOwner,
    private val onRevoked: () -> Unit,
    private val onPlaced: (BubbleFreePosition) -> Unit,
    private val onTap: () -> Unit,
    private val onAction: (io.github.tavantuan24.asalife.domain.overlay.BubbleQuickAction) -> Unit,
) {
    val ui = BubbleUiController()
    var freePosition: BubbleFreePosition = BubbleFreePosition(
        BubblePosition.legacyXFraction(BubbleEdge.RIGHT),
        BubblePosition.DEFAULT_Y_FRACTION,
    )
    private var view: View? = null
    private var params: WindowManager.LayoutParams? = null
    private var framePosted = false
    private var pendingDx = 0
    private var pendingDy = 0
    private var destroyed = false
    private var lastContentWidth = 0
    private var lastContentHeight = 0
    private var contentExpanded = false
    private var anchorX = 0
    private var anchorY = 0
    private var anchorReady = false
    private val frameCallback = Choreographer.FrameCallback {
        framePosted = false
        val appliedX = pendingDx
        val appliedY = pendingDy
        pendingDx = 0
        pendingDy = 0
        moveBy(appliedX, appliedY)
    }

    fun showRemembered() {
        if (destroyed) return
        if (!Settings.canDrawOverlays(context)) {
            onRevoked()
            return
        }
        val point = BubblePosition.restoreFree(freePosition, bubblePx(), readScreen())
        ui.motionAllowed = true
        ui.edge = edgeFor(freePosition.xFraction)
        show(point.x, point.y)
    }

    fun show(x: Int, y: Int) {
        if (destroyed) return
        if (!Settings.canDrawOverlays(context)) {
            onRevoked()
            return
        }
        val layout = params ?: layoutParams(x, y)
        layout.x = x
        layout.y = y
        if (!contentExpanded) {
            anchorX = x
            anchorY = y
            anchorReady = true
        }
        val existing = view
        if (existing != null) {
            runWindow { windowManager.updateViewLayout(existing, layout) }
            params = layout
            return
        }
        lifecycleOwner.create()
        val created = createView()
        val added = runWindow { windowManager.addView(created, layout) }
        if (!added) return
        view = created
        params = layout
    }

    fun hide() {
        removeFrameCallback()
        ui.motionAllowed = false
        ui.panelOpen = false
        lastContentWidth = 0
        lastContentHeight = 0
        contentExpanded = false
        val current = view ?: return
        runWindow { windowManager.removeView(current) }
        view = null
    }

    fun destroy() {
        destroyed = true
        hide()
        lifecycleOwner.destroy()
    }

    fun relayout() {
        if (destroyed || view == null) return
        if (!Settings.canDrawOverlays(context)) {
            onRevoked()
            return
        }
        val bubble = bubblePx()
        val screen = readScreen()
        val point = BubblePosition.restoreFree(freePosition, bubble, screen)
        anchorX = point.x
        anchorY = point.y
        anchorReady = true
        if (!contentExpanded) {
            show(point.x, point.y)
            return
        }
        val window = BubblePosition.clampExpanded(point.x, point.y, bubble, contentWidth(), contentHeight(), screen)
        show(window.x, window.y)
    }

    fun queueDrag(dx: Float, dy: Float) {
        if (destroyed || view == null) return
        pendingDx += dx.roundToInt()
        pendingDy += dy.roundToInt()
        if (framePosted) return
        framePosted = true
        Choreographer.getInstance().postFrameCallback(frameCallback)
    }

    fun finishDrag() {
        if (destroyed || view == null) return
        val layout = params ?: return
        val screen = readScreen()
        // Save the bubble anchor, not the expanded window. Opening the greeting
        // or quick actions must not call onPlaced or move the stored fraction.
        val size = bubblePx()
        val anchor = if (contentExpanded && anchorReady) {
            val window = BubblePosition.clampExpanded(layout.x, layout.y, size, contentWidth(), contentHeight(), screen)
            show(window.x, window.y)
            BubblePosition.clamp(anchorX, anchorY, size, screen)
        } else {
            val point = BubblePosition.clamp(layout.x, layout.y, size, screen)
            show(point.x, point.y)
            point
        }
        freePosition = BubblePosition.toFree(anchor.x, anchor.y, size, screen)
        ui.edge = edgeFor(freePosition.xFraction)
        onPlaced(freePosition)
    }

    fun isAttached(): Boolean = view != null

    fun currentParams(): WindowManager.LayoutParams? = params

    private fun moveBy(dx: Int, dy: Int) {
        if (destroyed || view == null) return
        val layout = params ?: return
        val screen = readScreen()
        val bubble = bubblePx()
        val beforeX = layout.x
        val beforeY = layout.y
        val point = BubblePosition.clampExpanded(
            layout.x + dx,
            layout.y + dy,
            bubble,
            contentWidth(),
            contentHeight(),
            screen,
        )
        show(point.x, point.y)
        if (contentExpanded && anchorReady) {
            anchorX += point.x - beforeX
            anchorY += point.y - beforeY
        }
    }

    /**
     * Measured size of the overlay, including the greeting and quick actions.
     * Opening or closing that content repositions the window and does not save.
     */
    internal fun noteMeasuredContent(width: Int, height: Int) {
        if (destroyed || width <= 0 || height <= 0) return
        val bubble = bubblePx()
        val expanded = width > bubble + expansionSlop() || height > bubble + expansionSlop()
        if (width == lastContentWidth && height == lastContentHeight && expanded == contentExpanded) return
        val wasExpanded = contentExpanded
        lastContentWidth = width
        lastContentHeight = height
        contentExpanded = expanded
        if (!wasExpanded && !expanded) return
        val layout = params ?: return
        if (view == null) return
        val screen = readScreen()
        if (!expanded) {
            val point = BubblePosition.restoreFree(freePosition, bubble, screen)
            if (layout.x != point.x || layout.y != point.y) show(point.x, point.y)
            return
        }
        if (!anchorReady) {
            anchorX = layout.x
            anchorY = layout.y
            anchorReady = true
        }
        val window = BubblePosition.clampExpanded(layout.x, layout.y, bubble, width, height, screen)
        if (window.x != layout.x || window.y != layout.y) show(window.x, window.y)
    }

    private fun contentWidth(): Int = lastContentWidth.coerceAtLeast(bubblePx())

    private fun contentHeight(): Int = lastContentHeight.coerceAtLeast(bubblePx())

    private fun expansionSlop(): Int {
        val density = context.resources.displayMetrics.density
        return (4f * density).roundToInt().coerceAtLeast(2)
    }

    private fun removeFrameCallback() {
        Choreographer.getInstance().removeFrameCallback(frameCallback)
        framePosted = false
        pendingDx = 0
        pendingDy = 0
    }

    private fun createView(): View {
        val themed = android.view.ContextThemeWrapper(context, R.style.Theme_AsaLife)
        return ComposeView(themed).apply {
            setViewTreeLifecycleOwner(lifecycleOwner)
            setViewTreeViewModelStoreOwner(lifecycleOwner)
            setViewTreeSavedStateRegistryOwner(lifecycleOwner)
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
            )
            setContent { overlayContent() }
            addOnLayoutChangeListener { v, _, _, _, _, oldLeft, oldTop, oldRight, oldBottom ->
                val width = v.width
                val height = v.height
                if (width == oldRight - oldLeft && height == oldBottom - oldTop) return@addOnLayoutChangeListener
                v.post { noteMeasuredContent(width, height) }
            }
        }
    }

    @Composable
    private fun overlayContent() {
        // Follows the system light/dark setting; the in-app theme choice is not read outside the app.
        AsaV2Theme {
            FloatingAsaBubble(
                size = ui.size,
                edge = ui.edge,
                panelOpen = ui.panelOpen,
                line = ui.line,
                motionAllowed = ui.motionAllowed,
                onTap = onTap,
                onDrag = ::queueDrag,
                onDragEnd = ::finishDrag,
                onAction = onAction,
                onGreetingFinished = { ui.line = null },
                appearance = ui.appearance,
                onClosePanel = { ui.panelOpen = false },
            )
        }
    }

    private fun bubblePx(): Int {
        val density = context.resources.displayMetrics.density
        return (ui.size.dp * density).roundToInt().coerceAtLeast(1)
    }

    private fun readScreen(): BubbleScreen = readBubbleScreen(windowManager, context.resources)

    private fun layoutParams(x: Int, y: Int): WindowManager.LayoutParams =
        WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            OVERLAY_FLAGS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            this.x = x
            this.y = y
        }

    private inline fun runWindow(block: () -> Unit): Boolean {
        val result = runCatching(block)
        val error = result.exceptionOrNull() ?: return true
        if (error is WindowManager.BadTokenException || error is IllegalArgumentException || error is SecurityException) {
            Log.i(FloatingAsaHub.TAG, "window operation skipped: ${error.javaClass.simpleName}")
            return false
        }
        Log.i(FloatingAsaHub.TAG, "window operation failed: ${error.javaClass.simpleName}")
        return false
    }

    private fun edgeFor(xFraction: Float): BubbleEdge =
        if (xFraction >= 0.5f) BubbleEdge.RIGHT else BubbleEdge.LEFT

    companion object {
        const val OVERLAY_FLAGS: Int =
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
    }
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
