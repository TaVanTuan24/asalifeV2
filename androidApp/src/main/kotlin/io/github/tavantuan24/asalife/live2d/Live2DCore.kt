package io.github.tavantuan24.asalife.live2d

import android.content.Context
import android.content.res.AssetManager
import android.util.Log
import com.live2d.sdk.cubism.core.ICubismLogger
import com.live2d.sdk.cubism.framework.CubismFramework
import com.live2d.sdk.cubism.framework.CubismFrameworkConfig
import com.live2d.sdk.cubism.framework.ICubismLoadFileFunction
import com.live2d.sdk.cubism.framework.rendering.android.CubismOffscreenManagerAndroid
import com.live2d.sdk.cubism.framework.rendering.android.CubismRendererAndroid
import io.github.tavantuan24.asalife.platform.Live2DFrameClock

/**
 * Loads Cubism Core once per process. A missing JNI library or an
 * [OutOfMemoryError] during startup leaves Home on the sprite.
 */
object Live2DCore {
    private const val TAG = "Live2DCore"
    private val gate = Any()
    private var started = false
    private var available = false

    fun tryStart(assets: AssetManager): Boolean {
        synchronized(gate) {
            if (started) return available
            available = start(assets)
            started = true
            return available
        }
    }

    private fun start(assets: AssetManager): Boolean = try {
        val option = CubismFramework.Option()
        option.logFunction = ICubismLogger { message -> Log.i(TAG, message) }
        option.loggingLevel = CubismFrameworkConfig.LogLevel.WARNING
        option.loadFileFunction = ICubismLoadFileFunction { path ->
            assets.open(path).use { it.readBytes() }
        }
        val startedOk = CubismFramework.startUp(option)
        if (startedOk) CubismFramework.initialize()
        startedOk && CubismFramework.isInitialized()
    } catch (error: Exception) {
        Log.w(TAG, "Cubism Core is unavailable", error)
        false
    } catch (error: Error) {
        Log.w(TAG, "Cubism Core is unavailable", error)
        false
    }
}

interface Live2DRenderer {
    fun isFailed(): Boolean
    fun isShuttingDown(): Boolean
    fun beginShutdown()
    fun setMotionAllowed(allowed: Boolean)
    fun playTap()
    /** GL thread. Fades to [expression] and plays [motionGroup] once (null: keep the idle loop). */
    fun playReaction(expression: String, motionGroup: String?) {}
    fun release()
    fun reportFailure(error: Throwable)
    fun onSurfaceCreated()
    fun onSurfaceChanged(width: Int, height: Int)
    fun onDrawFrame()

    /** How far the model load has got, 0-95 (see AsaLive2DModel.getLoadProgress). */
    fun loadProgress(): Int = 0
}

class AsaLive2DRenderer(
    context: Context,
    private val assets: AssetManager,
    private val modelJsonPath: String,
    private val wallpaper: Boolean = false,
    onFailed: (Throwable) -> Unit,
) : Live2DRenderer {
    private val clock = Live2DFrameClock { System.nanoTime() }
    private val textureSampleSize = AsaLive2DModel.sampleSizeFor(context)
    private val failureGate = Live2DFailureGate(onFailed)
    @Volatile
    private var model: AsaLive2DModel? = null
    private var glSession = 0

    override fun isFailed(): Boolean = failureGate.isFailed()

    override fun isShuttingDown(): Boolean = failureGate.isShuttingDown()

    /** GL errors after this return are teardown noise, not a sprite fallback. */
    override fun beginShutdown() {
        failureGate.beginShutdown()
    }

    override fun setMotionAllowed(allowed: Boolean) {
        model?.setMotionAllowed(allowed)
    }

    override fun playTap() {
        model?.playTap()
    }

    override fun playReaction(expression: String, motionGroup: String?) {
        model?.playReaction(expression, motionGroup)
    }

    override fun loadProgress(): Int = model?.loadProgress ?: 0

    internal fun playWave() {
        model?.playWave()
    }

    internal fun isReacting(): Boolean = model?.isReacting() == true

    override fun release() {
        try {
            model?.release()
        } finally {
            model = null
            val session = glSession
            glSession = 0
            if (session != 0) {
                Live2DGlSessions.close(session) { releaseStaticGl() }
            }
        }
    }

    private fun releaseStaticGl() {
        try {
            CubismRendererAndroid.staticRelease()
        } catch (error: Throwable) {
            Log.w("Live2D", "Shader release failed", error)
        }
        try {
            CubismOffscreenManagerAndroid.releaseInstance()
        } catch (error: Throwable) {
            Log.w("Live2D", "Offscreen release failed", error)
        }
    }

    override fun reportFailure(error: Throwable) {
        fail(error)
    }

    override fun onSurfaceCreated() {
        guard {
            // Own the process-wide GL singletons before this context compiles
            // shaders. A stage that is already shutting down must not delete them.
            glSession = Live2DGlSessions.open()
            val current = model ?: AsaLive2DModel(assets, modelJsonPath, textureSampleSize, wallpaper).also { model = it }
            current.onSurfaceCreated()
        }
    }

    override fun onSurfaceChanged(width: Int, height: Int) {
        guard { model?.onSurfaceChanged(width, height) }
    }

    override fun onDrawFrame() = drawFrame(advanceMotion = true)

    internal fun resetFrameClock() {
        clock.deltaSeconds(advance = false)
    }

    internal fun drawFrame(advanceMotion: Boolean) {
        val current = model ?: return
        guard {
            if (advanceMotion) current.setDeltaSeconds(clock.deltaSeconds(advance = true))
            current.onDrawFrame(advanceMotion)
        }
    }

    private inline fun guard(block: () -> Unit) {
        if (failureGate.isFailed() || failureGate.isShuttingDown()) return
        try {
            block()
        } catch (error: Exception) {
            fail(error)
        } catch (error: Error) {
            fail(error)
        }
    }

    private fun fail(error: Throwable) {
        if (failureGate.isFailed() || failureGate.isShuttingDown()) return
        Log.w("Live2D", "Falling back to the sprite", error)
        failureGate.report(error)
    }
}

/**
 * Cubism keeps one shader set and one offscreen manager for the whole process.
 * The stage that called [open] owns them until a newer stage does. Shutdown of
 * the previous TextureView must not [CubismRendererAndroid.staticRelease] the
 * programs the new context just compiled.
 */
internal object Live2DGlSessions {
    private val lock = Any()
    private var next = 0
    private var owner = 0

    fun open(): Int = synchronized(lock) {
        next += 1
        owner = next
        next
    }

    fun close(session: Int, release: () -> Unit) {
        synchronized(lock) {
            if (owner != session) return
            owner = 0
            release()
        }
    }
}
