package io.github.tavantuan24.asalife.feature.onboarding

import io.github.tavantuan24.asalife.domain.model.Gender
import io.github.tavantuan24.asalife.domain.model.HomeSnapshot
import io.github.tavantuan24.asalife.domain.model.ProfileDraft
import io.github.tavantuan24.asalife.domain.model.ProfilePatch
import io.github.tavantuan24.asalife.domain.model.ProfileSaveResult
import io.github.tavantuan24.asalife.domain.model.UserProfile
import io.github.tavantuan24.asalife.domain.repository.ProfileRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)

class StartupGateTest {
    @Test
    fun fallbackName_staysOutsideHome_evenWhenOnboardingWasMarkedComplete() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val profile = profile(displayName = "Bạn", nameProvided = false)
            val viewModel = StartupViewModel(profiles(profile), settings = null)
            advanceUntilIdle()
            assertEquals(StartDestination.Onboarding, viewModel.destination.value)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun missingAge_opensOnboarding_andACompleteProfileOpensHome() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
        val missing = profile(displayName = "Lan", nameProvided = true, gender = Gender.FEMALE, occupation = "sinh viên")
        val blocked = StartupViewModel(profiles(missing), settings = null)
        advanceUntilIdle()
        assertEquals(StartDestination.Onboarding, blocked.destination.value)
        val ready = profile(
            displayName = "Lan",
            nameProvided = true,
            gender = Gender.FEMALE,
            ageYears = 21,
            occupation = "sinh viên",
        )
        val open = StartupViewModel(profiles(ready), settings = null)
        advanceUntilIdle()
        assertEquals(StartDestination.Home, open.destination.value)
        } finally {
            Dispatchers.resetMain()
        }
    }

    private fun profiles(profile: UserProfile) = object : ProfileRepository {
        override suspend fun initialize(): UserProfile = profile
        override fun observeHome(): Flow<HomeSnapshot?> = flowOf(HomeSnapshot(profile, 0L))
        override suspend fun saveProfile(draft: ProfileDraft, finishOnboarding: Boolean) = ProfileSaveResult.Rejected(emptySet())
        override suspend fun saveProfilePatch(patch: ProfilePatch, finishOnboarding: Boolean) = ProfileSaveResult.Rejected(emptySet())
    }

    private fun profile(
        displayName: String,
        nameProvided: Boolean,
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
