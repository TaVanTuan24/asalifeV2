package io.github.tavantuan24.asalife.asahome.engine

/** Pure helpers for the engine-process outbox and rebind schedule (unit tested). */
internal object BridgeOutbox {
    /**
     * Puts [json] back at the front. If the queue is full the newest queued message gives way.
     * Round K TECH 1: returns how many messages were dropped (0 or 1) so the caller counts it and
     * asks for a resync; the drop is never silent.
     */
    fun requeueFront(outbox: ArrayDeque<String>, json: String, max: Int): Int {
        var dropped = 0
        if (outbox.size >= max) {
            outbox.removeLast()
            dropped = 1
        }
        outbox.addFirst(json)
        return dropped
    }

    /**
     * Review r3: sends the queue in order while [host] is non-null. The head is removed only after
     * [send] returned true; the first failure stops the loop with that message still at the front.
     * Returns true when the queue is empty.
     */
    fun <T : Any> flush(outbox: ArrayDeque<String>, host: () -> T?, send: (T, String) -> Boolean): Boolean {
        while (outbox.isNotEmpty()) {
            val target = host() ?: return false
            if (!send(target, outbox.first())) return false
            outbox.removeFirst()
        }
        return true
    }

    enum class Sent { OK, DROP, STOP }

    /** Review r4: like [flush], but a DROP removes the head (a poison message) and keeps going. */
    fun <T : Any> flushOrDrop(outbox: ArrayDeque<String>, host: () -> T?, send: (T, String) -> Sent): Boolean {
        while (outbox.isNotEmpty()) {
            val target = host() ?: return false
            when (send(target, outbox.first())) {
                Sent.OK, Sent.DROP -> outbox.removeFirst()
                Sent.STOP -> return false
            }
        }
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
