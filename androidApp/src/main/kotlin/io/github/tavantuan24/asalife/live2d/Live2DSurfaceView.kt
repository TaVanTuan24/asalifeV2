package io.github.tavantuan24.asalife.live2d

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.opengl.GLSurfaceView
import android.view.MotionEvent
import androidx.lifecycle.LifecycleEventObserver

/**
 * Transparent GL surface for the Home character.
 *
 * [setZOrderMediaOverlay] is set and [setZOrderOnTop] is left at its default.
 * Calling `setZOrderOnTop(false)` clears the media-overlay sublayer, so it is
 * not called. The overlay flag keeps the surface behind the window, which is
 * where the menu, chat FAB, and sheets are drawn. A device pass still has to
 * confirm the room shows through the transparent clear color. TextureView is
 * the fallback if that z-order fails.
 */
class Live2DSurfaceView(context: Context) : GLSurfaceView(context) {
    private var renderer: AsaLive2DRenderer? = null
    var lifecycleObserver: LifecycleEventObserver? = null

    init {
        setEGLContextClientVersion(2)
        setEGLConfigChooser(8, 8, 8, 8, 16, 0)
        holder.setFormat(PixelFormat.TRANSLUCENT)
        setZOrderMediaOverlay(true)
        preserveEGLContextOnPause = true
        setBackgroundColor(Color.TRANSPARENT)
    }

    fun bind(renderer: AsaLive2DRenderer, onTap: () -> Unit) {
        this.renderer = renderer
        setRenderer(renderer)
        renderMode = RENDERMODE_CONTINUOUSLY
        setOnTouchListener { _, event ->
            if (event.actionMasked == MotionEvent.ACTION_UP) {
                queueEvent { renderer.playTap() }
                onTap()
            }
            true
        }
    }

    fun setMotionAllowed(allowed: Boolean) {
        val current = renderer ?: return
        queueEvent { current.setMotionAllowed(allowed) }
    }

    fun releaseRenderer() {
        renderer?.release()
        renderer = null
    }
}
