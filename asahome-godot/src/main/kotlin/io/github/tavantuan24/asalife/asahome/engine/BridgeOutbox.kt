package io.github.tavantuan24.asalife.asahome.engine

/** Pure helpers for the engine-process outbox and rebind schedule (unit tested). */
internal object BridgeOutbox {
    /** Puts [json] back at the front. If the queue is full the newest queued message gives way. */
    fun requeueFront(outbox: ArrayDeque<String>, json: String, max: Int): Boolean {
        if (outbox.size >= max) outbox.removeLast()
        outbox.addFirst(json)
        return true
    }
}

internal object BridgeBackoff {
    private const val BASE_MS = 500L
    const val MAX_MS = 30_000L

    /** 0.5 s, 1 s, 2 s, 4 s ... capped at 30 s. */
    fun delayMs(attempt: Int): Long {
        val shift = attempt.coerceIn(0, 16)
        return (BASE_MS shl shift).coerceAtMost(MAX_MS)
    }
}
