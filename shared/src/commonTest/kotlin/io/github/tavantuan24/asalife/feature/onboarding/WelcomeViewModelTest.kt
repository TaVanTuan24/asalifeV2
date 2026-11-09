package io.github.tavantuan24.asalife.feature.onboarding

import androidx.lifecycle.SavedStateHandle
import io.github.tavantuan24.asalife.domain.model.FieldEdit
import io.github.tavantuan24.asalife.domain.model.HomeSnapshot
import io.github.tavantuan24.asalife.domain.model.NameEdit
import io.github.tavantuan24.asalife.domain.model.ProfileFieldError
import io.github.tavantuan24.asalife.domain.model.ProfilePatch
import io.github.tavantuan24.asalife.domain.model.ProfileSaveResult
import io.github.tavantuan24.asalife.domain.model.UserProfile
import io.github.tavantuan24.asalife.domain.repository.ProfileRepository
import io.github.tavantuan24.asalife.domain.repository.SettingsRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class WelcomeViewModelTest {
    @Test
    fun continueWithoutName_marksWelcomeCompleteWithoutConfirmingName() = runTest {
        withMain {
            val repo = FakeProfiles()
            val vm = welcome(repo)
            advanceUntilIdle()
            vm.continueToApp()
            advanceUntilIdle()
            assertTrue(vm.state.value.completed)
            assertEquals(1, repo.skips)
            assertEquals(0, repo.patches.size)
            assertEquals("Bạn", repo.profile.displayName)
            assertFalse(repo.profile.nameProvided)
        }
    }

    @Test
    fun expandedBlankName_continuesWithoutProvidingAName() = runTest {
        withMain {
            val repo = FakeProfiles()
            val vm = welcome(repo)
            advanceUntilIdle()
            vm.expandName()
            vm.onNameChange("   ")
            vm.continueToApp()
            advanceUntilIdle()
            assertEquals(1, repo.skips)
            assertEquals(0, repo.patches.size)
            assertTrue(vm.state.value.completed)
            assertEquals("   ", vm.state.value.name)
        }
    }

    @Test
    fun namedContinue_trimsAndKeepsAllOtherFields() = runTest {
        withMain {
            val repo = FakeProfiles()
            val vm = welcome(repo)
            advanceUntilIdle()
            vm.expandName()
            vm.onNameChange("  Lan  ")
            vm.continueToApp()
            advanceUntilIdle()
            val (patch, finish) = repo.patches.single()
            assertTrue(finish)
            assertEquals("Lan", assertIs<NameEdit.Confirm>(patch.name).text)
            assertIs<FieldEdit.Keep>(patch.gender)
            assertIs<FieldEdit.Keep>(patch.ageText)
            assertIs<FieldEdit.Keep>(patch.occupation)
            assertIs<FieldEdit.Keep>(patch.workSchedule)
            assertTrue(vm.state.value.completed)
        }
    }

    @Test
    fun explicitBan_isAProvidedName() = runTest {
        withMain {
            val hidden = FakeProfiles()
            val collapsed = welcome(hidden, SavedStateHandle(mapOf("wp2_name" to "Bạn", "wp2_name_expanded" to false)))
            advanceUntilIdle()
            collapsed.continueToApp()
            advanceUntilIdle()
            assertEquals(1, hidden.skips)
            assertEquals(0, hidden.patches.size)
            val repo = FakeProfiles()
            val vm = welcome(repo)
            advanceUntilIdle()
            vm.expandName()
            vm.onNameChange("Bạn")
            vm.continueToApp()
            advanceUntilIdle()
            assertEquals("Bạn", assertIs<NameEdit.Confirm>(repo.patches.single().first.name).text)
            assertEquals(0, repo.skips)
        }
    }

    @Test
    fun tooLongName_showsValidationWithoutWriting() = runTest {
        withMain {
            val repo = FakeProfiles()
            val vm = welcome(repo)
            advanceUntilIdle()
            vm.expandName()
            vm.onNameChange("a".repeat(40))
            vm.continueToApp()
            advanceUntilIdle()
            assertEquals(1, repo.patches.size)
            assertTrue(vm.state.value.completed)
            val rejected = FakeProfiles()
            val again = welcome(rejected)
            advanceUntilIdle()
            again.expandName()
            again.onNameChange("a".repeat(41))
            again.continueToApp()
            advanceUntilIdle()
            assertEquals(ProfileFieldError.NAME_TOO_LONG, again.state.value.nameError)
            assertFalse(again.state.value.completed)
            assertEquals(0, rejected.patches.size)
            assertEquals(0, rejected.skips)
        }
    }

    @Test
    fun vietnameseCombiningAndMixedNames_arePreserved() = runTest {
        withMain {
            val repo = FakeProfiles()
            val vm = welcome(repo)
            advanceUntilIdle()
            vm.expandName()
            val entered = "  Nguyễñ Việt – Anh  "
            vm.onNameChange(entered)
            vm.continueToApp()
            advanceUntilIdle()
            assertEquals(entered.trim(), assertIs<NameEdit.Confirm>(repo.patches.single().first.name).text)
        }
    }

    @Test
    fun collapsedNameDraft_isNotSubmitted() = runTest {
        withMain {
            val repo = FakeProfiles()
            val vm = welcome(repo, SavedStateHandle(mapOf("wp2_name" to "Lan", "wp2_name_expanded" to false)))
            advanceUntilIdle()
            vm.continueToApp()
            advanceUntilIdle()
            assertEquals(1, repo.skips)
            assertEquals(0, repo.patches.size)
            assertEquals("Lan", vm.state.value.name)
        }
    }

    @Test
    fun newViewModel_restoresRawNameAndExpandedState() = runTest {
        withMain {
            val raw = "Nguyễñ  "
            val first = SavedStateHandle()
            val vm = welcome(FakeProfiles(), first)
            advanceUntilIdle()
            vm.expandName()
            vm.onNameChange(raw)
            val copy = SavedStateHandle(mapOf("wp2_name" to first.get<String>("wp2_name"), "wp2_name_expanded" to first.get<Boolean>("wp2_name_expanded")))
            val restored = welcome(FakeProfiles(), copy)
            assertEquals(raw, restored.state.value.name)
            assertTrue(restored.state.value.nameExpanded)
            assertFalse(restored.state.value.saving)
        }
    }

    @Test
    fun recreatedInFlightSave_isRetryableWithoutFakeCompletion() = runTest {
        withMain {
            val repo = FakeProfiles()
            val gate = CompletableDeferred<Unit>()
            repo.saveGate = gate
            val saved = SavedStateHandle()
            val vm = welcome(repo, saved, WelcomeFlags(false))
            advanceUntilIdle()
            vm.expandName()
            vm.onNameChange("Lan")
            vm.continueToApp()
            advanceUntilIdle()
            assertTrue(vm.state.value.saving)
            val copy = SavedStateHandle(mapOf("wp2_name" to saved.get<String>("wp2_name"), "wp2_name_expanded" to true))
            val settings = WelcomeFlags(false)
            val restored = welcome(repo, copy, settings)
            advanceUntilIdle()
            assertFalse(restored.state.value.saving)
            assertFalse(restored.state.value.completed)
            assertFalse(settings.complete)
            assertEquals("Lan", restored.state.value.name)
            gate.complete(Unit)
            advanceUntilIdle()
            assertFalse(restored.state.value.completed)
            restored.continueToApp()
            advanceUntilIdle()
            assertTrue(restored.state.value.completed)
        }
    }

    @Test
    fun rapidContinue_callsRepositoryOnce() = runTest {
        withMain {
            val repo = FakeProfiles()
            val gate = CompletableDeferred<Unit>()
            repo.saveGate = gate
            val vm = welcome(repo)
            advanceUntilIdle()
            vm.expandName()
            vm.onNameChange("Lan")
            vm.continueToApp()
            repeat(4) {
                vm.continueToApp()
                vm.continueWithoutName()
            }
            advanceUntilIdle()
            assertEquals(1, repo.patches.size)
            assertEquals(0, repo.skips)
            gate.complete(Unit)
            advanceUntilIdle()
            assertTrue(vm.state.value.completed)
        }
    }

    @Test
    fun namedSaveFailure_keepsDraftAndDoesNotAutoSkip() = runTest {
        withMain {
            val repo = FakeProfiles()
            repo.failSave = IllegalStateException("disk")
            val vm = welcome(repo)
            advanceUntilIdle()
            vm.expandName()
            vm.onNameChange("Lan")
            vm.continueToApp()
            advanceUntilIdle()
            assertEquals(WelcomeSaveFailure.Named, vm.state.value.saveFailure)
            assertEquals("Lan", vm.state.value.name)
            assertFalse(vm.state.value.completed)
            assertEquals(0, repo.skips)
            assertFalse(vm.state.value.saving)
        }
    }

    @Test
    fun unnamedSaveFailure_doesNotComplete() = runTest {
        withMain {
            val repo = FakeProfiles()
            repo.failSave = IllegalStateException("disk")
            val vm = welcome(repo)
            advanceUntilIdle()
            vm.continueWithoutName()
            advanceUntilIdle()
            assertEquals(WelcomeSaveFailure.Unnamed, vm.state.value.saveFailure)
            assertFalse(vm.state.value.completed)
            assertEquals(1, repo.skips)
        }
    }

    @Test
    fun retryNamedSave_reusesTheSameNameIntent() = runTest {
        withMain {
            val repo = FakeProfiles()
            repo.failSave = IllegalStateException("disk")
            val vm = welcome(repo)
            advanceUntilIdle()
            vm.expandName()
            vm.onNameChange("  Minh  ")
            vm.continueToApp()
            advanceUntilIdle()
            repo.failSave = null
            vm.retryInitialization()
            advanceUntilIdle()
            assertTrue(vm.state.value.completed)
            assertEquals("Minh", assertIs<NameEdit.Confirm>(repo.patches.last().first.name).text)
            assertTrue(repo.patches.last().second)
        }
    }

    @Test
    fun failedName_canExplicitlyContinueWithoutName() = runTest {
        withMain {
            val repo = FakeProfiles()
            repo.failSave = IllegalStateException("disk")
            val vm = welcome(repo)
            advanceUntilIdle()
            vm.expandName()
            vm.onNameChange("Lan")
            vm.continueToApp()
            advanceUntilIdle()
            repo.failSave = null
            vm.continueWithoutName()
            advanceUntilIdle()
            assertTrue(vm.state.value.completed)
            assertEquals(1, repo.skips)
            assertTrue(repo.patches.all { it.first.name is NameEdit.Confirm })
        }
    }

    @Test
    fun rejectedPatch_exposesValidationAndStays() = runTest {
        withMain {
            val repo = FakeProfiles()
            repo.saveResult = ProfileSaveResult.Rejected(setOf(ProfileFieldError.NAME_TOO_LONG))
            val vm = welcome(repo)
            advanceUntilIdle()
            vm.expandName()
            vm.onNameChange("Lan")
            vm.continueToApp()
            advanceUntilIdle()
            assertEquals(ProfileFieldError.NAME_TOO_LONG, vm.state.value.nameError)
            assertFalse(vm.state.value.completed)
            assertNull(vm.state.value.saveFailure)
        }
    }

    @Test
    fun cancellation_doesNotBecomeSuccessOrGenericFailure() = runTest {
        withMain {
            val repo = FakeProfiles()
            val gate = CompletableDeferred<Unit>()
            repo.initGate = gate
            val vm = welcome(repo)
            advanceUntilIdle()
            gate.cancel()
            advanceUntilIdle()
            assertFalse(vm.state.value.completed)
            assertFalse(vm.state.value.loadFailed)
            assertNull(vm.state.value.saveFailure)
            val saveGate = CompletableDeferred<Unit>()
            val ready = FakeProfiles()
            ready.saveGate = saveGate
            val saving = welcome(ready)
            advanceUntilIdle()
            saving.expandName()
            saving.onNameChange("Lan")
            saving.continueToApp()
            advanceUntilIdle()
            saveGate.cancel()
            advanceUntilIdle()
            assertFalse(saving.state.value.completed)
            assertNull(saving.state.value.saveFailure)
        }
    }

    @Test
    fun committedWelcome_restoresCompletionWithoutAnotherWrite() = runTest {
        withMain {
            val repo = FakeProfiles()
            val vm = welcome(repo, settings = WelcomeFlags(true))
            advanceUntilIdle()
            assertTrue(vm.state.value.completed)
            assertEquals(0, repo.patches.size)
            assertEquals(0, repo.skips)
        }
    }

    @Test
    fun initializationFailure_retriesAndPreservesRestoredDraft() = runTest {
        withMain {
            val repo = FakeProfiles()
            repo.failInit = true
            val saved = SavedStateHandle(mapOf("wp2_name" to "Nháp", "wp2_name_expanded" to true))
            val vm = welcome(repo, saved)
            advanceUntilIdle()
            assertTrue(vm.state.value.loadFailed)
            assertEquals("Nháp", vm.state.value.name)
            assertTrue(vm.state.value.nameExpanded)
            repo.failInit = false
            vm.retryInitialization()
            advanceUntilIdle()
            assertFalse(vm.state.value.loadFailed)
            assertFalse(vm.state.value.loading)
            assertEquals("Nháp", vm.state.value.name)
            assertEquals(0, repo.patches.size)
        }
    }

    private fun welcome(
        repo: FakeProfiles,
        saved: SavedStateHandle = SavedStateHandle(),
        settings: SettingsRepository? = WelcomeFlags(false),
    ) = WelcomeViewModel(repo, settings, saved)

}

private class WelcomeFlags(var complete: Boolean) : SettingsRepository {
    override fun observeSound(userId: String): Flow<Boolean?> = flowOf(true)
    override suspend fun setSoundEnabled(userId: String, enabled: Boolean) = Unit
    override fun observeCharacterRenderMode(userId: String): Flow<String?> = flowOf("SPRITE")
    override suspend fun setCharacterRenderMode(userId: String, mode: String) = Unit
    override suspend fun onboardingComplete(userId: String): Boolean = complete
}

private class FakeProfiles : ProfileRepository {
    var profile = UserProfile(id = "user", displayName = "Bạn", preferredMode = "UNSET", createdAt = 1L, nameProvided = false)
    var initGate: CompletableDeferred<Unit>? = null
    var saveGate: CompletableDeferred<Unit>? = null
    var failInit = false
    var failSave: Throwable? = null
    var saveResult: ProfileSaveResult = ProfileSaveResult.Saved(true)
    val patches = mutableListOf<Pair<ProfilePatch, Boolean>>()
    var skips = 0

    override suspend fun initialize(): UserProfile {
        initGate?.await()
        if (failInit) error("init")
        return profile
    }

    override fun observeHome(): Flow<HomeSnapshot?> = flowOf(HomeSnapshot(profile, 50L))

    override suspend fun saveProfilePatch(patch: ProfilePatch, finishOnboarding: Boolean): ProfileSaveResult {
        patches += patch to finishOnboarding
        saveGate?.await()
        failSave?.let { throw it }
        return saveResult
    }

    override suspend fun skipOnboarding() {
        skips += 1
        saveGate?.await()
        failSave?.let { throw it }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
private inline fun runTestBody(block: () -> Unit) = block()

private suspend fun kotlinx.coroutines.test.TestScope.withMain(block: suspend kotlinx.coroutines.test.TestScope.() -> Unit) {
    Dispatchers.setMain(StandardTestDispatcher(testScheduler))
    try {
        block()
    } finally {
        Dispatchers.resetMain()
    }
}
