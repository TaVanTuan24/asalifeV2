package io.github.tavantuan24.asalife.platform

import io.github.tavantuan24.asalife.domain.schedule.ScheduleNowLine
import kotlin.time.Instant

/** Shows the lock-screen schedule line; a null line shows nothing until [refreshAt]. */
interface ScheduleNowNotifier {
    fun post(line: ScheduleNowLine?, refreshAt: Instant)

    fun stop()
}

object NoOpScheduleNowNotifier : ScheduleNowNotifier {
    override fun post(line: ScheduleNowLine?, refreshAt: Instant) = Unit

    override fun stop() = Unit
}
