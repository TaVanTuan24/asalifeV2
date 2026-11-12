package io.github.tavantuan24.asalife.live2d

import android.content.Context
import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.view.MotionEvent
import android.view.Surface
import android.view.TextureView
import android.view.ViewConfiguration
import androidx.lifecycle.LifecycleEventObserver
import kotlin.math.hypot

/**
 * Live2D stage drawn into a [TextureView].
 *
 * A [android.view.SurfaceView] with `setZOrderMediaOverlay(true)` is a separate
 * window layer. At `fillMaxSize` that layer sits above the Compose window and
 * covers the menu, scrim, chat button, and translucent tab bar. TextureView
 * stays in the view tree, so later Compose siblings paint over the character.
 * [isOpaque] stays false. The room shows through a transparent GL clear in
 * [AsaLive2DModel]. TextureView throws if a background drawable is set.
 *
 * The GL thread deletes textures on detach. [shutdownAndWait] and a surface
 * drop share one [RELEASE_WAIT_MS] budget, and a second shutdown does not
 * wait. If the drop times out, [onSurfaceTextureDestroyed] returns false and
 * the GL thread releases the [SurfaceTexture] only after the EGL window is
 * gone. Frames are capped at 30 fps and stop while motion is paused.
 *
 * A [retained] stage (kept by [Live2DStageCache] while the user is in
 * Settings) survives detach: only its window is dropped, the EGL context and
 * the loaded model stay, so coming back to Home draws at once instead of
 * reloading the model for a few seconds.
 */
class Live2DTextureView(context: Context) : TextureView(context), TextureView.SurfaceTextureListener {
    private val renderThread = RenderThread()
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private var tapListener: () -> Unit = {}

    /** Called on the main thread when the model fails; rebound when a kept stage is reused. */
    var failureListener: () -> Unit = {}

    /** Kept across navigation: detaching drops the window but not the model. */
    var retained = false

    /** Called once on the main thread when a GL frame reaches the screen after [onFrameShown] is set. */
    var onFrameShown: (() -> Unit)? = null

    /** Last frame on screen as a bitmap, or null when there is no surface yet. */
    fun snapshot(): android.graphics.Bitmap? {
        if (!isAvailable || width <= 0 || height <= 0) return null
        return runCatching { getBitmap(width, height) }.getOrNull()
    }
    private var downX = 0f
    private var downY = 0f
    private var trackingTap = false
    var lifecycleObserver: LifecycleEventObserver? = null

    init {
        isOpaque = false
        surfaceTextureListener = this
        renderThread.start()
    }

    fun bind(renderer: Live2DRenderer, onTap: () -> Unit) {
        tapListener = onTap
        renderThread.setRenderer(renderer)
    }

    fun setOnTap(onTap: () -> Unit) {
        tapListener = onTap
    }

    fun setMotionAllowed(allowed: Boolean) {
        renderThread.setMotionAllowed(allowed)
    }

    /** True while the GL thread runs and the model has not failed. */
    fun isReusable(): Boolean = !renderThread.isStopped() && !renderThread.rendererFailed()

    fun onPause() {
        renderThread.setPaused(true)
    }

    fun onResume() {
        renderThread.setPaused(false)
    }

    fun beginShutdown() {
        renderThread.beginShutdown()
    }

    fun shutdownAndWait() {
        beginShutdown()
        renderThread.shutdownAndWait()
    }

    internal fun isRenderThreadStopped(): Boolean = renderThread.isStopped()

    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
        renderThread.onSurfaceAvailable(surface, width, height)
    }

    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
        renderThread.onSurfaceSizeChanged(width, height)
    }

    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
        if (renderThread.dropWindowAndWait()) return true
        // Timed out: keep the texture until the GL thread has destroyed the window.
        return renderThread.retainSurface(surface)
    }

    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) {
        val shown = onFrameShown ?: return
        onFrameShown = null
        shown()
    }

    override fun onDetachedFromWindow() {
        if (!retained) shutdownAndWait()
        super.onDetachedFromWindow()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                trackingTap = true
                // DOWN has to be accepted or the view never sees MOVE/UP.
                // Only a later UP that stayed inside the touch slop is a tap.
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (pointerTravel(event) > touchSlop) trackingTap = false
                return trackingTap
            }
            MotionEvent.ACTION_UP -> {
                val tap = trackingTap && pointerTravel(event) <= touchSlop
                trackingTap = false
                if (!tap) return false
                renderThread.playTap()
                tapListener()
                performClick()
                return true
            }
            else -> {
                trackingTap = false
                return false
            }
        }
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    private fun pointerTravel(event: MotionEvent): Float {
        return hypot(event.x - downX, event.y - downY)
    }

    private class RenderThread : Thread("AsaLive2D") {
        @Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")
        private val lock = Object()
        private var renderer: Live2DRenderer? = null
        private var surfaceTexture: SurfaceTexture? = null
        private var width = 0
        private var height = 0
        private var motionAllowed = true
        private var paused = false
        private var pendingTap = false
        private var needsDraw = false

        /** A new window shows one frame even while paused, so it is never left empty. */
        private var presentPending = false
        private val coordinator = Live2DReleaseCoordinator()

        fun setRenderer(renderer: Live2DRenderer) {
            synchronized(lock) {
                this.renderer = renderer
                needsDraw = true
                lock.notifyAll()
            }
        }

        fun setMotionAllowed(allowed: Boolean) {
            synchronized(lock) {
                motionAllowed = allowed
                needsDraw = true
                lock.notifyAll()
            }
        }

        fun setPaused(paused: Boolean) {
            synchronized(lock) {
                this.paused = paused
                if (!paused) needsDraw = true
                lock.notifyAll()
            }
        }

        fun playTap() {
            synchronized(lock) {
                pendingTap = true
                needsDraw = true
                lock.notifyAll()
            }
        }

        fun onSurfaceAvailable(texture: SurfaceTexture, width: Int, height: Int) {
            synchronized(lock) {
                surfaceTexture = texture
                this.width = width
                this.height = height
                needsDraw = true
                presentPending = true
                lock.notifyAll()
            }
        }

        fun onSurfaceSizeChanged(width: Int, height: Int) {
            synchronized(lock) {
                this.width = width
                this.height = height
                needsDraw = true
                lock.notifyAll()
            }
        }

        fun dropWindowAndWait(): Boolean {
            synchronized(lock) { surfaceTexture = null }
            return coordinator.dropWindowAndWait {
                synchronized(lock) { lock.notifyAll() }
            }
        }

        /** False: this thread will [SurfaceTexture.release] after the EGL window is gone. */
        fun retainSurface(surface: SurfaceTexture): Boolean =
            coordinator.retainUntilDropped {
                surface.release()
            }

        fun beginShutdown() {
            synchronized(lock) {
                renderer?.beginShutdown()
            }
        }

        fun shutdownAndWait() {
            synchronized(lock) { renderer?.beginShutdown() }
            coordinator.shutdownAndWait(onRenderThread = Thread.currentThread() === this) {
                synchronized(lock) { lock.notifyAll() }
            }
        }

        fun isStopped(): Boolean = coordinator.isStopped()

        fun rendererFailed(): Boolean = synchronized(lock) { renderer?.isFailed() == true }

        /** Renderer whose GL resources live in the current EGL context (render thread only). */
        private var preparedFor: Live2DRenderer? = null

        override fun run() {
            val egl = EglSession()
            var windowBound = false
            var appliedWidth = -1
            var appliedHeight = -1
            var appliedMotion = true
            try {
                while (true) {
                    when (waitForAction()) {
                        Action.QUIT -> break
                        Action.DROP_WINDOW -> {
                            egl.destroyWindow()
                            coordinator.onWindowDestroyed()
                            windowBound = false
                            appliedWidth = -1
                            appliedHeight = -1
                            synchronized(lock) { needsDraw = true }
                        }
                        Action.DRAW -> {
                            val failed = draw(
                                egl = egl,
                                windowBound = windowBound,
                                appliedWidth = appliedWidth,
                                appliedHeight = appliedHeight,
                                appliedMotion = appliedMotion,
                            )
                            windowBound = failed.windowBound
                            appliedWidth = failed.appliedWidth
                            appliedHeight = failed.appliedHeight
                            appliedMotion = failed.appliedMotion
                            if (failed.stop) break
                            pace()
                        }
                    }
                }
            } catch (error: Throwable) {
                val current = renderer
                if (current != null && !current.isShuttingDown()) {
                    current.reportFailure(error)
                }
            } finally {
                try {
                    if (egl.hasContext()) egl.ensureCurrent()
                } catch (_: Throwable) {
                    // The window can already be invalid. Still release the model
                    // so the next stage does not inherit this context's shaders.
                }
                try {
                    renderer?.release()
                } catch (_: Throwable) {
                    // Teardown GL errors are not a model failure.
                }
                try {
                    egl.release()
                } catch (_: Throwable) {
                    // Release already started. A driver error here is not a model failure.
                }
                coordinator.onThreadExited()
            }
        }

        private fun waitForAction(): Action {
            synchronized(lock) {
                while (true) {
                    when (coordinator.pollAction()) {
                        ReleaseAction.QUIT -> return Action.QUIT
                        ReleaseAction.DROP_WINDOW -> return Action.DROP_WINDOW
                        null -> Unit
                    }
                    val ready = renderer != null &&
                        surfaceTexture != null &&
                        (presentPending || (!paused && (motionAllowed || needsDraw)))
                    if (ready) return Action.DRAW
                    lock.wait()
                }
            }
        }

        private fun draw(
            egl: EglSession,
            windowBound: Boolean,
            appliedWidth: Int,
            appliedHeight: Int,
            appliedMotion: Boolean,
        ): DrawState {
            val texture: SurfaceTexture
            val frameWidth: Int
            val frameHeight: Int
            val tap: Boolean
            val motion: Boolean
            val current: Live2DRenderer
            synchronized(lock) {
                val bound = renderer ?: return DrawState(windowBound, appliedWidth, appliedHeight, appliedMotion, stop = false)
                val boundTexture = surfaceTexture
                    ?: return DrawState(windowBound, appliedWidth, appliedHeight, appliedMotion, stop = false)
                current = bound
                texture = boundTexture
                frameWidth = width
                frameHeight = height
                tap = pendingTap
                pendingTap = false
                presentPending = false
                motion = motionAllowed
                needsDraw = motionAllowed
            }
            var boundWindow = windowBound
            var widthApplied = appliedWidth
            var heightApplied = appliedHeight
            var motionApplied = appliedMotion
            if (!egl.hasContext()) {
                egl.start()
                preparedFor = null
            }
            if (!boundWindow) {
                egl.createWindow(texture)
                boundWindow = true
                widthApplied = -1
                heightApplied = -1
            }
            // A new window on the same context (back from Settings) keeps the
            // model, textures and shaders; only a new context rebuilds them.
            if (preparedFor !== current) {
                current.onSurfaceCreated()
                preparedFor = current
            }
            if (motionApplied != motion) {
                current.setMotionAllowed(motion)
                motionApplied = motion
            }
            if (frameWidth > 0 && frameHeight > 0 &&
                (frameWidth != widthApplied || frameHeight != heightApplied)
            ) {
                current.onSurfaceChanged(frameWidth, frameHeight)
                widthApplied = frameWidth
                heightApplied = frameHeight
            }
            if (tap) current.playTap()
            if (current.isFailed()) {
                return DrawState(boundWindow, widthApplied, heightApplied, motionApplied, stop = true)
            }
            val started = System.nanoTime()
            current.onDrawFrame()
            if (!current.isFailed()) egl.swap()
            frameStartedNanos = started
            return DrawState(boundWindow, widthApplied, heightApplied, motionApplied, stop = current.isFailed())
        }

        private var frameStartedNanos = System.nanoTime()

        private fun pace() {
            val remain = FRAME_NANOS - (System.nanoTime() - frameStartedNanos)
            if (remain <= 0L) return
            synchronized(lock) {
                if (coordinator.pollAction() == null) {
                    val millis = remain / 1_000_000L
                    val nanos = (remain % 1_000_000L).toInt()
                    lock.wait(millis, nanos)
                }
            }
        }
    }

    private enum class Action { DRAW, DROP_WINDOW, QUIT }

    private data class DrawState(
        val windowBound: Boolean,
        val appliedWidth: Int,
        val appliedHeight: Int,
        val appliedMotion: Boolean,
        val stop: Boolean,
    )

    private class EglSession {
        private var display = EGL14.EGL_NO_DISPLAY
        private var context = EGL14.EGL_NO_CONTEXT
        private var surface = EGL14.EGL_NO_SURFACE
        private var config: EGLConfig? = null
        private var window: Surface? = null

        fun hasContext(): Boolean = context != EGL14.EGL_NO_CONTEXT

        fun start() {
            display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            if (display == EGL14.EGL_NO_DISPLAY) fail("eglGetDisplay")
            val version = IntArray(2)
            if (!EGL14.eglInitialize(display, version, 0, version, 1)) fail("eglInitialize")
            val attribs = intArrayOf(
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT or EGL14.EGL_PBUFFER_BIT,
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_DEPTH_SIZE, 16,
                EGL14.EGL_STENCIL_SIZE, 0,
                EGL14.EGL_NONE,
            )
            val configs = arrayOfNulls<EGLConfig>(1)
            val count = IntArray(1)
            if (!EGL14.eglChooseConfig(display, attribs, 0, configs, 0, 1, count, 0) || count[0] < 1) {
                fail("eglChooseConfig")
            }
            config = configs[0]
            val contextAttribs = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
            context = EGL14.eglCreateContext(display, config, EGL14.EGL_NO_CONTEXT, contextAttribs, 0)
            if (context == EGL14.EGL_NO_CONTEXT) fail("eglCreateContext")
        }

        fun createWindow(texture: SurfaceTexture) {
            destroyWindow()
            val holder = Surface(texture)
            window = holder
            val attribs = intArrayOf(EGL14.EGL_NONE)
            surface = EGL14.eglCreateWindowSurface(display, config, holder, attribs, 0)
            if (surface == EGL14.EGL_NO_SURFACE) fail("eglCreateWindowSurface")
            makeCurrent(surface)
        }

        fun destroyWindow() {
            if (display == EGL14.EGL_NO_DISPLAY) return
            EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
            if (surface != EGL14.EGL_NO_SURFACE) {
                EGL14.eglDestroySurface(display, surface)
                surface = EGL14.EGL_NO_SURFACE
            }
            window?.release()
            window = null
        }

        fun ensureCurrent() {
            if (context == EGL14.EGL_NO_CONTEXT) return
            if (surface != EGL14.EGL_NO_SURFACE) {
                makeCurrent(surface)
                return
            }
            val attribs = intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE)
            val pbuffer = EGL14.eglCreatePbufferSurface(display, config, attribs, 0)
            if (pbuffer == EGL14.EGL_NO_SURFACE) fail("eglCreatePbufferSurface")
            surface = pbuffer
            makeCurrent(pbuffer)
        }

        fun swap() {
            if (!EGL14.eglSwapBuffers(display, surface)) fail("eglSwapBuffers")
        }

        fun release() {
            destroyWindow()
            if (display != EGL14.EGL_NO_DISPLAY && context != EGL14.EGL_NO_CONTEXT) {
                EGL14.eglDestroyContext(display, context)
                context = EGL14.EGL_NO_CONTEXT
            }
            if (display != EGL14.EGL_NO_DISPLAY) {
                EGL14.eglTerminate(display)
                display = EGL14.EGL_NO_DISPLAY
            }
        }

        private fun makeCurrent(target: android.opengl.EGLSurface) {
            if (!EGL14.eglMakeCurrent(display, target, target, context)) fail("eglMakeCurrent")
        }

        private fun fail(operation: String): Nothing {
            val code = EGL14.eglGetError()
            throw IllegalStateException("$operation 0x${Integer.toHexString(code)}")
        }
    }

    private companion object {
        const val FRAME_NANOS = 1_000_000_000L / 30L
    }
}
