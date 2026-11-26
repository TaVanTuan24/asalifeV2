package io.github.tavantuan24.asalife.feature.schedule

import io.github.tavantuan24.asalife.domain.repository.ProfileRepository
import io.github.tavantuan24.asalife.domain.repository.ScheduleRepository
import io.github.tavantuan24.asalife.domain.repository.SettingsRepository
import io.github.tavantuan24.asalife.domain.schedule.ScheduleNowPolicy
import io.github.tavantuan24.asalife.domain.schedule.segmentsOn
import io.github.tavantuan24.asalife.domain.time.TimeEnvironment
import io.github.tavantuan24.asalife.platform.NotificationConsent
import io.github.tavantuan24.asalife.platform.ScheduleNowNotifier
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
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
        refresh()
        // Ask where the system can prompt; the setting is saved either way. The line is standing,
        // so a yes draws it now instead of at the next boundary.
        val ask = consent?.takeIf { on && !it.granted() && it.canPrompt() } ?: return
        val answer = CompletableDeferred<Boolean>()
        ask.request { answer.complete(it) }
        if (withTimeoutOrNull(PROMPT_WAIT_MILLIS) { answer.await() } == true) refresh()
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
        // Local wall time, not midnight + minutes: on a DST day those differ by an hour.
        val refreshAt = ScheduleNowPolicy.nextRefreshMinute(segments, minute)
            ?.takeIf { it < 24 * 60 }
            ?.let { LocalDateTime(now.date, LocalTime(it / 60, it % 60)).toInstant(snapshot.zone) }
            ?: now.date.plus(1, DateTimeUnit.DAY).atStartOfDayIn(snapshot.zone)
        notifier.post(ScheduleNowPolicy.line(segments, minute), refreshAt)
    }

    private companion object {
        const val PROMPT_WAIT_MILLIS = 10 * 60_000L
    }
}
