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
    private var snapshot: android.graphics.Bitmap? = null
    private var snapshotOwner: Context? = null
    private var snapshotPath: String? = null

    /** Keeps [view]'s current frame (taken while it is still on screen) for the return to Home, and returns it. */
    fun keepSnapshot(view: Live2DTextureView, context: Context, path: String): android.graphics.Bitmap? {
        if (stage !== view) return null
        val frame = view.snapshot() ?: return null
        snapshot = frame
        snapshotOwner = context
        snapshotPath = path
        return frame
    }

    /** The kept frame for this Activity and model, handed over once. */
    fun takeSnapshot(context: Context, path: String): android.graphics.Bitmap? {
        val frame = snapshot ?: return null
        val matches = snapshotOwner === context && snapshotPath == path && stage != null && stage?.isAttachedToWindow == false
        dropSnapshot()
        return if (matches) frame else null
    }

    fun dropSnapshot() {
        snapshot = null
        snapshotOwner = null
        snapshotPath = null
    }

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
        dropSnapshot()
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
