package io.github.tavantuan24.asalife.live2d

/**
 * Decides whether a GL error should send Home back to the sprite.
 * An intentional stage release can fail EGL calls; those are not a model failure.
 */
internal class Live2DFailureGate(
    private val onFailed: (Throwable) -> Unit,
) {
    @Volatile private var shuttingDown = false
    @Volatile private var failed = false

    fun isFailed(): Boolean = failed

    fun isShuttingDown(): Boolean = shuttingDown

    fun beginShutdown() {
        shuttingDown = true
    }

    fun report(error: Throwable) {
        if (failed || shuttingDown) return
        failed = true
        if (shuttingDown) {
            failed = false
            return
        }
        onFailed(error)
    }
}
