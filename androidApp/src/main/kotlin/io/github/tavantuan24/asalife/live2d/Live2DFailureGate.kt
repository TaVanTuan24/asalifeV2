package io.github.tavantuan24.asalife.live2d

import java.util.concurrent.atomic.AtomicBoolean

/**
 * Decides whether a GL error should send Home back to the sprite.
 * An intentional stage release can fail EGL calls; those are not a model failure.
 * Each stage has its own gate. Shutdown on the previous stage does not swallow
 * a failure from the stage created when Live2D is shown again.
 *
 * [failed] is claimed with [AtomicBoolean.compareAndSet]. Many threads may call
 * [report] at once, and at most one of them runs [onFailed]. If shutdown is
 * already set, the call is ignored and [isFailed] stays false. If this call
 * wins the claim and shutdown begins before the callback, [isFailed] stays
 * true so the GL thread stops, but [onFailed] is not run (teardown noise).
 */
internal class Live2DFailureGate(
    private val onFailed: (Throwable) -> Unit,
) {
    /** Test hook between the claim and the shutdown re-check. */
    var afterClaim: () -> Unit = {}
    private val failed = AtomicBoolean(false)
    @Volatile private var shuttingDown = false

    fun isFailed(): Boolean = failed.get()

    fun isShuttingDown(): Boolean = shuttingDown

    fun beginShutdown() {
        shuttingDown = true
    }

    fun report(error: Throwable) {
        if (shuttingDown) return
        if (!failed.compareAndSet(false, true)) return
        afterClaim()
        if (shuttingDown) return
        onFailed(error)
    }
}
