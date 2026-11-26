package io.github.tavantuan24.asalife.feature.home

import io.github.tavantuan24.asalife.app.AppContainer
import io.github.tavantuan24.asalife.domain.alarm.NextTriggerCalculator
import kotlin.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/** What the home-screen widget shows. No alarm label: the widget sits on the launcher. */
data class TodayGlance(
    val today: LocalDate,
    val zone: TimeZone,
    val localHour: Int,
    val tasksDone: Int,
    val tasksTotal: Int,
    val nextAlarmAt: Instant?,
)

/** Null when there is no profile yet; never creates one. Prepares today's tasks like opening the app does. */
suspend fun loadTodayGlance(container: AppContainer): TodayGlance? {
    val home = container.profileRepository.observeHome().first() ?: return null
    val userId = home.profile.id
    val snapshot = container.questRepository.prepareDay(userId)
    val quests = container.questRepository.observeDay(userId, snapshot.localDate).first()
    val now = container.timeEnvironment.snapshot()
    val next = container.alarmRepository?.list()?.mapNotNull {
        NextTriggerCalculator.nextTrigger(it.hour, it.minute, it.weekdays, it.enabled, now.instant, now.zone)
    }?.minOrNull()
    return TodayGlance(
        today = snapshot.localDate,
        zone = snapshot.zone,
        localHour = now.instant.toLocalDateTime(now.zone).hour,
        tasksDone = quests.count { it.completedToday },
        tasksTotal = quests.size,
        nextAlarmAt = next,
    )
}
