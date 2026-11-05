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
import io.github.tavantuan24.asalife.app.theme.AsaTheme
import io.github.tavantuan24.asalife.domain.overlay.BubbleEdge
import io.github.tavantuan24.asalife.domain.overlay.BubbleFreePosition
import io.github.tavantuan24.asalife.domain.overlay.BubbleInsets
import io.github.tavantuan24.asalife.domain.overlay.BubblePosition
import io.github.tavantuan24.asalife.domain.overlay.BubbleScreen
import io.github.tavantuan24.asalife.domain.overlay.BubbleSize
import io.github.tavantuan24.asalife.feature.home.DialogueLineId
import io.github.tavantuan24.asalife.feature.overlay.FloatingAsaBubble
import kotlin.math.roundToInt

class BubbleUiController {
    var size by mutableStateOf(BubbleSize.M)
    var edge by mutableStateOf(BubbleEdge.RIGHT)
    var panelOpen by mutableStateOf(false)
    var line by mutableStateOf<DialogueLineId?>(null)
    var motionAllowed by mutableStateOf(true)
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
        val point = BubblePosition.restoreFree(freePosition, bubblePx(), readScreen())
        show(point.x, point.y)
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
        // The window can be wider than the bubble while the greeting or quick
        // actions are open. Save and restore against the bubble size so a later
        // relayout does not treat the panel width as the bubble.
        val size = bubblePx()
        val point = BubblePosition.clamp(layout.x, layout.y, size, screen)
        show(point.x, point.y)
        freePosition = BubblePosition.toFree(point.x, point.y, size, screen)
        ui.edge = edgeFor(freePosition.xFraction)
        onPlaced(freePosition)
    }

    fun isAttached(): Boolean = view != null

    fun currentParams(): WindowManager.LayoutParams? = params

    private fun moveBy(dx: Int, dy: Int) {
        if (destroyed || view == null) return
        val layout = params ?: return
        val screen = readScreen()
        val size = bubblePx()
        val point = BubblePosition.clamp(layout.x + dx, layout.y + dy, size, screen)
        show(point.x, point.y)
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
        }
    }

    @Composable
    private fun overlayContent() {
        AsaTheme {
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
