package io.github.tavantuan24.asalife.feature.onboarding

import androidx.lifecycle.SavedStateHandle
import io.github.tavantuan24.asalife.domain.model.FieldEdit
import io.github.tavantuan24.asalife.domain.model.Gender
import io.github.tavantuan24.asalife.domain.model.HomeSnapshot
import io.github.tavantuan24.asalife.domain.model.NameEdit
import io.github.tavantuan24.asalife.domain.model.ProfileDraft
import io.github.tavantuan24.asalife.domain.model.ProfileFieldError
import io.github.tavantuan24.asalife.domain.model.ProfileNames
import io.github.tavantuan24.asalife.domain.model.ProfilePatch
import io.github.tavantuan24.asalife.domain.model.ProfileSaveResult
import io.github.tavantuan24.asalife.domain.model.ProfileValidation
import io.github.tavantuan24.asalife.domain.model.ProfileValidator
import io.github.tavantuan24.asalife.domain.model.UserProfile
import io.github.tavantuan24.asalife.domain.model.resolveProfilePatch
import io.github.tavantuan24.asalife.domain.repository.ProfileRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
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
class ProfileFormViewModelTest {
    @Test
    fun missingDemographics_canSaveAnOptionalProfile() = runTest {
        withMain {
            val repo = EditorProfiles(profile())
            val vm = ProfileFormViewModel(repo, finishOnboarding = false, allowSkip = false)
            advanceUntilIdle()
            vm.onDraftChange(vm.draft.copy(occupation = ""))
            val finished = mutableListOf<Unit>()
            val collect = launch { vm.finished.collect { finished += Unit } }
            vm.save()
            advanceUntilIdle()
            assertEquals(1, finished.size)
            assertFalse(repo.patches.single().second)
            assertIs<FieldEdit.Clear>(repo.patches.single().first.gender)
            assertIs<FieldEdit.Clear>(repo.patches.single().first.ageText)
            assertIs<FieldEdit.Clear>(repo.patches.single().first.occupation)
            collect.cancel()
        }
    }

    @Test
    fun loadFailure_offersRetry_andRetryUnlocksTheForm() = runTest {
        withMain {
            val repo = EditorProfiles(profile(displayName = "Lan", nameProvided = true))
            repo.loadFail = IllegalStateException("database closed")
            val vm = ProfileFormViewModel(repo, finishOnboarding = false, allowSkip = false)
            advanceUntilIdle()
            assertTrue(vm.loadFailed)
            assertFalse(vm.baselineReady)
            vm.onDraftChange(vm.draft.copy(displayName = "x"))
            assertEquals("", vm.draft.displayName, "locked while nothing is loaded")
            repo.loadFail = null
            vm.retryLoad()
            advanceUntilIdle()
            assertFalse(vm.loadFailed)
            assertTrue(vm.baselineReady)
            assertEquals("Lan", vm.draft.displayName)
        }
    }

    @Test
    fun changingAnotherField_doesNotConfirmFallbackName() = runTest {
        withMain {
            val repo = EditorProfiles(profile(displayName = "Bạn", nameProvided = false))
            val vm = ProfileFormViewModel(repo, false, false)
            advanceUntilIdle()
            vm.onDraftChange(vm.draft.copy(occupation = "sinh viên"))
            vm.save()
            advanceUntilIdle()
            assertIs<NameEdit.Keep>(repo.patches.single().first.name)
            assertFalse(repo.profile.nameProvided)
        }
    }

    @Test
    fun explicitFallbackAffordance_andTypedNamePreserveIntent() = runTest {
        withMain {
            val repo = EditorProfiles(profile(displayName = "Bạn", nameProvided = false))
            val vm = ProfileFormViewModel(repo, false, false)
            advanceUntilIdle()
            vm.onConfirmFallbackName(true)
            vm.save()
            advanceUntilIdle()
            assertEquals(ProfileNames.FALLBACK, assertIs<NameEdit.Confirm>(repo.patches.last().first.name).text)
            vm.onDraftChange(vm.draft.copy(displayName = "Lan"))
            vm.save()
            advanceUntilIdle()
            assertEquals("Lan", assertIs<NameEdit.Confirm>(repo.patches.last().first.name).text)
        }
    }

    @Test
    fun invalidSuppliedAge_isRejectedButEmptyAgeIsAllowed() = runTest {
        withMain {
            val repo = EditorProfiles(profile())
            val vm = ProfileFormViewModel(repo, false, false)
            advanceUntilIdle()
            vm.onDraftChange(vm.draft.copy(ageText = "12"))
            vm.save()
            advanceUntilIdle()
            assertEquals(setOf(ProfileFieldError.AGE_INVALID), vm.errors)
            assertTrue(repo.finished.none { it })
            vm.onDraftChange(vm.draft.copy(ageText = ""))
            vm.save()
            advanceUntilIdle()
            assertIs<FieldEdit.Clear>(repo.patches.last().first.ageText)
            assertTrue(repo.finished.last())
        }
    }

    @Test
    fun clearingOptionalFields_usesExplicitClearEdits() = runTest {
        withMain {
            val repo = EditorProfiles(profile(gender = Gender.FEMALE, ageYears = 21, occupation = "sinh viên", workSchedule = "ca sáng", nameProvided = true, displayName = "Lan"))
            val vm = ProfileFormViewModel(repo, false, false)
            advanceUntilIdle()
            vm.onDraftChange(ProfileDraft(displayName = "Lan", gender = null, ageText = "", occupation = "", workSchedule = ""))
            vm.save()
            advanceUntilIdle()
            val patch = repo.patches.single().first
            assertIs<NameEdit.Keep>(patch.name)
            assertIs<FieldEdit.Clear>(patch.gender)
            assertIs<FieldEdit.Clear>(patch.ageText)
            assertIs<FieldEdit.Clear>(patch.occupation)
            assertIs<FieldEdit.Clear>(patch.workSchedule)
        }
    }

    @Test
    fun saveFailure_keepsDraftAndAllowsRetry() = runTest {
        withMain {
            val repo = EditorProfiles(profile())
            repo.fail = IllegalStateException("disk")
            val vm = ProfileFormViewModel(repo, false, false)
            advanceUntilIdle()
            vm.onDraftChange(vm.draft.copy(occupation = "viết"))
            vm.save()
            advanceUntilIdle()
            assertTrue(vm.saveFailed.value)
            assertEquals("viết", vm.draft.occupation)
            assertFalse(vm.saving.value)
            repo.fail = null
            val finished = mutableListOf<Unit>()
            val collect = launch { vm.finished.collect { finished += Unit } }
            vm.save()
            advanceUntilIdle()
            assertEquals(1, finished.size)
            assertFalse(vm.saveFailed.value)
            collect.cancel()
        }
    }

    @Test
    fun rapidSave_andCancellation_doNotEmitFalseCompletion() = runTest {
        withMain {
            val repo = EditorProfiles(profile())
            val gate = CompletableDeferred<Unit>()
            repo.saveGate = gate
            val vm = ProfileFormViewModel(repo, false, false)
            advanceUntilIdle()
            val finished = mutableListOf<Unit>()
            val collect = launch { vm.finished.collect { finished += Unit } }
            vm.save()
            repeat(4) { vm.save() }
            advanceUntilIdle()
            assertEquals(1, repo.patches.size)
            gate.cancel()
            advanceUntilIdle()
            assertEquals(0, finished.size)
            assertFalse(vm.saving.value)
            collect.cancel()
        }
    }

    @Test
    fun newViewModel_restoresDraftBeforeAndAfterBaselineLoad() = runTest {
        withMain {
            val repo = EditorProfiles(profile(displayName = "Bạn"))
            val gate = CompletableDeferred<Unit>()
            repo.initGate = gate
            val saved = SavedStateHandle(
                mapOf(
                    "profile_form_ready" to true,
                    "profile_form_name" to "Nháp",
                    "profile_form_gender" to "FEMALE",
                    "profile_form_age" to "22",
                    "profile_form_job" to "viết",
                    "profile_form_schedule" to "sáng",
                ),
            )
            val vm = ProfileFormViewModel(repo, false, false, saved)
            assertEquals("Nháp", vm.draft.displayName)
            assertEquals(Gender.FEMALE, vm.draft.gender)
            assertFalse(vm.baselineReady)
            vm.onDraftChange(vm.draft.copy(displayName = "Khác", occupation = ""))
            vm.onConfirmFallbackName(true)
            vm.save()
            assertEquals("Nháp", vm.draft.displayName)
            assertEquals("viết", vm.draft.occupation)
            assertFalse(vm.confirmFallbackName)
            gate.complete(Unit)
            advanceUntilIdle()
            assertTrue(vm.baselineReady)
            assertEquals("Nháp", vm.draft.displayName)
            assertEquals("22", vm.draft.ageText)
            assertEquals("viết", vm.draft.occupation)
            assertEquals(0, repo.patches.size)
        }
    }

    @Test
    fun heldInitialization_keepsStoredDemographicsWhenOnlyTheNameChanges() = runTest {
        withMain {
            val saved = SavedStateHandle()
            val repo = EditorProfiles(
                profile(
                    displayName = "Lan",
                    nameProvided = true,
                    gender = Gender.FEMALE,
                    ageYears = 21,
                    occupation = "sinh viên",
                    workSchedule = "ca sáng",
                ),
            )
            val gate = CompletableDeferred<Unit>()
            repo.initGate = gate
            val vm = ProfileFormViewModel(repo, finishOnboarding = false, allowSkip = false, saved)
            vm.onDraftChange(vm.draft.copy(displayName = "Mai"))
            vm.onConfirmFallbackName(true)
            vm.save()
            advanceUntilIdle()
            assertFalse(vm.baselineReady)
            assertEquals("", vm.draft.displayName)
            assertEquals(null, vm.draft.gender)
            assertFalse(vm.confirmFallbackName)
            assertEquals(null, saved.get<Boolean>("profile_form_ready"))
            assertEquals(0, repo.patches.size)
            gate.complete(Unit)
            advanceUntilIdle()
            assertTrue(vm.baselineReady)
            assertEquals("Lan", vm.draft.displayName)
            assertEquals(Gender.FEMALE, vm.draft.gender)
            assertEquals("21", vm.draft.ageText)
            assertEquals("sinh viên", vm.draft.occupation)
            assertEquals("ca sáng", vm.draft.workSchedule)
            vm.onDraftChange(vm.draft.copy(displayName = "Mai"))
            vm.save()
            advanceUntilIdle()
            val patch = repo.patches.single().first
            assertEquals("Mai", assertIs<NameEdit.Confirm>(patch.name).text)
            assertEquals(Gender.FEMALE, assertIs<FieldEdit.Set<Gender>>(patch.gender).value)
            assertEquals("21", assertIs<FieldEdit.Set<String>>(patch.ageText).value)
            assertEquals("sinh viên", assertIs<FieldEdit.Set<String>>(patch.occupation).value)
            assertEquals("ca sáng", assertIs<FieldEdit.Set<String>>(patch.workSchedule).value)
            assertEquals("Mai", repo.profile.displayName)
            assertEquals(Gender.FEMALE, repo.profile.gender)
            assertEquals(21, repo.profile.ageYears)
            assertEquals("sinh viên", repo.profile.occupation)
            assertEquals("ca sáng", repo.profile.workSchedule)
        }
    }
}

private class EditorProfiles(var profile: UserProfile) : ProfileRepository {
    val patches = mutableListOf<Pair<ProfilePatch, Boolean>>()
    val finished = mutableListOf<Boolean>()
    var fail: Throwable? = null
    var saveGate: CompletableDeferred<Unit>? = null
    var initGate: CompletableDeferred<Unit>? = null
    var loadFail: Throwable? = null

    override suspend fun initialize(): UserProfile {
        initGate?.await()
        loadFail?.let { throw it }
        return profile
    }

    override fun observeHome(): Flow<HomeSnapshot?> = kotlinx.coroutines.flow.flow {
        loadFail?.let { throw it }
        emit(HomeSnapshot(profile, 0L))
    }

    override suspend fun saveProfilePatch(patch: ProfilePatch, finishOnboarding: Boolean): ProfileSaveResult {
        patches += patch to finishOnboarding
        saveGate?.await()
        fail?.let { throw it }
        val resolved = resolveProfilePatch(profile, patch)
        return when (val validation = ProfileValidator.validate(resolved.draft)) {
            is ProfileValidation.Rejected -> ProfileSaveResult.Rejected(validation.errors)
            is ProfileValidation.Accepted -> {
                profile = profile.copy(
                    displayName = resolved.storedDisplayName,
                    nameProvided = resolved.nameProvided,
                    gender = validation.gender,
                    ageYears = validation.ageYears,
                    occupation = validation.occupation,
                    workSchedule = validation.workSchedule,
                )
                finished += true
                ProfileSaveResult.Saved(validation.incomplete)
            }
        }
    }
}

private fun profile(
    displayName: String = "Bạn",
    nameProvided: Boolean = false,
    gender: Gender? = null,
    ageYears: Int? = null,
    occupation: String? = null,
    workSchedule: String? = null,
) = UserProfile(
    id = "user",
    displayName = displayName,
    preferredMode = "UNSET",
    createdAt = 1L,
    gender = gender,
    ageYears = ageYears,
    occupation = occupation,
    workSchedule = workSchedule,
    nameProvided = nameProvided,
)

@OptIn(ExperimentalCoroutinesApi::class)
private suspend fun kotlinx.coroutines.test.TestScope.withMain(block: suspend kotlinx.coroutines.test.TestScope.() -> Unit) {
    Dispatchers.setMain(StandardTestDispatcher(testScheduler))
    try {
        block()
    } finally {
        Dispatchers.resetMain()
    }
}
