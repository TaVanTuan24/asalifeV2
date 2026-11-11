package io.github.tavantuan24.asalife.feature.home

import androidx.lifecycle.viewModelScope
import io.github.tavantuan24.asalife.domain.alarm.AlarmSession
import io.github.tavantuan24.asalife.domain.alarm.ClaimAlarmRewardResult
import io.github.tavantuan24.asalife.domain.model.Alarm
import io.github.tavantuan24.asalife.domain.model.AlarmDraft
import io.github.tavantuan24.asalife.domain.model.HomeSnapshot
import io.github.tavantuan24.asalife.domain.model.SaveAlarmResult
import io.github.tavantuan24.asalife.domain.model.UserProfile
import io.github.tavantuan24.asalife.domain.repository.AlarmRepository
import io.github.tavantuan24.asalife.domain.repository.ProfileRepository
import io.github.tavantuan24.asalife.domain.repository.RescheduleReport
import io.github.tavantuan24.asalife.domain.repository.ScheduleRepository
import io.github.tavantuan24.asalife.domain.repository.ScheduleWriteResult
import io.github.tavantuan24.asalife.domain.schedule.ScheduleCategory
import io.github.tavantuan24.asalife.domain.schedule.ScheduleInterval
import io.github.tavantuan24.asalife.domain.schedule.ScheduleWeekday
import io.github.tavantuan24.asalife.domain.time.TimeEnvironment
import io.github.tavantuan24.asalife.domain.time.TimeZoneProvider
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.TimeZone

@OptIn(ExperimentalCoroutinesApi::class)
class HomeSummaryViewModelTest {
    @Test
    fun alarmFailure_doesNotEraseScheduleOrProfile() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val alarms = FakeAlarms(fail = true)
            val schedules = FakeSchedules(listOf(study()))
            val profiles = FakeProfiles()
            val viewModel = model(alarms, schedules, profiles, Instant.parse("2026-11-10T00:00:00Z"))
            viewModel.onResume()
            runCurrent()
            assertIs<HomeUtilityState.Error>(viewModel.state.value.alarm)
            val schedule = viewModel.state.value.schedule
            assertIs<HomeUtilityState.Ready<UpcomingHomeSchedule>>(schedule)
            assertEquals("study", schedule.value?.intervalId)
            assertEquals(1, profiles.initializes)
            assertEquals("wp3-user", profiles.profile.id)
            viewModel.onPause()
            viewModel.viewModelScope.cancel()
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun scheduleFailure_doesNotEraseAlarm() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val alarms = FakeAlarms(rows = listOf(sampleAlarm("a", 8, 0)))
            val profiles = FakeProfiles(fail = true)
            val viewModel = model(alarms, FakeSchedules(emptyList()), profiles, Instant.parse("2026-11-10T00:00:00Z"))
            viewModel.onResume()
            runCurrent()
            val alarm = viewModel.state.value.alarm
            assertIs<HomeUtilityState.Ready<NextHomeAlarm>>(alarm)
            assertEquals("a", alarm.value?.alarmId)
            assertIs<HomeUtilityState.Error>(viewModel.state.value.schedule)
            viewModel.onPause()
            viewModel.viewModelScope.cancel()
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun retry_restartsOnlyFailedBranchOnce() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val alarms = FakeAlarms(fail = true, rows = listOf(sampleAlarm("a", 8, 0)))
            val schedules = FakeSchedules(listOf(study()))
            val viewModel = model(alarms, schedules, FakeProfiles(), Instant.parse("2026-11-10T00:00:00Z"))
            viewModel.onResume()
            runCurrent()
            assertIs<HomeUtilityState.Error>(viewModel.state.value.alarm)
            alarms.fail = false
            val before = alarms.collectors
            viewModel.retryAlarms()
            viewModel.retryAlarms()
            runCurrent()
            assertEquals(before + 1, alarms.collectors)
            assertEquals(1, schedules.collectors)
            val alarm = viewModel.state.value.alarm
            assertIs<HomeUtilityState.Ready<NextHomeAlarm>>(alarm)
            assertEquals("a", alarm.value?.alarmId)
            viewModel.onPause()
            viewModel.viewModelScope.cancel()
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun resumeAndMinuteBoundary_recomputeCachedRows() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            var instant = Instant.parse("2026-11-10T01:59:30Z")
            val alarms = FakeAlarms(rows = listOf(sampleAlarm("a", 9, 0)))
            val schedules = FakeSchedules(listOf(study()))
            val viewModel = model(alarms, schedules, FakeProfiles(), instant, clock = { instant })
            viewModel.onResume()
            runCurrent()
            val running = viewModel.state.value.schedule
            assertIs<HomeUtilityState.Ready<UpcomingHomeSchedule>>(running)
            assertEquals(true, running.value?.happeningNow)
            val collectors = alarms.collectors
            val wait = millisUntilNextCivilMinute(viewModel.state.value.snapshot)
            instant += wait.milliseconds
            advanceTimeBy(wait)
            runCurrent()
            assertEquals(collectors, alarms.collectors)
            val after = viewModel.state.value.schedule
            assertIs<HomeUtilityState.Ready<UpcomingHomeSchedule>>(after)
            assertEquals(null, after.value)
            viewModel.onPause()
            viewModel.viewModelScope.cancel()
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun timeZoneChangeAndMidnight_refreshWithoutRecreatingHome() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val instant = Instant.parse("2026-11-10T00:00:00Z")
            var zone = TimeZone.of("Asia/Saigon")
            val changes = MutableSharedFlow<Unit>(extraBufferCapacity = 2)
            val viewModel = HomeSummaryViewModel(
                FakeProfiles(),
                FakeAlarms(rows = listOf(sampleAlarm("a", 8, 0))),
                FakeSchedules(listOf(study())),
                TimeEnvironment(object : Clock { override fun now() = instant }, TimeZoneProvider { zone }),
                changes,
            )
            viewModel.onResume()
            runCurrent()
            assertEquals(kotlinx.datetime.LocalDate(2026, 11, 10), viewModel.state.value.snapshot.localDate)
            zone = TimeZone.UTC
            changes.tryEmit(Unit)
            runCurrent()
            assertEquals(kotlinx.datetime.LocalDate(2026, 11, 10), viewModel.state.value.snapshot.localDate)
            assertTrue(viewModel.state.value.snapshot.zone.id == "UTC")
            val same = viewModel
            zone = TimeZone.of("America/Los_Angeles")
            changes.tryEmit(Unit)
            runCurrent()
            assertEquals(kotlinx.datetime.LocalDate(2026, 11, 9), same.state.value.snapshot.localDate)
            assertTrue(same.state.value.schedule is HomeUtilityState.Ready)
            viewModel.onPause()
            viewModel.viewModelScope.cancel()
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun pauseAndCancellation_stopWorkWithoutShowingError() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val gate = CompletableDeferred<Unit>()
            val alarms = object : FakeAlarms(rows = listOf(sampleAlarm("a", 8, 0))) {
                override fun observe(): Flow<List<Alarm>> = flow {
                    collectors += 1
                    emit(rows)
                    gate.await()
                    emit(rows)
                }
            }
            val viewModel = model(alarms, FakeSchedules(listOf(study())), FakeProfiles(), Instant.parse("2026-11-10T00:00:00Z"))
            viewModel.onResume()
            runCurrent()
            assertIs<HomeUtilityState.Ready<NextHomeAlarm>>(viewModel.state.value.alarm)
            viewModel.onPause()
            gate.cancel()
            runCurrent()
            assertIs<HomeUtilityState.Ready<NextHomeAlarm>>(viewModel.state.value.alarm)
            viewModel.viewModelScope.cancel()
            runCurrent()
            assertTrue(viewModel.state.value.alarm !is HomeUtilityState.Error)
            assertTrue(viewModel.state.value.schedule !is HomeUtilityState.Error)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun unsupportedAlarm_doesNotBlockOtherContent() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val viewModel = model(null, FakeSchedules(listOf(study())), FakeProfiles(), Instant.parse("2026-11-10T00:00:00Z"))
            viewModel.onResume()
            runCurrent()
            assertIs<HomeUtilityState.Unsupported>(viewModel.state.value.alarm)
            val schedule = viewModel.state.value.schedule
            assertIs<HomeUtilityState.Ready<UpcomingHomeSchedule>>(schedule)
            assertEquals("Học", schedule.value?.title)
            viewModel.retryAlarms()
            runCurrent()
            assertIs<HomeUtilityState.Unsupported>(viewModel.state.value.alarm)
            viewModel.onPause()
            viewModel.viewModelScope.cancel()
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun timeChange_rearmsTheMinuteWait() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            var instant = Instant.parse("2026-11-10T00:30:00Z")
            val changes = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
            val viewModel = HomeSummaryViewModel(
                FakeProfiles(),
                FakeAlarms(rows = listOf(sampleAlarm("a", 8, 0))),
                FakeSchedules(listOf(study())),
                TimeEnvironment(object : Clock { override fun now() = instant }, TimeZoneProvider { TimeZone.of("Asia/Saigon") }),
                changes,
            )
            viewModel.onResume()
            runCurrent()
            val before = viewModel.state.value.schedule
            assertIs<HomeUtilityState.Ready<UpcomingHomeSchedule>>(before)
            assertEquals(false, before.value?.happeningNow)
            instant = Instant.parse("2026-11-10T00:59:59Z")
            assertTrue(changes.tryEmit(Unit))
            runCurrent()
            assertEquals(1000L, millisUntilNextCivilMinute(viewModel.state.value.snapshot))
            instant += 1000.milliseconds
            advanceTimeBy(1000)
            runCurrent()
            val after = viewModel.state.value.schedule
            assertIs<HomeUtilityState.Ready<UpcomingHomeSchedule>>(after)
            assertEquals(true, after.value?.happeningNow)
            viewModel.onPause()
            viewModel.viewModelScope.cancel()
        } finally {
            Dispatchers.resetMain()
        }
    }

    private fun model(
        alarms: AlarmRepository?,
        schedules: ScheduleRepository,
        profiles: ProfileRepository,
        instant: Instant,
        clock: () -> Instant = { instant },
        zone: TimeZone = TimeZone.of("Asia/Saigon"),
    ) = HomeSummaryViewModel(
        profiles,
        alarms,
        schedules,
        TimeEnvironment(object : Clock { override fun now() = clock() }, TimeZoneProvider { zone }),
        MutableSharedFlow(),
    )
}

private class FakeProfiles(private val fail: Boolean = false) : ProfileRepository {
    var initializes = 0
    val profile = UserProfile("wp3-user", "Nguyễn Thảo Uyên", "UNSET", 1L, nameProvided = true)
    override suspend fun initialize(): UserProfile {
        initializes += 1
        if (fail) error("profile unavailable")
        return profile
    }

    override fun observeHome(): Flow<HomeSnapshot?> = kotlinx.coroutines.flow.emptyFlow()
}

private open class FakeAlarms(
    var rows: List<Alarm> = emptyList(),
    var fail: Boolean = false,
) : AlarmRepository {
    var collectors = 0
    override fun observe(): Flow<List<Alarm>> = flow {
        collectors += 1
        if (fail) error("alarm unavailable")
        emit(rows)
        kotlinx.coroutines.suspendCancellableCoroutine { }
    }

    override suspend fun list() = unsupported()
    override suspend fun count() = unsupported()
    override suspend fun find(id: String) = unsupported()
    override suspend fun upsert(draft: AlarmDraft): SaveAlarmResult = unsupported()
    override suspend fun setEnabled(id: String, enabled: Boolean) = unsupported()
    override suspend fun delete(id: String) = unsupported()
    override suspend fun setScheduledTrigger(id: String, triggerAt: Instant?) = unsupported()
    override suspend fun beginRinging(alarmId: String, scheduledAt: Instant, ringStartedAt: Instant, systemTriggered: Boolean) = unsupported()
    override suspend fun findSession(sessionId: String) = unsupported()
    override suspend fun snooze(sessionId: String, now: Instant) = unsupported()
    override suspend fun resumeSnooze(sessionId: String, now: Instant) = unsupported()
    override suspend fun dismissAndClaim(sessionId: String, claimDate: kotlinx.datetime.LocalDate?, decidedAt: Instant?) = unsupported()
    override suspend fun timeout(sessionId: String, now: Instant) = unsupported()
    override suspend fun reschedule(activeAlarmId: String?, activeScheduledAt: Instant?) = unsupported()
    override suspend fun advanceAfterOccurrence(alarmId: String) = unsupported()
    override suspend fun ringingSessions() = unsupported()
    override suspend fun snoozedSessions() = unsupported()
    override suspend fun recordMiss(alarmId: String, scheduledAt: Instant) = unsupported()
    override suspend fun recordSnooze(sessionId: String, until: Instant, count: Int) = unsupported()

    private fun unsupported(): Nothing = error("read-only summary")
}

private class FakeSchedules(private val rows: List<ScheduleInterval>, private val fail: Boolean = false) : ScheduleRepository {
    var collectors = 0
    override fun observe(userId: String): Flow<List<ScheduleInterval>> = flow {
        collectors += 1
        if (fail) error("schedule unavailable")
        emit(rows)
        kotlinx.coroutines.suspendCancellableCoroutine { }
    }

    override suspend fun list(userId: String) = rows
    override suspend fun save(userId: String, interval: ScheduleInterval) = ScheduleWriteResult.Failed("read-only")
    override suspend fun delete(userId: String, id: String) = ScheduleWriteResult.Failed("read-only")
    override suspend fun skipDate(userId: String, id: String, date: String) = ScheduleWriteResult.Failed("read-only")
    override suspend fun confirm(userId: String, drafts: List<ScheduleInterval>, replaceIds: Set<String>) = ScheduleWriteResult.Failed("read-only")
}

private fun sampleAlarm(id: String, hour: Int, minute: Int) = Alarm(
    id = id,
    userId = "wp3-user",
    label = "Báo thức",
    hour = hour,
    minute = minute,
    weekdays = 0,
    enabled = true,
    speechAssetKey = "voice",
    createdAt = Instant.parse("2026-01-01T00:00:00Z"),
    createdOrEditedAt = Instant.parse("2026-01-01T00:00:00Z"),
    scheduledTriggerAt = null,
)

private fun study() = ScheduleInterval(
    id = "study",
    title = "Học",
    category = ScheduleCategory.STUDY,
    weekdaysMask = ScheduleWeekday.TUESDAY.bit,
    startMinute = 8 * 60,
    endMinute = 9 * 60,
)
