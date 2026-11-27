package io.github.tavantuan24.asalife.asahome.w3

/**
 * Round E: background helpers between the room and the app (widget, invites), unit tested.
 */

/**
 * Coalesces widget refreshes: the first request schedules one refresh [windowMs] later and every
 * request inside that window joins it (a care moment, a purchase and a task in one second redraw
 * the widget once).
 */
class RefreshDebouncer(
    private val windowMs: Long = WINDOW_MS,
    private val schedule: (delayMs: Long, block: () -> Unit) -> Unit,
    private val fire: () -> Unit,
) {
    private var pending = false
    var fired = 0
        private set
    var coalesced = 0
        private set

    fun request() {
        synchronized(this) {
            if (pending) {
                coalesced++
                return
            }
            pending = true
        }
        schedule(windowMs) {
            synchronized(this) { pending = false; fired++ }
            runCatching { fire() }
        }
    }

    companion object {
        const val WINDOW_MS = 2_000L
    }
}

/**
 * Invites are scheduled again only when the notification permission flips from denied to allowed
 * (before: every snapshot that read canNotify re-enqueued the worker).
 */
class NotifyFlip(initial: Boolean? = null) {
    private var last: Boolean? = initial
    var resyncs = 0
        private set

    /** Records [allowed]; true when it just became allowed after being denied. */
    fun update(allowed: Boolean): Boolean = synchronized(this) {
        val flipped = last == false && allowed
        last = allowed
        if (flipped) resyncs++
        flipped
    }
}
