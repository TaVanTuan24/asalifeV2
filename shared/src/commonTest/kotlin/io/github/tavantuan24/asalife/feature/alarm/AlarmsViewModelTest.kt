package io.github.tavantuan24.asalife.feature.alarm

import androidx.lifecycle.SavedStateHandle
import io.github.tavantuan24.asalife.domain.alarm.AlarmLimits
import io.github.tavantuan24.asalife.domain.alarm.AlarmSession
import io.github.tavantuan24.asalife.domain.alarm.ClaimAlarmRewardResult
import io.github.tavantuan24.asalife.domain.model.Alarm
import io.github.tavantuan24.asalife.domain.model.AlarmDraft
import io.github.tavantuan24.asalife.domain.model.SaveAlarmResult
import io.github.tavantuan24.asalife.domain.repository.AlarmRepository
import io.github.tavantuan24.asalife.domain.repository.RescheduleReport
import io.github.tavantuan24.asalife.domain.time.TimeEnvironment
import io.github.tavantuan24.asalife.domain.time.TimeZoneProvider
import io.github.tavantuan24.asalife.domain.usecase.RescheduleAllAlarmsUseCase
import io.github.tavantuan24.asalife.platform.AlarmPermissionMonitor
import io.github.tavantuan24.asalife.platform.AlarmCapability
import io.github.tavantuan24.asalife.platform.AlarmPermissionSnapshot
import io.github.tavantuan24.asalife.platform.AlarmRule
import io.github.tavantuan24.asalife.platform.AlarmScheduler
import io.github.tavantuan24.asalife.platform.ScheduleResult
import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone

@OptIn(ExperimentalCoroutinesApi::class)
class AlarmsViewModelTest {
    @Test
    fun saveWithoutExact_opensConsentAndKeepsDraft() = runTest {
        val harness = harness()
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val viewModel = harness.model()
            advanceUntilIdle()
            viewModel.startCreate()
            val id = viewModel.state.value.draft.id
            viewModel.save()
            assertEquals(AlarmPage.EXACT_CONSENT, viewModel.state.value.page)
            assertEquals(id, viewModel.state.value.draft.id)
            assertEquals(0, harness.repo.upserts)
            assertEquals(0, harness.permissions.exactOpens)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun trial_opensAOneTimeAlarmTwoMinutesAhead_andSavesNothingYet() = runTest {
        val harness = harness()
        // 06:58:40 in Saigon: the trial rings at 07:00, 80 seconds later.
        harness.clock.instant = Instant.parse("2026-11-10T23:58:40Z")
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val viewModel = harness.model()
            advanceUntilIdle()
            viewModel.startTrial()
            val state = viewModel.state.value
            assertEquals(AlarmPage.EDIT, state.page)
            assertEquals("Báo thức thử", state.draft.label)
            assertEquals(0, state.draft.weekdays)
            assertEquals(AlarmTimeInput("07", "00"), state.timeInput)
            assertEquals(0, harness.repo.upserts)
            // Saving still asks for exact-alarm consent like any other alarm.
            viewModel.save()
            assertEquals(AlarmPage.EXACT_CONSENT, viewModel.state.value.page)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun challengeToggle_isAnUnsavedChange_andSurvivesProcessRestore() = runTest {
        val harness = harness()
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val handle = SavedStateHandle()
            val viewModel = harness.model(handle)
            advanceUntilIdle()
            viewModel.startCreate()
            assertEquals(false, viewModel.state.value.draft.dismissChallenge)
            viewModel.updateDraft(viewModel.state.value.draft.copy(dismissChallenge = true))
            assertEquals(true, viewModel.state.value.draft.dismissChallenge)
            viewModel.requestBack()
            assertEquals(true, viewModel.state.value.discardConfirmationOpen)
            val restored = harness.model(handle)
            advanceUntilIdle()
            assertEquals(true, restored.state.value.draft.dismissChallenge)
            assertEquals(false, restored.state.value.baselineChallenge)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun declineExact_returnsToEditorAndExplicitSaveUsesFallback() = runTest {
        val harness = harness()
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val viewModel = harness.model()
            advanceUntilIdle()
            viewModel.startCreate()
            viewModel.save()
            viewModel.declineExact()
            assertEquals(AlarmPage.EDIT, viewModel.state.value.page)
            assertEquals(true, viewModel.state.value.inexactAcknowledged)
            viewModel.save()
            advanceUntilIdle()
            assertEquals(1, harness.repo.upserts)
            assertEquals(AlarmPage.LIST, viewModel.state.value.page)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun settingsResume_rechecksPermissionWithoutAutoSaving() = runTest {
        val harness = harness()
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val viewModel = harness.model()
            advanceUntilIdle()
            viewModel.startCreate()
            viewModel.save()
            viewModel.allowExact()
            assertEquals(1, harness.permissions.exactOpens)
            viewModel.onResume()
            assertEquals(AlarmPage.EXACT_CONSENT, viewModel.state.value.page)
            assertEquals(0, harness.repo.upserts)
            harness.permissions.snapshot = AlarmPermissionSnapshot(exactGranted = true)
            viewModel.allowExact()
            viewModel.onResume()
            assertEquals(AlarmPage.EDIT, viewModel.state.value.page)
            assertEquals(0, harness.repo.upserts)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun listConsent_returnsToListAndNeverPromptsOnVisit() = runTest {
        val harness = harness()
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val viewModel = harness.model()
            advanceUntilIdle()
            assertEquals(0, harness.permissions.exactOpens)
            viewModel.onResume()
            assertEquals(AlarmPage.LIST, viewModel.state.value.page)
            viewModel.openExactConsent()
            viewModel.requestBack()
            assertEquals(AlarmPage.LIST, viewModel.state.value.page)
            viewModel.openExactConsent()
            viewModel.declineExact()
            assertEquals(AlarmPage.LIST, viewModel.state.value.page)
            assertEquals(0, harness.permissions.exactOpens)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun failedSaveAndToggle_keepDraftAndPersistedRows() = runTest {
        val harness = harness()
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val viewModel = harness.model()
            advanceUntilIdle()
            viewModel.startCreate()
            viewModel.declinePath()
            harness.repo.failSave = true
            viewModel.save()
            advanceUntilIdle()
            assertEquals("save_failed", viewModel.state.value.message)
            assertEquals(AlarmPage.EDIT, viewModel.state.value.page)
            harness.repo.failSave = false
            viewModel.save()
            advanceUntilIdle()
            val id = harness.repo.rows.value.single().id
            harness.repo.failToggle = true
            viewModel.toggle(id, false)
            advanceUntilIdle()
            assertEquals(true, harness.repo.rows.value.single().enabled)
            assertEquals(true, viewModel.state.value.alarms.single().enabled)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun toggle_publishesSavedSwitchWithoutWaitingForObservation() = runTest {
        val harness = harness()
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val viewModel = harness.model()
            advanceUntilIdle()
            viewModel.startCreate()
            viewModel.declinePath()
            viewModel.save()
            advanceUntilIdle()
            val id = harness.repo.rows.value.single().id
            harness.repo.deferToggleEmit = true
            harness.repo.failReschedule = true
            viewModel.toggle(id, false)
            advanceUntilIdle()
            assertEquals(false, viewModel.state.value.alarms.single().enabled)
            assertEquals("schedule_failed", viewModel.state.value.message)
            assertEquals(emptySet(), viewModel.state.value.busyAlarmIds)
            assertEquals(true, harness.repo.rows.value.single().enabled)
            viewModel.onResume()
            assertEquals(false, viewModel.state.value.alarms.single().enabled)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun rapidSaveAndPostCommitRescheduleFailure_reuseOneAlarmId() = runTest {
        val harness = harness()
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val gate = CompletableDeferred<Unit>()
            harness.repo.hold = gate
            val viewModel = harness.model()
            advanceUntilIdle()
            viewModel.startCreate()
            viewModel.declinePath()
            viewModel.save()
            viewModel.save()
            gate.complete(Unit)
            harness.repo.failReschedule = true
            advanceUntilIdle()
            assertEquals(1, harness.repo.upserts)
            val id = harness.repo.rows.value.single().id
            assertEquals("schedule_failed", viewModel.state.value.message)
            harness.repo.failReschedule = false
            viewModel.save()
            advanceUntilIdle()
            assertEquals(listOf(id), harness.repo.rows.value.map { it.id })
            assertEquals(2, harness.repo.upserts)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun heldSave_doesNotReplaceALaterDraftOrRetryOverIt() = runTest {
        val harness = harness()
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            harness.permissions.snapshot = AlarmPermissionSnapshot(exactGranted = true)
            val gate = CompletableDeferred<Unit>()
            harness.repo.hold = gate
            val viewModel = harness.model()
            advanceUntilIdle()
            viewModel.startCreate()
            viewModel.updateTimeInput(AlarmTimeInput("08", "15"))
            viewModel.updateDraft(viewModel.state.value.draft.copy(label = "A"))
            val id = viewModel.state.value.draft.id
            viewModel.save()
            advanceUntilIdle()
            assertEquals(true, viewModel.state.value.saving)
            viewModel.requestBack()
            viewModel.discardDraft()
            viewModel.startCreate()
            viewModel.updateTimeInput(AlarmTimeInput("07", "00"))
            viewModel.updateDraft(viewModel.state.value.draft.copy(label = "B"))
            assertEquals(id, viewModel.state.value.draft.id)
            assertEquals("A", viewModel.state.value.draft.label)
            assertEquals("08", viewModel.state.value.timeInput.hourText)
            assertEquals("15", viewModel.state.value.timeInput.minuteText)
            assertEquals(false, viewModel.state.value.discardConfirmationOpen)
            assertEquals(AlarmPage.EDIT, viewModel.state.value.page)
            harness.repo.failReschedule = true
            gate.complete(Unit)
            advanceUntilIdle()
            assertEquals("schedule_failed", viewModel.state.value.message)
            assertEquals(id, viewModel.state.value.draft.id)
            assertEquals(8, viewModel.state.value.draft.hour)
            assertEquals(15, viewModel.state.value.draft.minute)
            assertEquals("08", viewModel.state.value.timeInput.hourText)
            assertEquals(8, harness.repo.rows.value.single().hour)
            assertEquals(15, harness.repo.rows.value.single().minute)
            harness.repo.failReschedule = false
            viewModel.save()
            advanceUntilIdle()
            assertEquals(listOf(id), harness.repo.rows.value.map { it.id })
            assertEquals(8, harness.repo.rows.value.single().hour)
            assertEquals(15, harness.repo.rows.value.single().minute)
            assertEquals(2, harness.repo.upserts)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun restoredEditorAndConsent_doNotLaunchOrWrite() = runTest {
        val harness = harness()
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val handle = SavedStateHandle(
                mapOf(
                    "wp4.alarm.page" to "EXACT_CONSENT",
                    "wp4.alarm.id" to "draft-7",
                    "wp4.alarm.label" to "Dậy",
                    "wp4.alarm.hour" to "07",
                    "wp4.alarm.minute" to "00",
                    "wp4.alarm.creating" to true,
                    "wp4.alarm.origin" to "Editor",
                ),
            )
            val viewModel = harness.model(handle)
            advanceUntilIdle()
            viewModel.onResume()
            assertEquals(0, harness.repo.upserts)
            assertEquals(0, harness.permissions.exactOpens)
            assertEquals("draft-7", viewModel.state.value.draft.id)
            assertEquals(AlarmPage.EXACT_CONSENT, viewModel.state.value.page)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun processRestore_keepsSystemReturn_andRoutesBackToList() = runTest {
        val harness = harness()
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val handle = SavedStateHandle()
            val first = harness.model(handle)
            advanceUntilIdle()
            first.openExactConsent()
            first.allowExact()
            // The process dies while the user is in system settings; a new view model reads the same handle.
            val restored = harness.model(handle)
            advanceUntilIdle()
            assertTrue(restored.state.value.awaitingSystemReturn)
            harness.permissions.snapshot = harness.permissions.snapshot.copy(exactGranted = true)
            restored.onResume()
            assertEquals(AlarmPage.LIST, restored.state.value.page)
            assertEquals(false, restored.state.value.awaitingSystemReturn)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun declinedFullScreenConsent_staysDeclinedAfterRestore() = runTest {
        val harness = harness()
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val handle = SavedStateHandle()
            val first = harness.model(handle)
            advanceUntilIdle()
            first.openFullScreenConsent()
            first.declineFullScreen()
            val restored = harness.model(handle)
            advanceUntilIdle()
            assertEquals(AlarmPage.LIST, restored.state.value.page)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun draftAndListNextTrigger_refreshOnTimeZoneChangeAndResume() = runTest {
        val harness = harness()
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val viewModel = harness.model()
            advanceUntilIdle()
            viewModel.startCreate()
            viewModel.declinePath()
            viewModel.save()
            advanceUntilIdle()
            val before = viewModel.state.value.alarms.single().nextTrigger
            harness.zone.id = "America/Los_Angeles"
            harness.changes.emit(Unit)
            advanceUntilIdle()
            val after = viewModel.state.value.alarms.single().nextTrigger
            assertTrue(before != after)
            viewModel.onResume()
            assertEquals(after, viewModel.state.value.alarms.single().nextTrigger)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun deleteRequiresConfirm_andFailureKeepsRow() = runTest {
        val harness = harness()
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val viewModel = harness.model()
            advanceUntilIdle()
            viewModel.startCreate()
            viewModel.declinePath()
            viewModel.save()
            advanceUntilIdle()
            val id = harness.repo.rows.value.single().id
            viewModel.startEdit(id)
            viewModel.requestDelete()
            assertEquals(true, viewModel.state.value.deleteConfirmationOpen)
            viewModel.cancelDelete()
            assertEquals(1, harness.repo.rows.value.size)
            harness.repo.failDelete = true
            viewModel.requestDelete()
            viewModel.confirmDelete()
            advanceUntilIdle()
            assertEquals(1, harness.repo.rows.value.size)
            harness.repo.failDelete = false
            viewModel.confirmDelete()
            advanceUntilIdle()
            assertEquals(0, harness.repo.rows.value.size)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun limitAndUnsupportedRepository_doNotOfferFakeSuccess() = runTest {
        val harness = harness()
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            repeat(AlarmLimits.MAX_ALARMS) { index ->
                harness.repo.rows.value = harness.repo.rows.value + sample(index)
            }
            val viewModel = harness.model()
            advanceUntilIdle()
            viewModel.startCreate()
            assertEquals("limit", viewModel.state.value.message)
            assertEquals(AlarmPage.LIST, viewModel.state.value.page)
            assertEquals(AlarmLimits.MAX_ALARMS, harness.repo.rows.value.size)

            val unsupported = harness()
            unsupported.repo.unsupported = true
            val blocked = unsupported.model()
            advanceUntilIdle()
            assertEquals(false, blocked.state.value.supported)
            blocked.startCreate()
            blocked.save()
            advanceUntilIdle()
            assertEquals(0, unsupported.repo.upserts)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun retry_restartsOneObserverSoLaterSavesAppear() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val harness = harness()
            harness.repo.failObserveOnce = true
            val viewModel = harness.model()
            advanceUntilIdle()
            assertTrue(viewModel.state.value.loadError)
            viewModel.retry()
            advanceUntilIdle()
            assertEquals(false, viewModel.state.value.loadError)
            harness.repo.rows.value = listOf(sample(1))
            advanceUntilIdle()
            assertEquals(listOf("a1"), viewModel.state.value.alarms.map { it.id })
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun resumeAfterObservationFailure_keepsRetryUntilTheNextRead() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val harness = harness()
            harness.repo.rows.value = listOf(sample(1))
            harness.repo.failObserveOnce = true
            val viewModel = harness.model()
            advanceUntilIdle()
            assertEquals(true, viewModel.state.value.loadError)
            assertEquals(listOf("a1"), viewModel.state.value.alarms.map { it.id })
            viewModel.onResume()
            assertEquals(true, viewModel.state.value.loadError)
            assertEquals(listOf("a1"), viewModel.state.value.alarms.map { it.id })
            viewModel.retry()
            advanceUntilIdle()
            assertEquals(false, viewModel.state.value.loadError)
            assertEquals(listOf("a1"), viewModel.state.value.alarms.map { it.id })
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun saveWithNotificationsOff_asksForThemAndStillSaves() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val harness = harness()
            harness.permissions.snapshot = AlarmPermissionSnapshot(exactGranted = true, notificationsEnabled = false)
            val viewModel = harness.model()
            advanceUntilIdle()
            viewModel.startCreate()
            viewModel.save()
            advanceUntilIdle()
            assertEquals(1, harness.permissions.notificationRequests)
            assertEquals(1, harness.repo.upserts)
            assertEquals(AlarmPage.LIST, viewModel.state.value.page)

            harness.permissions.snapshot = AlarmPermissionSnapshot(exactGranted = true, notificationsEnabled = true)
            viewModel.onResume()
            viewModel.startCreate()
            viewModel.save()
            advanceUntilIdle()
            assertEquals(1, harness.permissions.notificationRequests)
        } finally {
            Dispatchers.resetMain()
        }
    }

    private fun AlarmsViewModel.declinePath() {
        save()
        declineExact()
    }

    private fun harness() = Harness()

    private class Harness {
        val repo = FakeAlarmRepository()
        val permissions = FakePermissions()
        val clock = MutableClock(Instant.parse("2026-11-11T00:00:00Z"))
        val zone = MutableZone("Asia/Saigon")
        val changes = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
        val time = TimeEnvironment(clock, zone)
        fun model(handle: SavedStateHandle = SavedStateHandle()) = AlarmsViewModel(
            alarms = repo,
            reschedule = RescheduleAllAlarmsUseCase(repo, NoScheduler),
            permissions = permissions,
            time = time,
            scheduler = NoScheduler,
            timeChanges = changes,
            savedStateHandle = handle,
        )
    }
}

private class MutableClock(var instant: Instant) : Clock {
    override fun now(): Instant = instant
}

private class MutableZone(var id: String) : TimeZoneProvider {
    override fun current(): TimeZone = TimeZone.of(id)
}

internal object NoScheduler : AlarmScheduler {
    override suspend fun schedule(rule: AlarmRule) = ScheduleResult.Success(rule.id, AlarmCapability.Inexact, 0L)
    override suspend fun scheduleSnooze(alarmId: String, triggerAtEpochMillis: Long, originEpochMillis: Long) =
        ScheduleResult.Success(alarmId, AlarmCapability.Inexact, triggerAtEpochMillis)
    override suspend fun cancel(alarmId: String) = Unit
    override fun capability() = AlarmCapability.Inexact
}

internal class FakePermissions : AlarmPermissionMonitor {
    var snapshot = AlarmPermissionSnapshot()
    var exactOpens = 0
    override fun current() = snapshot
    override fun openExactAlarmSettings() { exactOpens += 1 }
    override fun openNotificationSettings() = Unit
    override fun openFullScreenIntentSettings() = Unit
    override fun openBatterySettings() = Unit
    var notificationRequests = 0
    override fun requestNotifications() { notificationRequests += 1 }
}

internal class FakeAlarmRepository : AlarmRepository {
    val rows = MutableStateFlow<List<Alarm>>(emptyList())
    var upserts = 0
    var failSave = false
    var failToggle = false
    var failDelete = false
    var failReschedule = false
    var unsupported = false
    var failObserveOnce = false
    var hold: CompletableDeferred<Unit>? = null
    var deferToggleEmit = false
    override fun observe(): Flow<List<Alarm>> = when {
        unsupported -> kotlinx.coroutines.flow.flow { throw UnsupportedOperationException("unsupported") }
        failObserveOnce -> kotlinx.coroutines.flow.flow {
            failObserveOnce = false
            emit(rows.value)
            error("ended")
        }
        else -> rows
    }
    override suspend fun list() = rows.value
    override suspend fun count() = rows.value.size
    override suspend fun find(id: String) = rows.value.firstOrNull { it.id == id }
    override suspend fun upsert(draft: AlarmDraft): SaveAlarmResult {
        hold?.await()
        hold = null
        if (failSave) error("save")
        if (rows.value.none { it.id == draft.id } && rows.value.size >= AlarmLimits.MAX_ALARMS) return SaveAlarmResult.LimitReached
        upserts += 1
        val id = draft.id ?: "missing"
        val alarm = sampleAlarm(id, draft)
        rows.value = rows.value.filterNot { it.id == id } + alarm
        return SaveAlarmResult.Saved(alarm)
    }
    override suspend fun setEnabled(id: String, enabled: Boolean): Alarm? {
        if (failToggle) error("toggle")
        val current = rows.value.firstOrNull { it.id == id } ?: return null
        val updated = current.copy(enabled = enabled)
        if (deferToggleEmit) return updated
        rows.value = rows.value.map { if (it.id == id) updated else it }
        return updated
    }
    override suspend fun delete(id: String) {
        if (failDelete) error("delete")
        rows.value = rows.value.filterNot { it.id == id }
    }
    override suspend fun setScheduledTrigger(id: String, triggerAt: Instant?) = Unit
    override suspend fun beginRinging(alarmId: String, scheduledAt: Instant, ringStartedAt: Instant, systemTriggered: Boolean): AlarmSession? = null
    override suspend fun findSession(sessionId: String): AlarmSession? = null
    override suspend fun snooze(sessionId: String, now: Instant): AlarmSession? = null
    override suspend fun resumeSnooze(sessionId: String, now: Instant): AlarmSession? = null
    override suspend fun dismissAndClaim(sessionId: String, claimDate: LocalDate?, decidedAt: Instant?) =
        ClaimAlarmRewardResult.Denied(io.github.tavantuan24.asalife.domain.alarm.AlarmRewardDenial.NOT_DISMISSED)
    override suspend fun timeout(sessionId: String, now: Instant) =
        ClaimAlarmRewardResult.Denied(io.github.tavantuan24.asalife.domain.alarm.AlarmRewardDenial.NOT_DISMISSED)
    override suspend fun reschedule(activeAlarmId: String?, activeScheduledAt: Instant?): RescheduleReport {
        if (failReschedule) error("reschedule")
        return RescheduleReport(emptyList(), emptyList(), emptyList(), emptyList())
    }
    override suspend fun advanceAfterOccurrence(alarmId: String): Alarm? = null
    override suspend fun ringingSessions(): List<AlarmSession> = emptyList()
    override suspend fun snoozedSessions(): List<AlarmSession> = emptyList()
    override suspend fun recordMiss(alarmId: String, scheduledAt: Instant) = false
    override suspend fun recordSnooze(sessionId: String, until: Instant, count: Int): AlarmSession? = null
}

private fun sample(index: Int) = sampleAlarm("a$index", AlarmDraft(id = "a$index", label = "A$index", hour = index, minute = 0))

internal fun sampleAlarm(id: String, draft: AlarmDraft) = Alarm(
    id = id,
    userId = "user",
    label = draft.label.ifBlank { "Báo thức" },
    hour = draft.hour,
    minute = draft.minute,
    weekdays = draft.weekdays,
    enabled = draft.enabled,
    speechAssetKey = "voice",
    createdAt = Instant.parse("2026-11-11T00:00:00Z"),
    createdOrEditedAt = Instant.parse("2026-11-11T00:00:00Z"),
    scheduledTriggerAt = null,
)
