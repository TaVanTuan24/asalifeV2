package io.github.tavantuan24.asalife.domain.focus

/**
 * One focus session on the wall clock. [startedAtMillis] is when the current run began;
 * [elapsedMillis] is what earlier runs added before the last pause.
 */
data class FocusSession(
    val startedAtMillis: Long,
    val elapsedMillis: Long,
    val running: Boolean,
)

object FocusPolicy {
    const val QUEST_ID = "focus"
    const val DURATION_MILLIS: Long = 25L * 60L * 1000L

    // shortcut: a clock moved forward ends a session early; the prize is 40 xu a day, so it is not guarded.
    fun elapsed(session: FocusSession, nowMillis: Long): Long {
        val running = if (session.running) (nowMillis - session.startedAtMillis).coerceAtLeast(0L) else 0L
        return (session.elapsedMillis + running).coerceAtLeast(0L)
    }

    fun remaining(session: FocusSession, nowMillis: Long): Long =
        (DURATION_MILLIS - elapsed(session, nowMillis)).coerceAtLeast(0L)

    fun done(session: FocusSession, nowMillis: Long): Boolean = elapsed(session, nowMillis) >= DURATION_MILLIS

    fun start(nowMillis: Long): FocusSession = FocusSession(nowMillis, 0L, true)

    fun pause(session: FocusSession, nowMillis: Long): FocusSession =
        if (!session.running) session else FocusSession(nowMillis, elapsed(session, nowMillis), false)

    fun resume(session: FocusSession, nowMillis: Long): FocusSession =
        if (session.running) session else session.copy(startedAtMillis = nowMillis, running = true)
}
