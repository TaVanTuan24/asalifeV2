package io.github.tavantuan24.asalife.feature.settings

import io.github.tavantuan24.asalife.app.theme.AsaThemeChoice
import io.github.tavantuan24.asalife.domain.chat.AsaPersonality
import io.github.tavantuan24.asalife.domain.model.HomeSnapshot
import io.github.tavantuan24.asalife.domain.model.UserProfile
import io.github.tavantuan24.asalife.domain.repository.ProfileRepository
import io.github.tavantuan24.asalife.domain.repository.SettingsRepository
import io.github.tavantuan24.asalife.feature.nudge.NudgeSettingsController
import io.github.tavantuan24.asalife.platform.MemorySoundGate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    private class Repo(var failWrites: Boolean = false) : SettingsRepository {
        val theme = MutableStateFlow<String?>("SYSTEM")
        val nudges = MutableStateFlow<Boolean?>(false)
        override fun observeSound(userId: String): Flow<Boolean?> = MutableStateFlow(true)
        override suspend fun setSoundEnabled(userId: String, enabled: Boolean) = Unit
        override fun observeCharacterRenderMode(userId: String): Flow<String?> = MutableStateFlow("LIVE2D")
        override suspend fun setCharacterRenderMode(userId: String, mode: String) = Unit
        override fun observeThemeChoice(userId: String): Flow<String?> = theme
        override suspend fun setThemeChoice(userId: String, choice: String) {
            if (failWrites) error("disk")
            theme.value = choice
        }
        override fun observeNudgesEnabled(userId: String): Flow<Boolean?> = nudges
        override suspend fun nudgesEnabled(userId: String): Boolean = nudges.value == true
        val personality = MutableStateFlow<String?>(null)
        val personalityCustom = MutableStateFlow<String?>(null)
        override fun observeChatPersonality(userId: String): Flow<String?> = personality
        override fun observeChatPersonalityCustom(userId: String): Flow<String?> = personalityCustom
        /** Each write waits on the next gate, so a test can hold writes in flight. */
        val personalityGates = ArrayDeque<CompletableDeferred<Unit>>()
        override suspend fun setChatPersonality(userId: String, personality: String) {
            personalityGates.removeFirstOrNull()?.await()
            if (failWrites) error("disk")
            this.personality.value = personality
        }
        override suspend fun setChatPersonalityCustom(userId: String, custom: String) {
            if (failWrites) error("disk")
            personalityCustom.value = custom
        }
        val scheduleNow = MutableStateFlow(false)
        override fun observeScheduleNowOnLock(userId: String): Flow<Boolean> = scheduleNow
        override suspend fun scheduleNowOnLock(userId: String): Boolean = scheduleNow.value
        override suspend fun setScheduleNowOnLock(userId: String, on: Boolean) {
            if (failWrites) error("disk")
            scheduleNow.value = on
        }
    }

    private val profiles = object : ProfileRepository {
        override suspend fun initialize() = UserProfile("user", "Bạn", "UNSET", 1L)
        override fun observeHome() = emptyFlow<HomeSnapshot?>()
    }

    @Test
    fun themeChoice_roundTripsAndDefaultsToSystem() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val repo = Repo()
            val viewModel = SettingsViewModel(profiles, repo, MemorySoundGate())
            advanceUntilIdle()
            assertEquals(AsaThemeChoice.SYSTEM, viewModel.themeChoice.value)
            viewModel.setThemeChoice(AsaThemeChoice.DARK)
            advanceUntilIdle()
            assertEquals("DARK", repo.theme.value)
            assertEquals(AsaThemeChoice.DARK, viewModel.themeChoice.value)
            repo.failWrites = true
            viewModel.setThemeChoice(AsaThemeChoice.LIGHT)
            advanceUntilIdle()
            // A failed save puts the choice back and reports it.
            assertEquals(AsaThemeChoice.DARK, viewModel.themeChoice.value)
            assertTrue(viewModel.saveFailed.value)
            assertEquals(AsaThemeChoice.SYSTEM, AsaThemeChoice.fromStored(null))
            assertEquals(AsaThemeChoice.SYSTEM, AsaThemeChoice.fromStored("PURPLE"))
            assertEquals(AsaThemeChoice.LIGHT, AsaThemeChoice.fromStored("LIGHT"))
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun personality_selectsAndSavesCustom_andRollsBackOnFailure() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val repo = Repo()
            val viewModel = SettingsViewModel(profiles, repo, MemorySoundGate())
            advanceUntilIdle()
            assertEquals(AsaPersonality.CHEERFUL, viewModel.personality.value)
            viewModel.setPersonality(AsaPersonality.GENTLE)
            assertEquals(AsaPersonality.GENTLE, viewModel.personality.value)
            advanceUntilIdle()
            assertEquals("GENTLE", repo.personality.value)
            viewModel.setPersonality(AsaPersonality.CUSTOM)
            viewModel.setPersonalityCustom("  Gọi mình là cậu  ")
            advanceUntilIdle()
            assertEquals("CUSTOM", repo.personality.value)
            assertEquals("Gọi mình là cậu", repo.personalityCustom.value)
            assertEquals("Gọi mình là cậu", viewModel.personalityCustom.value)
            repo.failWrites = true
            viewModel.setPersonality(AsaPersonality.CALM)
            viewModel.setPersonalityCustom("Nói chậm")
            assertEquals("Nói chậm", viewModel.personalityCustom.value)
            advanceUntilIdle()
            assertEquals(AsaPersonality.CUSTOM, viewModel.personality.value)
            assertEquals("Gọi mình là cậu", viewModel.personalityCustom.value)
            assertTrue(viewModel.saveFailed.value)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun personality_quickSecondTap_isNotFlippedBackByTheFirstWrite() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val repo = Repo()
            val viewModel = SettingsViewModel(profiles, repo, MemorySoundGate())
            advanceUntilIdle()
            val first = CompletableDeferred<Unit>()
            val second = CompletableDeferred<Unit>()
            repo.personalityGates += listOf(first, second)
            viewModel.setPersonality(AsaPersonality.GENTLE)
            advanceUntilIdle()
            viewModel.setPersonality(AsaPersonality.CUSTOM)
            advanceUntilIdle()
            // The first write lands and emits GENTLE while CUSTOM is still being stored.
            first.complete(Unit)
            advanceUntilIdle()
            assertEquals("GENTLE", repo.personality.value)
            assertEquals(AsaPersonality.CUSTOM, viewModel.personality.value)
            second.complete(Unit)
            advanceUntilIdle()
            assertEquals("CUSTOM", repo.personality.value)
            assertEquals(AsaPersonality.CUSTOM, viewModel.personality.value)
            // With nothing in flight, a stored change from elsewhere shows again.
            repo.personality.value = "CALM"
            advanceUntilIdle()
            assertEquals(AsaPersonality.CALM, viewModel.personality.value)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun nudges_defaultOffForNewInstall() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val repo = Repo()
            val viewModel = SettingsViewModel(profiles, repo, MemorySoundGate(), nudges = null)
            advanceUntilIdle()
            assertEquals(null, viewModel.nudgesEnabled.value)
            val controller = NudgeSettingsController(
                profiles = profiles,
                settings = repo,
                nudges = object : io.github.tavantuan24.asalife.domain.repository.NudgeRepository {
                    override suspend fun memory(userId: String) = io.github.tavantuan24.asalife.domain.nudge.NudgeMemory()
                    override suspend fun save(userId: String, memory: io.github.tavantuan24.asalife.domain.nudge.NudgeMemory) = Unit
                },
                scheduler = io.github.tavantuan24.asalife.platform.NoOpNudgeScheduler,
                consent = io.github.tavantuan24.asalife.platform.UnavailableNotificationConsent,
                random = object : io.github.tavantuan24.asalife.domain.nudge.NudgeRandom {
                    override fun nextLong(origin: Long, bound: Long) = origin
                    override fun nextInt(bound: Int) = 0
                },
                now = { 10_000L },
            )
            val withNudges = SettingsViewModel(profiles, repo, MemorySoundGate(), controller)
            advanceUntilIdle()
            assertEquals(false, withNudges.nudgesEnabled.value)
            assertFalse(repo.nudgesEnabled("user"))
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun scheduleNow_nullWithoutController_falseByDefault_togglesAndRollsBackOnFailure() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val repo = Repo()
            assertEquals(null, SettingsViewModel(profiles, repo, MemorySoundGate()).scheduleNow.value)
            val time = io.github.tavantuan24.asalife.domain.time.TimeEnvironment(
                clock = object : kotlin.time.Clock {
                    override fun now() = kotlin.time.Instant.fromEpochMilliseconds(1_700_000_000_000L)
                },
                timeZoneProvider = io.github.tavantuan24.asalife.domain.time.TimeZoneProvider { kotlinx.datetime.TimeZone.UTC },
            )
            val controller = io.github.tavantuan24.asalife.feature.schedule.ScheduleNowController(
                profiles, repo, io.github.tavantuan24.asalife.domain.repository.MemoryScheduleRepository(), time,
                io.github.tavantuan24.asalife.platform.NoOpScheduleNowNotifier,
            )
            val viewModel = SettingsViewModel(profiles, repo, MemorySoundGate(), scheduleNowController = controller)
            advanceUntilIdle()
            assertEquals(false, viewModel.scheduleNow.value)
            viewModel.setScheduleNow(true)
            advanceUntilIdle()
            assertTrue(repo.scheduleNow.value)
            assertEquals(true, viewModel.scheduleNow.value)
            repo.failWrites = true
            viewModel.setScheduleNow(false)
            advanceUntilIdle()
            assertEquals(true, viewModel.scheduleNow.value)
            assertTrue(viewModel.saveFailed.value)
        } finally {
            Dispatchers.resetMain()
        }
    }
}
