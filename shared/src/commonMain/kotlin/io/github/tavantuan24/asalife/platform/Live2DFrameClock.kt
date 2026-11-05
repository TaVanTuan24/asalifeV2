package io.github.tavantuan24.asalife.platform

/**
 * Delta time for the Live2D GL thread. Pausing still moves the baseline so the
 * next frame does not apply the whole time the app was stopped.
 */
class Live2DFrameClock(
    private val nanoTime: () -> Long,
) {
    private var lastNanos: Long = UNSET

    fun deltaSeconds(advance: Boolean): Float {
        val now = nanoTime()
        val previous = lastNanos
        lastNanos = now
        if (!advance || previous == UNSET) return 0f
        val elapsed = now - previous
        if (elapsed <= 0L) return 0f
        val seconds = elapsed.toDouble() / 1_000_000_000.0
        return seconds.coerceAtMost(MAX_DELTA_SECONDS.toDouble()).toFloat()
    }

    companion object {
        const val MAX_DELTA_SECONDS = 0.1f
        private const val UNSET = Long.MIN_VALUE
    }
}
