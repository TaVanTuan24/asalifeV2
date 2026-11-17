package io.github.tavantuan24.asalife.feature.schedule

import androidx.lifecycle.SavedStateHandle
import io.github.tavantuan24.asalife.data.remote.InterpretOutcome
import io.github.tavantuan24.asalife.data.remote.ScheduleInterpreter
import io.github.tavantuan24.asalife.domain.repository.MemoryScheduleRepository
import io.github.tavantuan24.asalife.domain.repository.ScheduleRepository
import io.github.tavantuan24.asalife.domain.repository.ScheduleWriteResult
import io.github.tavantuan24.asalife.domain.repository.SettingsRepository
import io.github.tavantuan24.asalife.domain.schedule.ScheduleCategory
import io.github.tavantuan24.asalife.domain.schedule.ScheduleInterval
import io.github.tavantuan24.asalife.domain.schedule.ScheduleWeekday
import io.github.tavantuan24.asalife.domain.time.TimeEnvironment
import io.github.tavantuan24.asalife.domain.time.TimeZoneProvider
import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.TimeZone

@OptIn(ExperimentalCoroutinesApi::class)
class Wp4ScheduleViewModelTest {
    @Test
    fun firstViewAndPreferenceRestore_keepExplicitSelection() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val explicit = model(MemoryScheduleRepository(), settings = MemoryPrefs(section = "Alarms", view = "Week"))
            explicit.setView(ScheduleView.Day)
            explicit.selectDay(ScheduleWeekday.FRIDAY)
            advanceUntilIdle()
            assertEquals(ScheduleView.Day, explicit.state.value.view)
            assertEquals(ScheduleWeekday.FRIDAY, explicit.state.value.selectedDay)

            val restored = model(MemoryScheduleRepository(), settings = MemoryPrefs(section = "Alarms", view = "Week"))
            advanceUntilIdle()
            assertEquals(ScheduleView.Week, restored.state.value.view)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun observationFailure_retriesWithoutErasingLastRows() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val repo = FlakyScheduleRepository(rule("kept"))
            val viewModel = model(repo)
            advanceUntilIdle()
            assertEquals("kept", viewModel.state.value.rules.single().id)
            repo.fail = true
            viewModel.retry()
            advanceUntilIdle()
            assertTrue(viewModel.state.value.loadError)
            assertEquals("kept", viewModel.state.value.rules.single().id)
            repo.fail = false
            repo.rows.value = listOf(rule("kept"), rule("next"))
            viewModel.retry()
            advanceUntilIdle()
            assertEquals(listOf("kept", "next"), viewModel.state.value.rules.map { it.id })
            assertEquals(false, viewModel.state.value.loadError)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun saveFailure_keepsRawDraftAndOriginalId() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val store = MemoryScheduleRepository()
            val viewModel = model(store)
            advanceUntilIdle()
            viewModel.beginAdd()
            val id = viewModel.state.value.editor?.id
            viewModel.edit(viewModel.state.value.editor!!.copy(title = "Học", start = "8:", end = "09:00"))
            viewModel.saveEditor()
            assertEquals("time", viewModel.state.value.editor?.error)
            assertEquals("8:", viewModel.state.value.editor?.start)
            store.failNext = true
            viewModel.edit(viewModel.state.value.editor!!.copy(start = "08:00", end = "09:00"))
            viewModel.saveEditor()
            advanceUntilIdle()
            assertEquals("save_failed", viewModel.state.value.message)
            assertEquals(id, viewModel.state.value.editor?.id)
            assertEquals("Học", viewModel.state.value.editor?.title)
            assertEquals(0, store.writes)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun rapidSave_writesOnceAndCancellationPropagates() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val gate = CompletableDeferred<Unit>()
            val store = HoldingScheduleRepository(gate)
            val viewModel = model(store)
            advanceUntilIdle()
            viewModel.beginAdd()
            viewModel.edit(viewModel.state.value.editor!!.copy(title = "Học", start = "08:00", end = "09:00"))
            viewModel.saveEditor()
            viewModel.saveEditor()
            assertEquals(true, viewModel.state.value.saving)
            gate.cancel()
            advanceUntilIdle()
            assertTrue(store.cancelled)
            assertEquals(0, store.writes)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun heldEditorSave_doesNotClearOrRestoreAReplacement() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val saved = CompletableDeferred<Unit>()
            val store = HoldingScheduleRepository(saved)
            val handle = SavedStateHandle()
            val viewModel = model(store, handle = handle)
            advanceUntilIdle()
            viewModel.beginAdd()
            viewModel.edit(viewModel.state.value.editor!!.copy(title = "Học A", start = "08:15", end = "09:15"))
            val id = viewModel.state.value.editor!!.id
            viewModel.saveEditor()
            advanceUntilIdle()
            assertEquals(true, viewModel.state.value.saving)
            viewModel.dismissEditor()
            viewModel.beginAdd()
            viewModel.edit(viewModel.state.value.editor!!.copy(title = "B", start = "07:00", end = "08:00"))
            assertEquals(id, viewModel.state.value.editor?.id)
            assertEquals("Học A", viewModel.state.value.editor?.title)
            assertEquals("08:15", viewModel.state.value.editor?.start)
            assertEquals(true, handle.get<Boolean>("wp4.schedule.editor"))
            saved.complete(Unit)
            advanceUntilIdle()
            assertEquals(null, viewModel.state.value.editor)
            assertEquals(false, handle.get<Boolean>("wp4.schedule.editor"))
            assertEquals("Học A", store.last?.title)
            assertEquals(8 * 60 + 15, store.last?.startMinute)
            viewModel.beginAdd()
            val replacement = viewModel.state.value.editor!!.id
            assertNotEquals(id, replacement)
            assertEquals(true, handle.get<Boolean>("wp4.schedule.editor"))

            val failedGate = CompletableDeferred<Unit>()
            val failedStore = HoldingScheduleRepository(failedGate)
            failedStore.fail = true
            val failedHandle = SavedStateHandle()
            val failed = model(failedStore, handle = failedHandle)
            advanceUntilIdle()
            failed.beginAdd()
            failed.edit(failed.state.value.editor!!.copy(title = "Học A", start = "08:15", end = "09:15"))
            val failedId = failed.state.value.editor!!.id
            failed.saveEditor()
            advanceUntilIdle()
            failed.dismissEditor()
            failed.beginAdd()
            failed.edit(failed.state.value.editor!!.copy(title = "B", start = "07:00", end = "08:00"))
            failedGate.complete(Unit)
            advanceUntilIdle()
            assertEquals(failedId, failed.state.value.editor?.id)
            assertEquals("Học A", failed.state.value.editor?.title)
            assertEquals("08:15", failed.state.value.editor?.start)
            assertEquals("save_failed", failed.state.value.message)
            assertEquals(true, failedHandle.get<Boolean>("wp4.schedule.editor"))
            assertEquals(0, failedStore.writes)
            assertEquals(null, failedStore.last)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun restoredDraft_doesNotWriteOrSend() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val handle = SavedStateHandle(
                mapOf(
                    "wp4.schedule.editor" to true,
                    "wp4.schedule.editor.id" to "draft-1",
                    "wp4.schedule.editor.creating" to true,
                    "wp4.schedule.editor.title" to "Nháp",
                    "wp4.schedule.editor.start" to "08:15",
                    "wp4.schedule.editor.end" to "09:15",
                    "wp4.schedule.editor.baseTitle" to "",
                    "wp4.schedule.editor.baseStart" to "08:30",
                    "wp4.schedule.editor.baseEnd" to "12:00",
                    "wp4.schedule.phrase" to "câu cũ",
                ),
            )
            val calls = CountingInterpreter()
            val store = MemoryScheduleRepository()
            val viewModel = model(store, calls, handle = handle, available = true)
            advanceUntilIdle()
            assertEquals("Nháp", viewModel.state.value.editor?.title)
            assertEquals("câu cũ", viewModel.state.value.phrase)
            assertEquals(0, calls.calls)
            assertEquals(0, store.writes)
            assertEquals(false, viewModel.state.value.asking)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun unavailableGate_blocksInterpreterAndKeepsManualSave() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val calls = CountingInterpreter()
            val store = MemoryScheduleRepository()
            val viewModel = model(store, calls, available = false)
            advanceUntilIdle()
            viewModel.setPhrase("Học thứ Hai 08:00-09:00")
            viewModel.interpret()
            viewModel.acceptPhraseConsent()
            advanceUntilIdle()
            assertEquals(0, calls.calls)
            viewModel.beginAdd()
            viewModel.edit(viewModel.state.value.editor!!.copy(title = "Học", start = "08:00", end = "09:00"))
            viewModel.saveEditor()
            advanceUntilIdle()
            assertEquals(1, store.writes)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun openExampleAndUnconsentedInterpret_makeZeroCalls() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val calls = CountingInterpreter()
            val viewModel = model(MemoryScheduleRepository(), calls, available = true)
            advanceUntilIdle()
            viewModel.openAi()
            viewModel.setPhrase("Học từ thứ Hai đến thứ Sáu, 08:30–11:30.")
            viewModel.interpret()
            advanceUntilIdle()
            assertEquals(0, calls.calls)
            assertEquals(true, viewModel.state.value.phraseConsentOpen)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun beginAdd_fromGridSlot_prefillsDayAndHour() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val viewModel = model(MemoryScheduleRepository())
            advanceUntilIdle()
            viewModel.beginAdd(ScheduleWeekday.WEDNESDAY, 1260, 1320)
            val editor = viewModel.state.value.editor!!
            assertEquals(ScheduleWeekday.WEDNESDAY.bit, editor.weekdaysMask)
            assertEquals("21:00", editor.start)
            assertEquals("22:00", editor.end)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun beginAdd_withoutSlot_keepsWeekdayDefault() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val viewModel = model(MemoryScheduleRepository())
            advanceUntilIdle()
            viewModel.beginAdd()
            val editor = viewModel.state.value.editor!!
            assertEquals(31, editor.weekdaysMask)
            assertEquals("08:30", editor.start)
            assertEquals("12:00", editor.end)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun setPhrase_keepsUpTo1000Chars() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val viewModel = model(MemoryScheduleRepository(), available = true)
            advanceUntilIdle()
            viewModel.setPhrase("x".repeat(1200))
            assertEquals(1000, viewModel.state.value.phrase.length)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun acceptedRequest_sendsOnceAndAlwaysOpensPreview() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val calls = CountingInterpreter(draft = true)
            val viewModel = model(MemoryScheduleRepository(), calls, available = true)
            advanceUntilIdle()
            viewModel.setPhrase("Học thứ Hai 08:30-09:30")
            viewModel.interpret()
            viewModel.acceptPhraseConsent()
            advanceUntilIdle()
            assertEquals(1, calls.calls)
            assertEquals(false, viewModel.state.value.sheetOpen)
            assertTrue(viewModel.state.value.preview != null)
            assertEquals(0, MemoryScheduleRepository().writes)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun cancelAndLateResponse_doNotReopenOrWrite() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val release = CompletableDeferred<Unit>()
            val calls = CountingInterpreter(release = release, draft = true)
            val store = MemoryScheduleRepository()
            val viewModel = model(store, calls, available = true)
            advanceUntilIdle()
            viewModel.setPhrase("Học thứ Hai 08:30-09:30")
            viewModel.interpret()
            viewModel.acceptPhraseConsent()
            advanceUntilIdle()
            viewModel.cancelPreview()
            release.complete(Unit)
            advanceUntilIdle()
            assertNull(viewModel.state.value.preview)
            assertEquals(0, store.writes)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun ambiguity_requiresExplicitConfirmation() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val calls = CountingInterpreter(draft = true, ambiguous = true)
            val store = MemoryScheduleRepository()
            val viewModel = model(store, calls, available = true)
            advanceUntilIdle()
            viewModel.setPhrase("mơ hồ")
            viewModel.interpret()
            viewModel.acceptPhraseConsent()
            advanceUntilIdle()
            viewModel.confirmPreview(false)
            advanceUntilIdle()
            assertEquals(0, store.writes)
            assertTrue(viewModel.state.value.preview != null)
            viewModel.confirmAmbiguity(0)
            viewModel.confirmPreview(false)
            advanceUntilIdle()
            assertEquals(1, store.writes)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun replacement_requiresCurrentAffectedRulesAndExplicitConfirm() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val store = MemoryScheduleRepository()
            store.save("user", rule("study-am", start = 8 * 60, end = 12 * 60))
            val calls = CountingInterpreter(draft = true)
            val viewModel = model(store, calls, available = true)
            advanceUntilIdle()
            viewModel.setPhrase("trùng")
            viewModel.interpret()
            viewModel.acceptPhraseConsent()
            advanceUntilIdle()
            assertTrue(viewModel.state.value.preview?.conflicts?.contains("study-am") == true)
            viewModel.confirmPreview(true)
            advanceUntilIdle()
            assertEquals(1, store.writes)
            viewModel.requestReplace()
            store.save("user", rule("other", start = 9 * 60, end = 10 * 60, title = "Khác"))
            advanceUntilIdle()
            viewModel.confirmPreview(true)
            advanceUntilIdle()
            assertTrue(store.list("user").any { it.id == "study-am" })
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun failedConfirm_keepsPreviewAndOriginalRules() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val store = MemoryScheduleRepository()
            val calls = CountingInterpreter(draft = true)
            val viewModel = model(store, calls, available = true)
            advanceUntilIdle()
            viewModel.setPhrase("mới")
            viewModel.interpret()
            viewModel.acceptPhraseConsent()
            advanceUntilIdle()
            store.failNext = true
            viewModel.confirmPreview(false)
            advanceUntilIdle()
            assertEquals("save_failed", viewModel.state.value.message)
            assertTrue(viewModel.state.value.preview != null)
            assertTrue(store.list("user").isEmpty())
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun restoredEdit_preservesExceptionDatesBeforeObservation() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val store = MemoryScheduleRepository()
            store.save("user", rule("study-am").copy(exceptionDates = setOf("2026-11-18")))
            val handle = SavedStateHandle(
                mapOf(
                    "wp4.schedule.editor" to true,
                    "wp4.schedule.editor.id" to "study-am",
                    "wp4.schedule.editor.creating" to false,
                    "wp4.schedule.editor.title" to "Học",
                    "wp4.schedule.editor.start" to "08:30",
                    "wp4.schedule.editor.end" to "09:30",
                    "wp4.schedule.editor.mask" to ScheduleWeekday.WEDNESDAY.bit,
                    "wp4.schedule.editor.baseTitle" to "Học",
                    "wp4.schedule.editor.baseStart" to "08:30",
                    "wp4.schedule.editor.baseEnd" to "09:30",
                    "wp4.schedule.editor.baseMask" to ScheduleWeekday.WEDNESDAY.bit,
                ),
            )
            val viewModel = model(store, handle = handle)
            viewModel.edit(viewModel.state.value.editor!!.copy(title = "Học mới"))
            viewModel.saveEditor()
            advanceUntilIdle()
            val saved = store.list("user").single()
            assertEquals(setOf("2026-11-18"), saved.exceptionDates)
            assertEquals("Học mới", saved.title)
            assertEquals(null, viewModel.state.value.editor)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun restoredEdit_blocksSaveWhenThePersistedRuleCannotBeRead() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val store = ListFailingScheduleRepository(rule("study-am").copy(exceptionDates = setOf("2026-11-18")))
            val handle = SavedStateHandle(
                mapOf(
                    "wp4.schedule.editor" to true,
                    "wp4.schedule.editor.id" to "study-am",
                    "wp4.schedule.editor.creating" to false,
                    "wp4.schedule.editor.title" to "Học",
                    "wp4.schedule.editor.start" to "08:30",
                    "wp4.schedule.editor.end" to "09:30",
                    "wp4.schedule.editor.mask" to ScheduleWeekday.WEDNESDAY.bit,
                ),
            )
            val viewModel = model(store, handle = handle)
            viewModel.saveEditor()
            advanceUntilIdle()
            assertEquals(0, store.writes)
            assertEquals(setOf("2026-11-18"), store.rows.value.single().exceptionDates)
            assertEquals("missing", viewModel.state.value.editor?.error)
            assertEquals(false, viewModel.state.value.saving)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun confirmReplace_dropsStaleIdsAfterIdentityResolves() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val gate = CompletableDeferred<Unit>()
            var calls = 0
            val store = MemoryScheduleRepository()
            store.save("user", rule("study-am", start = 8 * 60, end = 12 * 60))
            val viewModel = ScheduleViewModel(
                userId = {
                    calls += 1
                    if (calls > 1) gate.await()
                    "user"
                },
                repository = store,
                interpreter = CountingInterpreter(draft = true),
                time = fixedTime(),
                interpretationAvailable = true,
            )
            advanceUntilIdle()
            viewModel.setPhrase("trùng")
            viewModel.interpret()
            viewModel.acceptPhraseConsent()
            advanceUntilIdle()
            viewModel.requestReplace()
            val writes = store.writes
            viewModel.confirmPreview(true)
            store.save("user", rule("other", start = 9 * 60, end = 10 * 60, title = "Khác"))
            advanceUntilIdle()
            gate.complete(Unit)
            advanceUntilIdle()
            assertEquals(writes + 1, store.writes)
            assertTrue(store.list("user").any { it.id == "study-am" })
            assertEquals(false, viewModel.state.value.saving)
            assertEquals(false, viewModel.state.value.replaceConfirmationOpen)
        } finally {
            Dispatchers.resetMain()
        }
    }

    private fun model(
        store: ScheduleRepository,
        interpreter: ScheduleInterpreter = CountingInterpreter(),
        settings: SettingsRepository? = null,
        handle: SavedStateHandle = SavedStateHandle(),
        available: Boolean = false,
    ) = ScheduleViewModel(
        { "user" },
        store,
        interpreter,
        fixedTime(),
        settings,
        interpretationAvailable = available,
        savedStateHandle = handle,
    )

    private fun fixedTime() = TimeEnvironment(
        clock = object : Clock {
            override fun now(): Instant = Instant.parse("2026-11-11T00:00:00Z")
        },
        timeZoneProvider = TimeZoneProvider { TimeZone.of("Asia/Saigon") },
    )

    private fun rule(
        id: String,
        start: Int = 8 * 60 + 30,
        end: Int = 9 * 60 + 30,
        title: String = "Học",
    ) = ScheduleInterval(id, title, ScheduleCategory.STUDY, ScheduleWeekday.WEDNESDAY.bit, start, end)

}

private class MemoryPrefs(section: String?, view: String?) : SettingsRepository {
    private val sections = MutableStateFlow(section)
    private val views = MutableStateFlow(view)
    override fun observeSound(userId: String) = MutableStateFlow<Boolean?>(true)
    override suspend fun setSoundEnabled(userId: String, enabled: Boolean) = Unit
    override fun observeCharacterRenderMode(userId: String) = MutableStateFlow<String?>("SPRITE")
    override suspend fun setCharacterRenderMode(userId: String, mode: String) = Unit
    override fun observePlannerSection(userId: String) = sections
    override suspend fun setPlannerSection(userId: String, section: String) { sections.value = section }
    override fun observeScheduleView(userId: String) = views
    override suspend fun setScheduleView(userId: String, view: String) { views.value = view }
}

private class CountingInterpreter(
    private val draft: Boolean = false,
    private val ambiguous: Boolean = false,
    private val release: CompletableDeferred<Unit>? = null,
) : ScheduleInterpreter {
    var calls = 0
    override suspend fun interpret(text: String): InterpretOutcome {
        calls += 1
        release?.await()
        return if (draft) {
            InterpretOutcome.Draft(
                listOf(
                    ScheduleInterval(
                        id = "draft",
                        title = "Học",
                        category = ScheduleCategory.STUDY,
                        weekdaysMask = ScheduleWeekday.WEDNESDAY.bit,
                        startMinute = 9 * 60,
                        endMinute = 10 * 60,
                        ambiguous = ambiguous,
                    ),
                ),
                null,
            )
        } else {
            InterpretOutcome.Failed("offline")
        }
    }
}

private class FlakyScheduleRepository(initial: ScheduleInterval) : ScheduleRepository {
    val rows = MutableStateFlow(listOf(initial))
    var fail = false
    override fun observe(userId: String): Flow<List<ScheduleInterval>> = flow {
        if (fail) error("read failed")
        emit(rows.value)
        rows.map { it }.collect { emit(it) }
    }
    override suspend fun list(userId: String) = rows.value
    override suspend fun save(userId: String, interval: ScheduleInterval) = ScheduleWriteResult.Saved
    override suspend fun delete(userId: String, id: String) = ScheduleWriteResult.Saved
    override suspend fun skipDate(userId: String, id: String, date: String) = ScheduleWriteResult.Saved
    override suspend fun confirm(userId: String, drafts: List<ScheduleInterval>, replaceIds: Set<String>) = ScheduleWriteResult.Saved
}

private class HoldingScheduleRepository(private val gate: CompletableDeferred<Unit>) : ScheduleRepository {
    var writes = 0
    var cancelled = false
    var fail = false
    var last: ScheduleInterval? = null
    private val rows = MutableStateFlow<List<ScheduleInterval>>(emptyList())
    override fun observe(userId: String): Flow<List<ScheduleInterval>> = rows
    override suspend fun list(userId: String) = rows.value
    override suspend fun save(userId: String, interval: ScheduleInterval): ScheduleWriteResult {
        try {
            gate.await()
        } catch (error: CancellationException) {
            cancelled = true
            throw error
        }
        if (fail) return ScheduleWriteResult.Failed("save_failed")
        writes += 1
        last = interval
        rows.value = rows.value + interval
        return ScheduleWriteResult.Saved
    }
    override suspend fun delete(userId: String, id: String) = ScheduleWriteResult.Saved
    override suspend fun skipDate(userId: String, id: String, date: String) = ScheduleWriteResult.Saved
    override suspend fun confirm(userId: String, drafts: List<ScheduleInterval>, replaceIds: Set<String>) = ScheduleWriteResult.Saved
}

private class ListFailingScheduleRepository(initial: ScheduleInterval) : ScheduleRepository {
    val rows = MutableStateFlow(listOf(initial))
    var writes = 0
    override fun observe(userId: String): Flow<List<ScheduleInterval>> = flow {
        emit(emptyList())
        kotlinx.coroutines.awaitCancellation()
    }
    override suspend fun list(userId: String): List<ScheduleInterval> = error("io")
    override suspend fun save(userId: String, interval: ScheduleInterval): ScheduleWriteResult {
        writes += 1
        return ScheduleWriteResult.Saved
    }
    override suspend fun delete(userId: String, id: String) = ScheduleWriteResult.Saved
    override suspend fun skipDate(userId: String, id: String, date: String) = ScheduleWriteResult.Saved
    override suspend fun confirm(userId: String, drafts: List<ScheduleInterval>, replaceIds: Set<String>) = ScheduleWriteResult.Saved
}
