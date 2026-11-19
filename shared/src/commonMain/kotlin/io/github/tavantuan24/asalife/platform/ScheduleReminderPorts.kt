package io.github.tavantuan24.asalife.platform

import io.github.tavantuan24.asalife.domain.schedule.ScheduleReminder

/** One pending schedule notice; scheduling again replaces it. */
interface ScheduleReminderScheduler {
    fun schedule(reminder: ScheduleReminder)

    fun cancel()
}

object NoOpScheduleReminderScheduler : ScheduleReminderScheduler {
    override fun schedule(reminder: ScheduleReminder) = Unit

    override fun cancel() = Unit
}
