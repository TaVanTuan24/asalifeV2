package io.github.tavantuan24.asalife.wallpaper

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Paint
import android.graphics.RectF
import android.opengl.EGL14
import android.opengl.EGLSurface
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.os.Trace
import android.util.Log
import android.view.Surface
import io.github.tavantuan24.asalife.R
import io.github.tavantuan24.asalife.app.components.isReducedMotion
import io.github.tavantuan24.asalife.live2d.AsaLive2DModel
import io.github.tavantuan24.asalife.live2d.AsaLive2DRenderer
import io.github.tavantuan24.asalife.live2d.Live2DCore
import io.github.tavantuan24.asalife.live2d.Live2DEglContext
import io.github.tavantuan24.asalife.live2d.Live2DEglException
import io.github.tavantuan24.asalife.platform.Live2DModelRegistry
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Each engine supplies its own surface. Cubism's process-wide GL resources share one context. */
internal class WallpaperRendering(
    private val context: Context,
    private val models: WallpaperModelStore,
) {
    private val thread = HandlerThread("AsaWallpaperGL").apply { start() }
    private val handler = Handler(thread.looper)
    private val egl = Live2DEglContext()
    private val targets = LinkedHashSet<WallpaperTarget>()
    private val stillBitmap by lazy { BitmapFactory.decodeResource(context.resources, R.drawable.widget_asa_idle) }
    private val stillPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val backdrop = WallpaperBackdrop(context.assets)
    private var interactive = false
    private var modelId = WallpaperModelStore.BASE_MODEL
    private var renderer: AsaLive2DRenderer? = null
    private var loadedId: String? = null
    private var attemptedId: String? = null
    private var viewportWidth = 0
    private var viewportHeight = 0
    private var motionPaused = true
    private var nextFrameAt = 0L
    private var frameQueued = false
    private var recoveringContext = false
    private var gpuOutOfMemory = false
    private var reducedMotion = false
    private var locked = true
    private var stillFrameDrawn = false
    private var wavePending = false
    @Volatile private var closed = false

    /**
     * Asa moves only on the lock screen or in the picker preview, and never under reduced motion.
     * A wave still running at unlock finishes first, so she does not freeze with her arm up.
     */
    private val holdStill: Boolean
        get() = reducedMotion ||
            (!locked && targets.none { it.preview && it.visible } && renderer?.isReacting() != true)

    private val frame = Runnable {
        frameQueued = false
        nextFrameAt = SystemClock.uptimeMillis() + FRAME_INTERVAL_MS
        Trace.beginSection("AsaWallpaper.drawFrame")
        try {
            renderFrame()
        } finally {
            Trace.endSection()
        }
        // A still pose is drawn once and kept until the next state change.
        stillFrameDrawn = holdStill && !recoveringContext
        scheduleFrame()
    }

    fun setScreen(interactive: Boolean, locked: Boolean) = update {
        // Asa greets each time the screen turns on to the lock screen.
        if (interactive && !this.interactive && locked) wavePending = true
        this.interactive = interactive
        this.locked = locked
        reducedMotion = isReducedMotion(context)
    }

    fun reloadModel() = update { modelId = models.readId() }

    fun setVisible(target: WallpaperTarget, visible: Boolean) = update { target.visible = visible }

    fun resize(target: WallpaperTarget, surface: Surface, width: Int, height: Int) = update {
        if (target.surface !== surface) {
            closeWindow(target)
            target.useStill = false
        }
        target.surface = surface
        target.width = width
        target.height = height
        target.stillDrawn = false
        targets.add(target)
    }

    fun redraw(target: WallpaperTarget) {
        runAndWait {
            // WindowManager finishes the draw transaction as soon as this callback returns.
            if (interactive && target.hasSurface()) {
                if (target.useStill) drawStill(target) else presentRedraw(target)
            }
            scheduleFrame()
        }
    }

    fun detach(target: WallpaperTarget) {
        // SurfaceHolder owns this Surface. Finish any swap before the callback returns. If a model load
        // outlasts the wait, the late swap on the abandoned surface fails and falls back like any EGL error.
        runAndWait {
            closeWindow(target)
            targets.remove(target)
            target.surface = null
            target.useStill = false
            target.stillDrawn = false
            if (targets.isEmpty()) {
                releaseGraphics()
                recoveringContext = false
            }
            scheduleFrame()
        }
    }

    fun close() {
        runAndWait {
            handler.removeCallbacks(frame)
            releaseGraphics()
            targets.clear()
        }
        closed = true
        // Lets the release above still run if the wait gave up behind a model load.
        thread.quitSafely()
    }

    private fun update(change: () -> Unit) {
        if (closed) return
        handler.post {
            change()
            stillFrameDrawn = false
            scheduleFrame()
        }
    }

    private fun runAndWait(action: () -> Unit) {
        if (closed) return
        val finished = CountDownLatch(1)
        if (!handler.post {
                try {
                    action()
                } finally {
                    finished.countDown()
                }
            }) return
        // A model load holds the GL thread for seconds. Waiting past the broadcast timeout gets this
        // process killed for ANR, and the system then drops Asa for the built-in wallpaper.
        val deadline = SystemClock.uptimeMillis() + MAIN_THREAD_WAIT_MS
        var interrupted = false
        while (thread.isAlive) {
            val left = deadline - SystemClock.uptimeMillis()
            if (left <= 0) {
                Log.w(TAG, "Wallpaper GL thread is busy; not waiting any longer")
                break
            }
            try {
                if (finished.await(left, TimeUnit.MILLISECONDS)) break
            } catch (_: InterruptedException) {
                interrupted = true
            }
        }
        if (interrupted) Thread.currentThread().interrupt()
    }

    private fun scheduleFrame() {
        val hasFrame = interactive && !stillFrameDrawn && targets.any { it.canDraw() }
        if (!hasFrame) {
            handler.removeCallbacks(frame)
            frameQueued = false
            motionPaused = true
            return
        }
        if (frameQueued) return
        frameQueued = handler.postAtTime(frame, maxOf(SystemClock.uptimeMillis(), nextFrameAt))
    }

    private fun renderFrame() {
        if (!interactive) return
        var advanceMotion = !holdStill
        for (target in targets) {
            if (!target.canDraw()) continue
            if (target.useStill) {
                drawStill(target)
                continue
            }
            try {
                if (drawLive(target, advanceMotion)) {
                    advanceMotion = false
                    recoveringContext = false
                } else {
                    drawStill(target)
                }
            } catch (error: AsaLive2DModel.GlOutOfMemoryException) {
                Log.w(TAG, "Wallpaper ran out of GPU memory", error)
                gpuOutOfMemory = true
                abandonGpu()
                drawStill(target)
            } catch (error: Live2DEglException) {
                Log.w(TAG, "Unable to render the wallpaper surface", error)
                if (error.code == EGL14.EGL_CONTEXT_LOST && !recoveringContext) {
                    recoveringContext = true
                    releaseGraphics()
                    return
                }
                if (!egl.hasContext()) releaseGraphics()
                drawStill(target)
            } catch (error: RuntimeException) {
                Log.w(TAG, "Unable to access the wallpaper surface", error)
                drawStill(target)
            }
        }
    }

    private fun drawLive(target: WallpaperTarget, advanceMotion: Boolean): Boolean {
        if (gpuOutOfMemory) return false // the still frame, until the engine is recreated
        val window = makeWindowCurrent(target)

        if (attemptedId != modelId) {
            releaseModel()
            attemptedId = modelId
            if (!loadModel(modelId) && !abandonGpu() && modelId != WallpaperModelStore.BASE_MODEL) {
                loadModel(WallpaperModelStore.BASE_MODEL)
            }
        }
        if (abandonGpu()) return false
        var current = renderer ?: return false
        if (wavePending) {
            wavePending = false
            if (!reducedMotion) current.playWave()
        }
        if (!drawModel(current, target, advanceMotion)) {
            val wasBase = loadedId == WallpaperModelStore.BASE_MODEL
            releaseModel()
            if (abandonGpu() || wasBase || !loadModel(WallpaperModelStore.BASE_MODEL)) return false
            current = checkNotNull(renderer)
            if (!drawModel(current, target, advanceMotion)) {
                if (!abandonGpu()) releaseModel() // the base atlas uploads on this first sized draw
                return false
            }
        }
        egl.swap(window)
        return true
    }

    private fun makeWindowCurrent(target: WallpaperTarget): EGLSurface {
        if (!egl.hasContext()) egl.start()
        val window = target.window ?: egl.createWindow(checkNotNull(target.surface))
            .also { target.window = it }
        egl.makeCurrent(window)
        return window
    }

    private fun presentRedraw(target: WallpaperTarget) {
        if (gpuOutOfMemory) {
            drawStill(target)
            return
        }
        try {
            val window = makeWindowCurrent(target)
            val current = renderer
            // Keep asset loading off the system callback. The next visible frame draws Asa.
            if (current == null || !drawModel(current, target, advanceMotion = false)) {
                backdrop.drawGl(target.width, target.height)
            }
            egl.swap(window)
        } catch (error: AsaLive2DModel.GlOutOfMemoryException) {
            Log.w(TAG, "Wallpaper ran out of GPU memory", error)
            gpuOutOfMemory = true
            abandonGpu()
            drawStill(target)
        } catch (error: RuntimeException) {
            Log.w(TAG, "Unable to redraw the wallpaper surface", error)
            if (!egl.hasContext() || error is Live2DEglException && error.code == EGL14.EGL_CONTEXT_LOST) {
                releaseGraphics()
            }
        }
    }

    private fun drawModel(model: AsaLive2DRenderer, target: WallpaperTarget, advanceMotion: Boolean): Boolean {
        if (viewportWidth != target.width || viewportHeight != target.height) {
            model.onSurfaceChanged(target.width, target.height)
            viewportWidth = target.width
            viewportHeight = target.height
            if (model.isFailed()) return false // the atlas upload failed; draw nothing more on this context
        }
        if (motionPaused) {
            model.resetFrameClock()
            motionPaused = false
        }
        backdrop.drawGl(target.width, target.height)
        model.drawFrame(advanceMotion)
        return !model.isFailed()
    }

    private fun loadModel(id: String): Boolean {
        if (!Live2DCore.tryStart(context.assets)) return false
        val model = AsaLive2DRenderer(
            context = context,
            assets = context.assets,
            modelJsonPath = Live2DModelRegistry.modelJsonFor(id),
            wallpaper = true,
            onFailed = { if (it is AsaLive2DModel.GlOutOfMemoryException) gpuOutOfMemory = true },
        )
        renderer = model
        loadedId = id
        model.onSurfaceCreated()
        if (!model.isFailed()) return true
        releaseModel()
        return false
    }

    private fun drawStill(target: WallpaperTarget) {
        closeWindow(target)
        // Canvas owns this buffer queue for the rest of this surface's lifetime.
        target.useStill = true
        target.stillDrawn = true
        val surface = target.surface ?: return
        try {
            val canvas = surface.lockCanvas(null)
            try {
                backdrop.drawCanvas(canvas)
                stillBitmap?.let { bitmap ->
                    // Same size and floor line as the Live2D pose.
                    val scale = minOf(canvas.width * 0.9f / bitmap.width, canvas.height * 0.58f / bitmap.height)
                    val halfWidth = bitmap.width * scale / 2f
                    val halfHeight = bitmap.height * scale / 2f
                    val x = canvas.width * 0.5f
                    val y = canvas.height * 0.91f - halfHeight
                    canvas.drawBitmap(bitmap, null, RectF(x - halfWidth, y - halfHeight, x + halfWidth, y + halfHeight), stillPaint)
                }
            } finally {
                surface.unlockCanvasAndPost(canvas)
            }
        } catch (error: RuntimeException) {
            Log.w(TAG, "Unable to draw the still wallpaper", error)
        }
    }

    private fun closeWindow(target: WallpaperTarget) {
        target.window?.let(egl::destroySurface)
        target.window = null
    }

    private fun releaseGraphics() {
        if (renderer != null && egl.hasContext()) {
            var scratch: EGLSurface? = null
            try {
                scratch = egl.createPbuffer()
                egl.makeCurrent(scratch)
            } catch (error: Live2DEglException) {
                Log.w(TAG, "Wallpaper EGL context was already lost", error)
            } finally {
                releaseModel()
                scratch?.let(egl::destroySurface)
            }
        }
        targets.forEach(::closeWindow)
        egl.release()
        backdrop.forgetGl()
        attemptedId = null
        motionPaused = true
    }

    /**
     * After GL_OUT_OF_MEMORY the context's state is undefined: no other model may load on it. Releases EGL and
     * reports true, so the caller draws the Canvas still instead.
     */
    private fun abandonGpu(): Boolean {
        if (!gpuOutOfMemory) return false
        if (egl.hasContext()) releaseGraphics() else releaseModel()
        return true
    }

    private fun releaseModel() {
        val model = renderer ?: return
        renderer = null
        loadedId = null
        viewportWidth = 0
        viewportHeight = 0
        model.beginShutdown()
        try {
            model.release()
        } catch (error: RuntimeException) {
            Log.w(TAG, "Unable to release the wallpaper model", error)
        }
    }

    private companion object {
        const val TAG = "AsaWallpaper"
        const val FRAME_INTERVAL_MS = 34L
        const val MAIN_THREAD_WAIT_MS = 2_000L
    }
}

/** Engine state is read and changed only on the render thread. */
internal class WallpaperTarget(val preview: Boolean) {
    var surface: Surface? = null
    var window: EGLSurface? = null
    var width = 0
    var height = 0
    var visible = false
    var useStill = false
    var stillDrawn = false

    fun hasSurface(): Boolean = width > 0 && height > 0 && surface?.isValid == true

    fun canDraw(): Boolean = visible && !stillDrawn && hasSurface()
}
