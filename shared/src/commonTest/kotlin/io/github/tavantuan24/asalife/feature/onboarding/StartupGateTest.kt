package io.github.tavantuan24.asalife.feature.onboarding

import io.github.tavantuan24.asalife.domain.model.Gender
import io.github.tavantuan24.asalife.domain.model.HomeSnapshot
import io.github.tavantuan24.asalife.domain.model.ProfilePatch
import io.github.tavantuan24.asalife.domain.model.ProfileSaveResult
import io.github.tavantuan24.asalife.domain.model.UserProfile
import io.github.tavantuan24.asalife.domain.repository.ProfileRepository
import io.github.tavantuan24.asalife.domain.repository.SettingsRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class StartupGateTest {
    @Test
    fun uncompletedWelcome_opensOnboardingRegardlessOfProfileCompleteness() = runTest {
        withMain {
            val complete = profile(nameProvided = true, gender = Gender.FEMALE, ageYears = 21, occupation = "sinh viên")
            val missing = profile(nameProvided = false)
            assertEquals(StartDestination.Onboarding, open(complete, complete = false))
            assertEquals(StartDestination.Onboarding, open(missing, complete = false))
        }
    }

    @Test
    fun completedWelcome_fallbackNameOpensHome() = runTest {
        withMain {
            val fallback = profile(displayName = "Bạn", nameProvided = false)
            assertEquals(StartDestination.Home, open(fallback, complete = true))
        }
    }

    @Test
    fun completedWelcome_missingDemographicsOpensHome() = runTest {
        withMain {
            val missing = profile(displayName = "Lan", nameProvided = true, gender = Gender.FEMALE)
            assertEquals(StartDestination.Home, open(missing, complete = true))
        }
    }

    @Test
    fun completedWelcome_completeProfileOpensHome() = runTest {
        withMain {
            val ready = profile(displayName = "Lan", nameProvided = true, gender = Gender.FEMALE, ageYears = 21, occupation = "sinh viên")
            assertEquals(StartDestination.Home, open(ready, complete = true))
        }
    }

    @Test
    fun initializationFailure_showsErrorAndRetryRecovers() = runTest {
        withMain {
            val repo = GateProfiles(profile())
            repo.failInit = true
            val vm = StartupViewModel(repo, StartupFlags(true))
            advanceUntilIdle()
            assertEquals(StartDestination.Error, vm.destination.value)
            repo.failInit = false
            vm.retry()
            advanceUntilIdle()
            assertEquals(StartDestination.Home, vm.destination.value)
        }
    }

    @Test
    fun settingsReadFailure_doesNotNavigateAndRetryRecovers() = runTest {
        withMain {
            val settings = StartupFlags(true)
            settings.fail = true
            val vm = StartupViewModel(GateProfiles(profile()), settings)
            advanceUntilIdle()
            assertEquals(StartDestination.Error, vm.destination.value)
            settings.fail = false
            settings.complete = false
            vm.retry()
            advanceUntilIdle()
            assertEquals(StartDestination.Onboarding, vm.destination.value)
        }
    }

    @Test
    fun cancellation_isPropagatedAndRapidRetryStartsOneLoad() = runTest {
        withMain {
            val repo = GateProfiles(profile())
            val gate = CompletableDeferred<Unit>()
            repo.initGate = gate
            val vm = StartupViewModel(repo, StartupFlags(true))
            advanceUntilIdle()
            repeat(5) { vm.retry() }
            advanceUntilIdle()
            assertEquals(1, repo.inits)
            gate.cancel()
            advanceUntilIdle()
            assertEquals(StartDestination.Loading, vm.destination.value)
        }
    }

    @Test
    fun absentSettings_keepsPresentationContainersCompatible() = runTest {
        withMain {
            val vm = StartupViewModel(GateProfiles(profile(nameProvided = false)), settings = null)
            advanceUntilIdle()
            assertEquals(StartDestination.Home, vm.destination.value)
        }
    }

    private suspend fun kotlinx.coroutines.test.TestScope.open(profile: UserProfile, complete: Boolean): StartDestination {
        val vm = StartupViewModel(GateProfiles(profile), StartupFlags(complete))
        advanceUntilIdle()
        return vm.destination.value
    }

    private fun profile(
        displayName: String = "Lan",
        nameProvided: Boolean = false,
        gender: Gender? = null,
        ageYears: Int? = null,
        occupation: String? = null,
    ) = UserProfile(
        id = "user",
        displayName = displayName,
        preferredMode = "UNSET",
        createdAt = 1L,
        gender = gender,
        ageYears = ageYears,
        occupation = occupation,
        nameProvided = nameProvided,
    )
}

private class StartupFlags(var complete: Boolean) : SettingsRepository {
    var fail = false
    override fun observeSound(userId: String): Flow<Boolean?> = flowOf(true)
    override suspend fun setSoundEnabled(userId: String, enabled: Boolean) = Unit
    override fun observeCharacterRenderMode(userId: String): Flow<String?> = flowOf("SPRITE")
    override suspend fun setCharacterRenderMode(userId: String, mode: String) = Unit
    override suspend fun onboardingComplete(userId: String): Boolean {
        if (fail) error("settings")
        return complete
    }
}

private class GateProfiles(private val profile: UserProfile) : ProfileRepository {
    var failInit = false
    var initGate: CompletableDeferred<Unit>? = null
    var inits = 0
    override suspend fun initialize(): UserProfile {
        inits += 1
        initGate?.await()
        if (failInit) error("init")
        return profile
    }
    override fun observeHome(): Flow<HomeSnapshot?> = flowOf(HomeSnapshot(profile, 0L))
    override suspend fun saveProfilePatch(patch: ProfilePatch, finishOnboarding: Boolean) = ProfileSaveResult.Rejected(emptySet())
}

@OptIn(ExperimentalCoroutinesApi::class)
private suspend fun kotlinx.coroutines.test.TestScope.withMain(block: suspend kotlinx.coroutines.test.TestScope.() -> Unit) {
    Dispatchers.setMain(StandardTestDispatcher(testScheduler))
    try {
        block()
    } finally {
        Dispatchers.resetMain()
    }
}
