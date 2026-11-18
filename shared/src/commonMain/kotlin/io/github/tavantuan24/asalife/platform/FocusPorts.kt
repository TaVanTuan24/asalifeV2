package io.github.tavantuan24.asalife.platform

/** One pending "focus done" job; scheduling again replaces it. */
interface FocusScheduler {
    fun schedule(delayMillis: Long)

    fun cancel()
}

object NoOpFocusScheduler : FocusScheduler {
    override fun schedule(delayMillis: Long) = Unit

    override fun cancel() = Unit
}
