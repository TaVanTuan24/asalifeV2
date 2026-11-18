package io.github.tavantuan24.asalife.feature.nudge

import io.github.tavantuan24.asalife.domain.nudge.NudgeFrequency
import io.github.tavantuan24.asalife.domain.nudge.NudgeKind
import io.github.tavantuan24.asalife.domain.nudge.NudgeSchedule
import io.github.tavantuan24.asalife.domain.nudge.NudgeRandom
import io.github.tavantuan24.asalife.domain.repository.NudgeRepository
import io.github.tavantuan24.asalife.domain.repository.ProfileRepository
import io.github.tavantuan24.asalife.domain.repository.SettingsRepository
import io.github.tavantuan24.asalife.platform.NudgeEnqueue
import io.github.tavantuan24.asalife.platform.NudgeScheduler
import io.github.tavantuan24.asalife.platform.NotificationConsent
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

sealed interface NudgeToggle {
    data object Enabled : NudgeToggle

    data object Disabled : NudgeToggle

    data object PermissionDenied : NudgeToggle
}

class NudgeSettingsController(
    private val profiles: ProfileRepository,
    private val settings: SettingsRepository,
    private val nudges: NudgeRepository,
    private val scheduler: NudgeScheduler,
    private val consent: NotificationConsent,
    private val random: NudgeRandom,
    private val now: () -> Long,
) {
    suspend fun setEnabled(want: Boolean): NudgeToggle {
        val userId = profiles.initialize().id
        if (!want) {
            settings.setNudgesEnabled(userId, false)
            scheduler.cancel()
            return NudgeToggle.Disabled
        }
        val granted = if (consent.granted()) true else requestConsent()
        if (!granted) {
            settings.setNudgesEnabled(userId, false)
            scheduler.cancel()
            return NudgeToggle.PermissionDenied
        }
        settings.setNudgesEnabled(userId, true)
        scheduleNext(userId, NudgeEnqueue.REPLACE)
        return NudgeToggle.Enabled
    }

    /** Saves the pace; a pending note is re-planned so a slower pace takes effect now. */
    suspend fun setFrequency(frequency: NudgeFrequency) {
        val userId = profiles.initialize().id
        settings.setNudgeFrequency(userId, frequency.name)
        if (settings.nudgesEnabled(userId) && consent.granted()) {
            scheduleNext(userId, NudgeEnqueue.REPLACE)
        }
    }

    suspend fun ensureScheduled() {
        val userId = profiles.initialize().id
        if (!settings.nudgesEnabled(userId)) return
        if (!consent.granted()) {
            settings.setNudgesEnabled(userId, false)
            scheduler.cancel()
            return
        }
        if (scheduler.hasPending()) return
        scheduleNext(userId, NudgeEnqueue.KEEP)
    }

    suspend fun onFired(userId: String, kindName: String, post: suspend (NudgeKind) -> Boolean) {
        if (!settings.nudgesEnabled(userId) || !consent.granted()) {
            if (settings.nudgesEnabled(userId)) settings.setNudgesEnabled(userId, false)
            scheduler.cancel()
            return
        }
        val kind = runCatching { NudgeKind.valueOf(kindName) }.getOrNull() ?: return
        val at = now()
        val memory = nudges.memory(userId)
        if (NudgeSchedule.canPost(memory, kind, at, frequency(userId)) && post(kind)) {
            nudges.save(userId, NudgeSchedule.record(memory, kind, at))
        }
        if (settings.nudgesEnabled(userId)) {
            scheduleNext(userId, NudgeEnqueue.APPEND)
        }
    }

    private suspend fun scheduleNext(userId: String, policy: NudgeEnqueue) {
        val plan = NudgeSchedule.plan(now(), nudges.memory(userId), random, frequency(userId))
        scheduler.enqueue(plan.delayMillis, plan.kind.name, policy)
    }

    private suspend fun frequency(userId: String) = NudgeFrequency.fromStored(settings.nudgeFrequency(userId))

    private suspend fun requestConsent(): Boolean = suspendCancellableCoroutine { continuation ->
        consent.request { granted ->
            if (continuation.isActive) continuation.resume(granted)
        }
    }
}
