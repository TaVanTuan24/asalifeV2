package io.github.tavantuan24.asalife.feature.nudge

import io.github.tavantuan24.asalife.domain.model.HomeSnapshot
import io.github.tavantuan24.asalife.domain.model.UserProfile
import io.github.tavantuan24.asalife.domain.nudge.NudgeFrequency
import io.github.tavantuan24.asalife.domain.nudge.NudgeKind
import io.github.tavantuan24.asalife.domain.nudge.NudgeMemory
import io.github.tavantuan24.asalife.domain.nudge.NudgeRandom
import io.github.tavantuan24.asalife.domain.nudge.NudgeSchedule
import io.github.tavantuan24.asalife.domain.repository.NudgeRepository
import io.github.tavantuan24.asalife.domain.repository.ProfileRepository
import io.github.tavantuan24.asalife.domain.repository.SettingsRepository
import io.github.tavantuan24.asalife.platform.NudgeEnqueue
import io.github.tavantuan24.asalife.platform.NudgeScheduler
import io.github.tavantuan24.asalife.platform.NotificationConsent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest

class NudgeSettingsControllerTest {
    @Test
    fun deniedPermission_keepsNudgesOffAndCancels() = runTest {
        val harness = Harness(granted = false)
        val result = harness.controller.setEnabled(true)
        assertEquals(NudgeToggle.PermissionDenied, result)
        assertFalse(harness.settings.enabled)
        assertEquals(0, harness.scheduler.enqueued)
        assertEquals(1, harness.scheduler.cancelled)
    }

    @Test
    fun enable_enqueuesARandomPlan_andDisableCancels() = runTest {
        val harness = Harness(granted = true)
        val enabled = harness.controller.setEnabled(true)
        assertEquals(NudgeToggle.Enabled, enabled)
        assertTrue(harness.settings.enabled)
        assertEquals(1, harness.scheduler.enqueued)
        assertEquals(NudgeEnqueue.REPLACE, harness.scheduler.lastPolicy)
        assertEquals(NudgeKind.WATER.name, harness.scheduler.lastKind)
        assertEquals(NudgeSchedule.MIN_GAP_MILLIS, harness.scheduler.lastDelay)
        val disabled = harness.controller.setEnabled(false)
        assertEquals(NudgeToggle.Disabled, disabled)
        assertFalse(harness.settings.enabled)
        assertTrue(harness.scheduler.cancelled >= 1)
    }

    @Test
    fun frequency_isSaved_andReplansOnlyWhileOn() = runTest {
        val harness = Harness(granted = true)
        harness.controller.setFrequency(NudgeFrequency.DAILY)
        assertEquals("DAILY", harness.settings.frequency)
        assertEquals(0, harness.scheduler.enqueued)
        harness.controller.setEnabled(true)
        assertEquals(NudgeFrequency.DAILY.minGapMillis, harness.scheduler.lastDelay)
        harness.controller.setFrequency(NudgeFrequency.RARE)
        assertEquals(2, harness.scheduler.enqueued)
        assertEquals(NudgeEnqueue.REPLACE, harness.scheduler.lastPolicy)
        assertEquals(NudgeSchedule.MIN_GAP_MILLIS, harness.scheduler.lastDelay)
    }

    @Test
    fun ensure_doesNothingWhileOff() = runTest {
        val harness = Harness(granted = true)
        harness.controller.ensureScheduled()
        assertEquals(0, harness.scheduler.enqueued)
    }
}

private class Harness(granted: Boolean) {
    val settings = MemorySettings()
    val scheduler = RecordingScheduler()
    val controller = NudgeSettingsController(
        profiles = object : ProfileRepository {
            private val profile = UserProfile("user", "Bạn", "UNSET", 1L)
            override suspend fun initialize(): UserProfile = profile
            override fun observeHome(): Flow<HomeSnapshot?> = flowOf(null)
        },
        settings = settings,
        nudges = object : NudgeRepository {
            override suspend fun memory(userId: String) = NudgeMemory()
            override suspend fun save(userId: String, memory: NudgeMemory) = Unit
        },
        scheduler = scheduler,
        consent = object : NotificationConsent {
            override fun granted() = granted
            override fun request(onResult: (Boolean) -> Unit) = onResult(granted)
        },
        random = object : NudgeRandom {
            override fun nextLong(origin: Long, bound: Long) = origin
            override fun nextInt(bound: Int) = 0
        },
        now = { 10_000L },
    )
}

private class MemorySettings : SettingsRepository {
    var enabled = false
    private val flow = MutableStateFlow(false)
    override fun observeSound(userId: String) = flowOf(true)
    override suspend fun setSoundEnabled(userId: String, enabled: Boolean) = Unit
    override fun observeCharacterRenderMode(userId: String) = flowOf("SPRITE")
    override suspend fun setCharacterRenderMode(userId: String, mode: String) = Unit
    override suspend fun nudgesEnabled(userId: String) = enabled
    override suspend fun setNudgesEnabled(userId: String, enabled: Boolean) {
        this.enabled = enabled
        flow.value = enabled
    }
    override fun observeNudgesEnabled(userId: String) = flow
    var frequency: String? = null
    override suspend fun nudgeFrequency(userId: String) = frequency
    override suspend fun setNudgeFrequency(userId: String, frequency: String) {
        this.frequency = frequency
    }
}

private class RecordingScheduler : NudgeScheduler {
    var enqueued = 0
    var cancelled = 0
    var lastDelay = 0L
    var lastKind = ""
    var lastPolicy = NudgeEnqueue.KEEP
    override fun enqueue(delayMillis: Long, kind: String, policy: NudgeEnqueue) {
        enqueued += 1
        lastDelay = delayMillis
        lastKind = kind
        lastPolicy = policy
    }
    override fun cancel() {
        cancelled += 1
    }
}
