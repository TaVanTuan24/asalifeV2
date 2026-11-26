package io.github.tavantuan24.asalife.platform

import io.github.tavantuan24.asalife.domain.focus.FocusSession

/** One pending "focus done" job; scheduling again replaces it. */
interface FocusScheduler {
    fun schedule(delayMillis: Long)

    fun cancel()
}

object NoOpFocusScheduler : FocusScheduler {
    override fun schedule(delayMillis: Long) = Unit

    override fun cancel() = Unit
}

/** The lock-screen/shade notice for a session that is running or paused. */
interface FocusNotice {
    fun show(session: FocusSession, nowMillis: Long)

    fun clear()
}

object NoOpFocusNotice : FocusNotice {
    override fun show(session: FocusSession, nowMillis: Long) = Unit

    override fun clear() = Unit
}
