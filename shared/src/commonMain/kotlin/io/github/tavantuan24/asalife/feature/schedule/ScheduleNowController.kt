package io.github.tavantuan24.asalife.feature.schedule

import io.github.tavantuan24.asalife.domain.repository.ProfileRepository
import io.github.tavantuan24.asalife.domain.repository.ScheduleRepository
import io.github.tavantuan24.asalife.domain.repository.SettingsRepository
import io.github.tavantuan24.asalife.domain.schedule.ScheduleNowPolicy
import io.github.tavantuan24.asalife.domain.schedule.segmentsOn
import io.github.tavantuan24.asalife.domain.time.TimeEnvironment
import io.github.tavantuan24.asalife.platform.NotificationConsent
import io.github.tavantuan24.asalife.platform.ScheduleNowNotifier
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalTime
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime

/** "Hiện lịch đang diễn ra trên màn hình khóa": keeps the lock-screen line in step with today's blocks. */
class ScheduleNowController(
    private val profiles: ProfileRepository,
    private val settings: SettingsRepository,
    private val schedule: ScheduleRepository,
    private val time: TimeEnvironment,
    private val notifier: ScheduleNowNotifier,
    private val consent: NotificationConsent? = null,
) {
    private val lock = Mutex()

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun observeEnabled(): Flow<Boolean> =
        flow { emit(profiles.initialize().id) }.flatMapLatest { settings.observeScheduleNowOnLock(it) }

    suspend fun setEnabled(on: Boolean) {
        settings.setScheduleNowOnLock(profiles.initialize().id, on)
        // Ask where the system can prompt; the setting is saved either way.
        if (on) consent?.takeIf { !it.granted() && it.canPrompt() }?.request { }
        refresh()
    }

    suspend fun refresh() = lock.withLock {
        val userId = profiles.initialize().id
        if (!settings.scheduleNowOnLock(userId)) {
            notifier.stop()
            return@withLock
        }
        val snapshot = time.snapshot()
        val now = snapshot.instant.toLocalDateTime(snapshot.zone)
        val minute = now.hour * 60 + now.minute
        val segments = segmentsOn(now.date, schedule.list(userId))
        val refreshAt = ScheduleNowPolicy.nextRefreshMinute(segments, minute)
            ?.takeIf { it < 24 * 60 }
            ?.let { now.date.atStartOfDayIn(snapshot.zone).plus(it.toLong() * 60_000L, DateTimeUnit.MILLISECOND) }
            ?: now.date.plus(1, DateTimeUnit.DAY).atStartOfDayIn(snapshot.zone)
        notifier.post(ScheduleNowPolicy.line(segments, minute), refreshAt)
    }
}
