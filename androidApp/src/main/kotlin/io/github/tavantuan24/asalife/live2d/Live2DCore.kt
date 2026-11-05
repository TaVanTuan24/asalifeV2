package io.github.tavantuan24.asalife.live2d

import android.content.res.AssetManager
import android.opengl.GLSurfaceView
import android.util.Log
import com.live2d.sdk.cubism.core.ICubismLogger
import com.live2d.sdk.cubism.framework.CubismFramework
import com.live2d.sdk.cubism.framework.CubismFrameworkConfig
import com.live2d.sdk.cubism.framework.ICubismLoadFileFunction
import io.github.tavantuan24.asalife.platform.Live2DFrameClock
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/**
 * Loads Cubism Core once per process. [LinkageError] means the ABI has no
 * `libLive2DCubismCoreJNI.so`; Home then keeps the sprite.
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
    } catch (error: LinkageError) {
        Log.w(TAG, "Cubism Core is unavailable", error)
        false
    }
}

class AsaLive2DRenderer(
    private val assets: AssetManager,
    private val modelJsonPath: String,
    private val onFailed: (Throwable) -> Unit,
) : GLSurfaceView.Renderer {
    private val clock = Live2DFrameClock { System.nanoTime() }
    private var model: AsaLive2DModel? = null
    private var failed = false

    fun setMotionAllowed(allowed: Boolean) {
        model?.setMotionAllowed(allowed)
    }

    fun playTap() {
        model?.playTap()
    }

    fun release() {
        model?.release()
        model = null
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        if (failed) return
        try {
            val current = model ?: AsaLive2DModel(assets, modelJsonPath).also { model = it }
            current.onSurfaceCreated()
        } catch (error: RuntimeException) {
            fail(error)
        }
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        if (failed) return
        try {
            model?.onSurfaceChanged(width, height)
        } catch (error: RuntimeException) {
            fail(error)
        }
    }

    override fun onDrawFrame(gl: GL10?) {
        if (failed) return
        val current = model ?: return
        try {
            current.setDeltaSeconds(clock.deltaSeconds(advance = true))
            current.onDrawFrame()
        } catch (error: RuntimeException) {
            fail(error)
        }
    }

    private fun fail(error: Throwable) {
        if (failed) return
        failed = true
        Log.w("Live2D", "Falling back to the sprite", error)
        onFailed(error)
    }
}
