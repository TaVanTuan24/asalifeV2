package io.github.tavantuan24.asalife.feature.schedule

import io.github.tavantuan24.asalife.domain.repository.ProfileRepository
import io.github.tavantuan24.asalife.domain.repository.ScheduleRepository
import io.github.tavantuan24.asalife.domain.repository.SettingsRepository
import io.github.tavantuan24.asalife.domain.schedule.ScheduleReminderPolicy
import io.github.tavantuan24.asalife.domain.time.TimeEnvironment
import io.github.tavantuan24.asalife.platform.NotificationConsent
import io.github.tavantuan24.asalife.platform.ScheduleReminderScheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** "Nhắc trước khi tới giờ lịch": keeps exactly one notice pending for the next block. */
class ScheduleReminderController(
    private val profiles: ProfileRepository,
    private val settings: SettingsRepository,
    private val schedule: ScheduleRepository,
    private val time: TimeEnvironment,
    private val scheduler: ScheduleReminderScheduler,
    private val consent: NotificationConsent? = null,
) {
    private val lock = Mutex()

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun observeLead(): Flow<Int> =
        flow { emit(profiles.initialize().id) }
            .flatMapLatest { settings.observeScheduleReminderMinutes(it) }
            .map { ScheduleReminderPolicy.normalize(it ?: 0) }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun observeRules(): Flow<Unit> =
        flow { emit(profiles.initialize().id) }
            .flatMapLatest { schedule.observe(it) }
            .map { }

    suspend fun setLead(minutes: Int) {
        val lead = ScheduleReminderPolicy.normalize(minutes)
        settings.setScheduleReminderMinutes(profiles.initialize().id, lead)
        // Ask where the system can prompt; reminders are saved either way.
        if (lead > 0) consent?.takeIf { !it.granted() && it.canPrompt() }?.request { }
        reschedule()
    }

    suspend fun reschedule() = lock.withLock {
        val userId = profiles.initialize().id
        val snapshot = time.snapshot()
        val next = ScheduleReminderPolicy.next(
            schedule.list(userId),
            snapshot.instant,
            snapshot.zone,
            settings.scheduleReminderMinutes(userId),
        )
        if (next == null) scheduler.cancel() else scheduler.schedule(next)
    }
}
