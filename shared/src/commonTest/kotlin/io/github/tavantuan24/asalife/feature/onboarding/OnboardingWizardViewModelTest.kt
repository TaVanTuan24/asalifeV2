package io.github.tavantuan24.asalife.feature.onboarding

import androidx.lifecycle.SavedStateHandle
import io.github.tavantuan24.asalife.domain.model.FieldEdit
import io.github.tavantuan24.asalife.domain.model.HomeSnapshot
import io.github.tavantuan24.asalife.domain.model.NameEdit
import io.github.tavantuan24.asalife.domain.model.ProfileDraft
import io.github.tavantuan24.asalife.domain.model.ProfilePatch
import io.github.tavantuan24.asalife.domain.model.ProfileSaveResult
import io.github.tavantuan24.asalife.domain.model.UserProfile
import io.github.tavantuan24.asalife.domain.repository.ProfileRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class OnboardingWizardViewModelTest {
    @Test
    fun processDeath_restoresStepDraftAndNameIntent() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val handle = SavedStateHandle()
            val profiles = FakeProfiles(seed())
            val first = OnboardingWizardViewModel(profiles, handle, WizardEntry.FIRST_RUN)
            advanceUntilIdle()
            first.onText("Bạn")
            first.next()
            assertEquals(WizardStep.GENDER, first.state.value.session?.step)
            val restored = OnboardingWizardViewModel(profiles, handle, WizardEntry.COMPLETE_PROFILE)
            val session = restored.state.value.session
            assertEquals(WizardEntry.FIRST_RUN, session?.entry)
            assertEquals(WizardStep.NAME, session?.startStep)
            assertEquals(WizardStep.GENDER, session?.step)
            assertEquals(WizardCommitment.ANSWERED, session?.steps?.getValue(WizardStep.NAME)?.commitment)
            assertEquals("Bạn", session?.steps?.getValue(WizardStep.NAME)?.text)
            assertEquals(0, profiles.patches.size)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun doubleTap_savesOnce() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val gate = CompletableDeferred<Unit>()
            val profiles = FakeProfiles(seed(), gate = gate)
            val viewModel = OnboardingWizardViewModel(profiles, SavedStateHandle(), WizardEntry.FIRST_RUN)
            advanceUntilIdle()
            val finishes = mutableListOf<Unit>()
            val collect = launch { viewModel.finished.collect { finishes += Unit } }
            viewModel.onText("Lan")
            viewModel.next()
            viewModel.onGender(io.github.tavantuan24.asalife.domain.model.Gender.FEMALE)
            viewModel.next()
            viewModel.onText("21")
            viewModel.next()
            viewModel.onText("sinh viên")
            viewModel.next()
            viewModel.next()
            testScheduler.runCurrent()
            assertEquals(1, profiles.started)
            gate.complete(Unit)
            advanceUntilIdle()
            assertEquals(1, profiles.patches.size)
            assertEquals(1, finishes.size)
            viewModel.next()
            advanceUntilIdle()
            assertEquals(1, profiles.patches.size)
            assertEquals(1, finishes.size)
            collect.cancel()
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun alreadyCompleteProfile_finishesWithoutAQuestion() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val profile = seed(displayName = "Lan", nameProvided = true).copy(
                gender = io.github.tavantuan24.asalife.domain.model.Gender.FEMALE,
                ageYears = 21,
                occupation = "sinh viên",
            )
            val profiles = FakeProfiles(profile)
            val viewModel = OnboardingWizardViewModel(profiles, SavedStateHandle(), WizardEntry.FIRST_RUN)
            val finishes = mutableListOf<Unit>()
            val collect = launch { viewModel.finished.collect { finishes += Unit } }
            advanceUntilIdle()
            assertEquals(null, viewModel.state.value.session)
            assertEquals(1, finishes.size)
            assertEquals(0, profiles.patches.size)
            collect.cancel()
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun laterOnACompleteDraft_sendsTheAnsweredPatch() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val profile = seed(displayName = "Lan", nameProvided = true).copy(gender = io.github.tavantuan24.asalife.domain.model.Gender.FEMALE, occupation = "sinh viên")
            val profiles = FakeProfiles(profile)
            val viewModel = OnboardingWizardViewModel(profiles, SavedStateHandle(), WizardEntry.COMPLETE_PROFILE)
            advanceUntilIdle()
            assertEquals(WizardStep.AGE, viewModel.state.value.session?.step)
            viewModel.onText("21")
            viewModel.next()
            viewModel.next()
            advanceUntilIdle()
            val patch = profiles.patches.single()
            assertEquals("21", assertIs<FieldEdit.Set<String>>(patch.ageText).value)
            assertIs<NameEdit.Omit>(patch.name)
            assertEquals(false, profiles.finishFlags.single())
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun firstRunSaveFailure_skipsOnboarding_andASecondFailureStays() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val profiles = FakeProfiles(seed(), saveError = IllegalStateException("db"))
            val viewModel = OnboardingWizardViewModel(profiles, SavedStateHandle(), WizardEntry.FIRST_RUN)
            advanceUntilIdle()
            val finishes = mutableListOf<Unit>()
            val collect = launch { viewModel.finished.collect { finishes += Unit } }
            fillMandatory(viewModel)
            advanceUntilIdle()
            assertEquals(0, profiles.skipCalls)
            assertTrue(finishes.isEmpty())
            assertTrue(viewModel.state.value.saveFailed)
            collect.cancel()

            val stuck = FakeProfiles(seed(), saveError = IllegalStateException("db"), skipError = IllegalStateException("skip"))
            val blocked = OnboardingWizardViewModel(stuck, SavedStateHandle(), WizardEntry.FIRST_RUN)
            advanceUntilIdle()
            val blockedFinishes = mutableListOf<Unit>()
            val blockedCollect = launch { blocked.finished.collect { blockedFinishes += Unit } }
            fillMandatory(blocked)
            advanceUntilIdle()
            assertEquals(0, stuck.skipCalls)
            assertTrue(blockedFinishes.isEmpty())
            assertTrue(blocked.state.value.saveFailed)
            blockedCollect.cancel()
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun bannerSaveFailure_staysWithoutSkippingOrFinishing() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val profiles = FakeProfiles(seed(), saveError = IllegalStateException("db"))
            val viewModel = OnboardingWizardViewModel(profiles, SavedStateHandle(), WizardEntry.COMPLETE_PROFILE)
            advanceUntilIdle()
            val finishes = mutableListOf<Unit>()
            val collect = launch { viewModel.finished.collect { finishes += Unit } }
            fillMandatory(viewModel)
            advanceUntilIdle()
            assertEquals(0, profiles.skipCalls)
            assertTrue(finishes.isEmpty())
            assertTrue(viewModel.state.value.saveFailed)
            assertEquals(WizardStep.OCCUPATION, viewModel.state.value.session?.step)
            assertEquals("Lan", viewModel.state.value.session?.steps?.getValue(WizardStep.NAME)?.text)
            collect.cancel()
        } finally {
            Dispatchers.resetMain()
        }
    }

    private class FakeProfiles(
        private val profile: UserProfile,
        private val gate: CompletableDeferred<Unit>? = null,
        private val saveError: Throwable? = null,
        private val skipError: Throwable? = null,
    ) : ProfileRepository {
        val patches = mutableListOf<ProfilePatch>()
        val finishFlags = mutableListOf<Boolean>()
        var started: Int = 0
        var skipCalls: Int = 0

        override suspend fun initialize(): UserProfile = profile

        override fun observeHome(): Flow<HomeSnapshot?> = flowOf(HomeSnapshot(profile, 0L))

        override suspend fun saveProfile(draft: ProfileDraft, finishOnboarding: Boolean): ProfileSaveResult =
            ProfileSaveResult.Rejected(emptySet())

        override suspend fun saveProfilePatch(patch: ProfilePatch, finishOnboarding: Boolean): ProfileSaveResult {
            started += 1
            saveError?.let { throw it }
            gate?.await()
            patches += patch
            finishFlags += finishOnboarding
            return ProfileSaveResult.Saved(incomplete = false)
        }

        override suspend fun skipOnboarding() {
            skipCalls += 1
            skipError?.let { throw it }
        }
    }

    private fun fillMandatory(viewModel: OnboardingWizardViewModel) {
        viewModel.onText("Lan")
        viewModel.next()
        viewModel.onGender(io.github.tavantuan24.asalife.domain.model.Gender.FEMALE)
        viewModel.next()
        viewModel.onText("21")
        viewModel.next()
        viewModel.onText("sinh viên")
        viewModel.next()
    }

    private fun seed(displayName: String = "Bạn", nameProvided: Boolean = false) = UserProfile(
        id = "user",
        displayName = displayName,
        preferredMode = "UNSET",
        createdAt = 1L,
        nameProvided = nameProvided,
    )
}
