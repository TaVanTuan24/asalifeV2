package io.github.tavantuan24.asalife.live2d

import android.content.Context
import android.view.ViewGroup

/**
 * Keeps the Home Live2D stage alive while the user is elsewhere in the app
 * (Settings and back). Without it, leaving Home tore down the GL context and
 * the model, and returning loaded the model again, so Asa vanished for a few
 * seconds. One stage at most; it holds the Activity context, so it is
 * released when that Activity is destroyed, on memory pressure, or when the
 * model fails. Main thread only.
 */
object Live2DStageCache {
    private var stage: Live2DTextureView? = null
    private var owner: Context? = null
    private var modelPath: String? = null

    /** Registers a new stage as the one to keep. Releases any older kept stage. */
    fun adopt(view: Live2DTextureView, context: Context, path: String) {
        val previous = stage
        if (previous != null && previous !== view) releaseStage(previous)
        view.retained = true
        stage = view
        owner = context
        modelPath = path
    }

    /** The kept stage for this Activity and model, detached from its old parent, or null. */
    fun take(context: Context, path: String): Live2DTextureView? {
        val kept = stage ?: return null
        if (owner !== context || modelPath != path || !kept.isReusable() || kept.isAttachedToWindow) {
            if (!kept.isAttachedToWindow) release()
            return null
        }
        (kept.parent as? ViewGroup)?.removeView(kept)
        return kept
    }

    /**
     * Called when Home leaves composition. Pauses the kept stage and returns
     * true; returns false (caller shuts it down) when [view] is not the kept
     * stage or it can no longer be reused.
     */
    fun park(view: Live2DTextureView): Boolean {
        if (stage !== view || !view.isReusable()) {
            if (stage === view) clear()
            view.retained = false
            return false
        }
        view.onPause()
        return true
    }

    /** Releases the kept stage when it belongs to [context] (Activity destroyed). */
    fun releaseFor(context: Context) {
        if (owner === context) release()
    }

    /** Memory pressure: drop the kept stage unless it is on screen. */
    fun trim() {
        val kept = stage ?: return
        if (!kept.isAttachedToWindow) release()
    }

    fun release() {
        val kept = stage ?: return
        clear()
        releaseStage(kept)
    }

    internal fun isHolding(view: Live2DTextureView): Boolean = stage === view

    private fun clear() {
        stage = null
        owner = null
        modelPath = null
    }

    private fun releaseStage(view: Live2DTextureView) {
        view.retained = false
        (view.parent as? ViewGroup)?.removeView(view)
        view.beginShutdown()
        view.shutdownAndWait()
    }
}
