package io.github.tavantuan24.asalife.alarm

import android.content.Context
import io.github.tavantuan24.asalife.domain.alarm.formatClock
import io.github.tavantuan24.asalife.domain.repository.RescheduleReport
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/**
 * The only path that posts "Báo thức bị lỡ". The repository returns a miss
 * only when the row was inserted just now, so a second reschedule stays quiet.
 */
object AlarmMissAnnouncer {
    fun post(context: Context, report: RescheduleReport, zone: TimeZone) {
        val notifier = AlarmNotifier(context)
        report.missed.forEach { miss ->
            val local = miss.scheduledAt.toLocalDateTime(zone)
            val key = miss.alarmId + ":" + miss.scheduledAt.toEpochMilliseconds()
            notifier.missed(formatClock(local.hour, local.minute), key)
        }
    }
}
