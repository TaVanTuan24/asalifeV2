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
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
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
 * The GL thread deletes textures on detach, and [shutdownAndWait] blocks until
 * that delete has finished or the short wait elapses. A later call does not
 * block again. Frames are capped at 30 fps and stop while motion is paused.
 */
class Live2DTextureView(context: Context) : TextureView(context), TextureView.SurfaceTextureListener {
    private val renderThread = RenderThread()
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private var tapListener: () -> Unit = {}
    private var downX = 0f
    private var downY = 0f
    private var trackingTap = false
    var lifecycleObserver: LifecycleEventObserver? = null

    init {
        isOpaque = false
        surfaceTextureListener = this
        renderThread.start()
    }

    fun bind(renderer: AsaLive2DRenderer, onTap: () -> Unit) {
        tapListener = onTap
        renderThread.setRenderer(renderer)
    }

    fun setMotionAllowed(allowed: Boolean) {
        renderThread.setMotionAllowed(allowed)
    }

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

    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
        renderThread.onSurfaceAvailable(surface, width, height)
    }

    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
        renderThread.onSurfaceSizeChanged(width, height)
    }

    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
        renderThread.dropWindowAndWait()
        return true
    }

    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit

    override fun onDetachedFromWindow() {
        shutdownAndWait()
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
        private var renderer: AsaLive2DRenderer? = null
        private var surfaceTexture: SurfaceTexture? = null
        private var width = 0
        private var height = 0
        private var motionAllowed = true
        private var paused = false
        private var pendingTap = false
        private var needsDraw = false
        private var quit = false
        private var dropSurface = false
        private var dropLatch: CountDownLatch? = null
        private var shutdownLatch: CountDownLatch? = null
        private var shutdownWaitConsumed = false
        @Volatile private var stopped = false

        fun setRenderer(renderer: AsaLive2DRenderer) {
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

        fun dropWindowAndWait() {
            val latch = synchronized(lock) {
                if (stopped) return
                dropSurface = true
                surfaceTexture = null
                val created = CountDownLatch(1)
                dropLatch = created
                lock.notifyAll()
                created
            }
            latch.await(RELEASE_WAIT_SECONDS, TimeUnit.SECONDS)
        }

        fun beginShutdown() {
            synchronized(lock) {
                renderer?.beginShutdown()
            }
        }

        fun shutdownAndWait() {
            val latch = synchronized(lock) {
                renderer?.beginShutdown()
                if (stopped || shutdownWaitConsumed) return
                quit = true
                val created = shutdownLatch ?: CountDownLatch(1).also { shutdownLatch = it }
                lock.notifyAll()
                created
            }
            if (Thread.currentThread() === this) return
            try {
                latch.await(RELEASE_WAIT_SECONDS, TimeUnit.SECONDS)
            } finally {
                synchronized(lock) { shutdownWaitConsumed = true }
            }
        }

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
                            windowBound = false
                            appliedWidth = -1
                            appliedHeight = -1
                            signalDrop()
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
                synchronized(lock) {
                    stopped = true
                    shutdownLatch?.countDown()
                    dropLatch?.countDown()
                }
            }
        }

        private fun waitForAction(): Action {
            synchronized(lock) {
                while (true) {
                    if (quit) return Action.QUIT
                    if (dropSurface) return Action.DROP_WINDOW
                    val ready = renderer != null &&
                        surfaceTexture != null &&
                        !paused &&
                        (motionAllowed || needsDraw)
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
            val current: AsaLive2DRenderer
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
                motion = motionAllowed
                needsDraw = motionAllowed
            }
            var boundWindow = windowBound
            var widthApplied = appliedWidth
            var heightApplied = appliedHeight
            var motionApplied = appliedMotion
            if (!egl.hasContext()) egl.start()
            if (!boundWindow) {
                egl.createWindow(texture)
                boundWindow = true
                widthApplied = -1
                heightApplied = -1
                current.onSurfaceCreated()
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
                if (!quit && !dropSurface) {
                    val millis = remain / 1_000_000L
                    val nanos = (remain % 1_000_000L).toInt()
                    lock.wait(millis, nanos)
                }
            }
        }

        private fun signalDrop() {
            synchronized(lock) {
                dropSurface = false
                dropLatch?.countDown()
                dropLatch = null
                needsDraw = true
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
        /** Cap for a main-thread GL detach. A second wait must not stack into an ANR. */
        const val RELEASE_WAIT_SECONDS = 1L
    }
}
