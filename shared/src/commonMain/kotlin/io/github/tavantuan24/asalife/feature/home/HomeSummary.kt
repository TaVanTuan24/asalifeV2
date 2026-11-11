package io.github.tavantuan24.asalife.feature.home

import io.github.tavantuan24.asalife.domain.alarm.NextTriggerCalculator
import io.github.tavantuan24.asalife.domain.model.Alarm
import io.github.tavantuan24.asalife.domain.schedule.ScheduleInterval
import io.github.tavantuan24.asalife.domain.schedule.segmentsOn
import io.github.tavantuan24.asalife.domain.time.TimeSnapshot
import kotlin.time.Instant
import kotlinx.datetime.toLocalDateTime

sealed interface HomeUtilityState<out T> {
    data object Loading : HomeUtilityState<Nothing>

    data class Ready<T>(val value: T?) : HomeUtilityState<T>

    data object Error : HomeUtilityState<Nothing>

    data object Unsupported : HomeUtilityState<Nothing>
}

data class NextHomeAlarm(
    val alarmId: String,
    val triggerAt: Instant,
)

data class UpcomingHomeSchedule(
    val intervalId: String,
    val title: String,
    val startMinute: Int,
    val endMinute: Int,
    val happeningNow: Boolean,
)

data class HomeSummaryState(
    val snapshot: TimeSnapshot,
    val alarm: HomeUtilityState<NextHomeAlarm> = HomeUtilityState.Loading,
    val schedule: HomeUtilityState<UpcomingHomeSchedule> = HomeUtilityState.Loading,
)

internal fun nextHomeAlarm(alarms: List<Alarm>, snapshot: TimeSnapshot): NextHomeAlarm? =
    alarms.mapNotNull { alarm ->
        val trigger = NextTriggerCalculator.nextTrigger(
            hour = alarm.hour,
            minute = alarm.minute,
            weekdays = alarm.weekdays,
            enabled = alarm.enabled,
            now = snapshot.instant,
            zone = snapshot.zone,
        ) ?: return@mapNotNull null
        NextHomeAlarm(alarm.id, trigger)
    }.minWithOrNull(compareBy({ it.triggerAt }, { it.alarmId }))

internal fun upcomingHomeSchedule(
    rules: List<ScheduleInterval>,
    snapshot: TimeSnapshot,
): UpcomingHomeSchedule? {
    val local = snapshot.instant.toLocalDateTime(snapshot.zone)
    val minuteOfDay = local.hour * 60 + local.minute
    val segments = segmentsOn(snapshot.localDate, rules)
    val running = segments
        .filter { minuteOfDay >= it.startMinute && minuteOfDay < it.endMinute }
        .minWithOrNull(compareBy({ it.startMinute }, { it.intervalId }))
    if (running != null) {
        return UpcomingHomeSchedule(
            intervalId = running.intervalId,
            title = running.title,
            startMinute = running.startMinute,
            endMinute = running.endMinute,
            happeningNow = true,
        )
    }
    val upcoming = segments
        .filter { it.startMinute > minuteOfDay }
        .minWithOrNull(compareBy({ it.startMinute }, { it.intervalId }))
        ?: return null
    return UpcomingHomeSchedule(
        intervalId = upcoming.intervalId,
        title = upcoming.title,
        startMinute = upcoming.startMinute,
        endMinute = upcoming.endMinute,
        happeningNow = false,
    )
}

internal fun millisUntilNextCivilMinute(snapshot: TimeSnapshot): Long {
    val local = snapshot.instant.toLocalDateTime(snapshot.zone)
    val intoMinute = local.second * 1000L + local.nanosecond / 1_000_000L
    val remain = 60_000L - intoMinute
    return if (remain <= 0L) 60_000L else remain
}
