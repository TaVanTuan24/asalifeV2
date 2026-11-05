package io.github.tavantuan24.asalife.domain.usecase

import io.github.tavantuan24.asalife.data.local.FileDatabaseFixture
import io.github.tavantuan24.asalife.data.local.GatedSQLiteDriver
import io.github.tavantuan24.asalife.data.local.PurchaseInsertGate
import io.github.tavantuan24.asalife.data.local.entity.AlarmSessionEntity
import io.github.tavantuan24.asalife.data.repository.RoomAlarmRepository
import io.github.tavantuan24.asalife.data.repository.RoomProfileRepository
import io.github.tavantuan24.asalife.data.repository.rewardCount
import io.github.tavantuan24.asalife.data.repository.seededDatabase
import io.github.tavantuan24.asalife.domain.alarm.AlarmPhase
import io.github.tavantuan24.asalife.domain.alarm.AlarmRewardDenial
import io.github.tavantuan24.asalife.domain.alarm.AlarmRewardPolicy
import io.github.tavantuan24.asalife.domain.alarm.AlarmSessionStateMachine
import io.github.tavantuan24.asalife.domain.alarm.ClaimAlarmRewardResult
import io.github.tavantuan24.asalife.domain.model.AlarmDraft
import io.github.tavantuan24.asalife.domain.model.SaveAlarmResult
import io.github.tavantuan24.asalife.platform.AlarmCapability
import io.github.tavantuan24.asalife.platform.AlarmRule
import io.github.tavantuan24.asalife.platform.AlarmScheduler
import io.github.tavantuan24.asalife.platform.ScheduleResult
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicReference
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withTimeout
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class AlarmRewardAndRescheduleTest {
    private val fixture = FileDatabaseFixture()

    @After
    fun tearDown() = fixture.close()

    @Test
    fun dismissTenTimes_paysOnce_andFiftySnoozesPayNothing() = runBlocking {
        val (database, userId) = fixture.seededDatabase()
        val repository = RoomAlarmRepository(database, fixture.time)
        val claim = ClaimAlarmRewardUseCase(repository)
        val scheduled = Instant.fromEpochMilliseconds(fixture.epochMillis) + 1.hours
        val saved = repository.upsert(AlarmDraft(hour = 8, minute = 0)) as SaveAlarmResult.Saved
        suspend fun session(at: Instant) = repository.beginRinging(
            saved.alarm.id,
            at,
            Instant.fromEpochMilliseconds(fixture.epochMillis),
            true,
        ) ?: error("session was not created")
        val first = claim.dismiss(session(scheduled).sessionId)
        assertIs<ClaimAlarmRewardResult.Awarded>(first)
        assertEquals(30L, first.amount)
        repeat(9) {
            val result = claim.dismiss(session(scheduled + (it + 1).minutes).sessionId)
            assertIs<ClaimAlarmRewardResult.AlreadyClaimed>(result)
        }
        assertEquals(1, database.rewardCount(userId))
        assertEquals(80L, database.walletDao().balance(userId))
        val snoozeSession = session(scheduled + 2.hours)
        var current = snoozeSession
        repeat(50) { index ->
            val now = Instant.fromEpochMilliseconds(fixture.epochMillis) + index.minutes
            if (current.phase == AlarmPhase.SNOOZED) {
                val until = current.snoozeUntil ?: now
                repository.resumeSnooze(current.sessionId, until)
            }
            val result = claim.snooze(current.sessionId, now)
            assertIs<ClaimAlarmRewardResult.Denied>(result)
            assertEquals(AlarmRewardDenial.SNOOZE, result.reason)
            current = repository.findSession(current.sessionId) ?: current
        }
        assertEquals(3, repository.findSession(snoozeSession.sessionId)?.snoozeCount)
        assertEquals(80L, database.walletDao().balance(userId))
    }

    @Test
    fun threeAlarmsOneDay_payOnce_andTheNextLocalDayPaysAgain() = runBlocking {
        val (database, userId) = fixture.seededDatabase()
        val repository = RoomAlarmRepository(database, fixture.time)
        val claim = ClaimAlarmRewardUseCase(repository)
        val day = LocalDate(2026, 6, 15)
        fixture.epochMillis = LocalDateTime(day, LocalTime(8, 0)).toInstant(TimeZone.UTC).toEpochMilliseconds()
        val scheduled = Instant.fromEpochMilliseconds(fixture.epochMillis) + 6.hours
        repeat(3) { index ->
            val session = ring(repository, AlarmDraft(hour = 14, minute = index), scheduled + index.minutes)
            claim.dismiss(session.sessionId)
        }
        assertEquals(1, database.rewardCount(userId))
        fixture.epochMillis = LocalDateTime(LocalDate(2026, 6, 16), LocalTime(8, 0)).toInstant(TimeZone.UTC).toEpochMilliseconds()
        val nextDay = Instant.fromEpochMilliseconds(fixture.epochMillis) + 6.hours
        val next = ring(repository, AlarmDraft(hour = 14, minute = 10), nextDay)
        assertIs<ClaimAlarmRewardResult.Awarded>(claim.dismiss(next.sessionId))
        assertEquals(2, database.rewardCount(userId))
    }

    @Test
    fun timezoneRollbackInsideTheSameLocalDate_doesNotPayAgain() = runBlocking {
        val (database, userId) = fixture.seededDatabase()
        val repository = RoomAlarmRepository(database, fixture.time)
        val claim = ClaimAlarmRewardUseCase(repository)
        fixture.zoneId = "UTC"
        fixture.epochMillis = LocalDateTime(LocalDate(2026, 6, 15), LocalTime(10, 0)).toInstant(TimeZone.UTC).toEpochMilliseconds()
        val scheduled = Instant.fromEpochMilliseconds(fixture.epochMillis) + 6.hours
        assertIs<ClaimAlarmRewardResult.Awarded>(claim.dismiss(ring(repository, AlarmDraft(hour = 16), scheduled).sessionId))
        fixture.zoneId = "Asia/Saigon"
        fixture.epochMillis -= 2.hours.inWholeMilliseconds
        val later = ring(repository, AlarmDraft(hour = 17), scheduled + 1.hours)
        assertIs<ClaimAlarmRewardResult.AlreadyClaimed>(claim.dismiss(later.sessionId))
        assertEquals(1, database.rewardCount(userId))
    }

    @Test
    fun leadTime_timeout_missed_andSimulatedFourthSnooze_payNothing() = runBlocking {
        val (database, userId) = fixture.seededDatabase()
        val repository = RoomAlarmRepository(database, fixture.time)
        val claim = ClaimAlarmRewardUseCase(repository)
        val created = Instant.fromEpochMilliseconds(fixture.epochMillis)
        val tooSoon = ring(repository, AlarmDraft(hour = 7), created + 1.minutes)
        assertEquals(AlarmRewardDenial.TOO_CLOSE_TO_TRIGGER, denial(claim.dismiss(tooSoon.sessionId)))
        val earlyEdit = created + 1.hours
        fixture.epochMillis = (earlyEdit - 4.minutes).toEpochMilliseconds()
        val editable = repository.upsert(AlarmDraft(hour = 9, minute = 0)) as SaveAlarmResult.Saved
        repository.upsert(AlarmDraft(id = editable.alarm.id, hour = 9, minute = 4))
        val edited = repository.beginRinging(editable.alarm.id, earlyEdit, Instant.fromEpochMilliseconds(fixture.epochMillis), true)
        assertNotNull(edited)
        assertEquals(AlarmRewardDenial.TOO_CLOSE_TO_TRIGGER, denial(claim.dismiss(edited.sessionId)))
        val forced = ring(repository, AlarmDraft(hour = 12), earlyEdit + 3.hours)
        database.alarmDao().upsertSession(
            AlarmSessionEntity(
                sessionId = forced.sessionId,
                alarmId = forced.alarmId,
                userId = forced.userId,
                scheduledAt = forced.scheduledAt.toEpochMilliseconds(),
                phase = AlarmPhase.RINGING.name,
                snoozeCount = 4,
                ringStartedAt = forced.ringStartedAt.toEpochMilliseconds(),
                snoozeUntil = null,
                systemTriggered = true,
                createdOrEditedAt = forced.createdOrEditedAt.toEpochMilliseconds(),
                rewardClaimed = false,
                updatedAt = fixture.epochMillis,
            ),
        )
        assertEquals(AlarmRewardDenial.TOO_MANY_SNOOZES, denial(claim.dismiss(forced.sessionId)))
        val payDay = created + 24.hours
        fixture.epochMillis = (payDay - 5.minutes).toEpochMilliseconds()
        val exact = ring(repository, AlarmDraft(hour = 8), payDay)
        fixture.epochMillis = payDay.toEpochMilliseconds()
        assertIs<ClaimAlarmRewardResult.Awarded>(claim.dismiss(exact.sessionId))
        val ringing = ring(repository, AlarmDraft(hour = 11), earlyEdit + 2.hours)
        val timedOutAt = ringing.ringStartedAt + 10.minutes
        assertEquals(AlarmRewardDenial.TIMED_OUT, denial(claim.timeout(ringing.sessionId, timedOutAt)))
        assertEquals(AlarmRewardDenial.TIMED_OUT, denial(claim.dismiss(ringing.sessionId)))
        val missedAlarm = repository.upsert(AlarmDraft(hour = 6, minute = 30, weekdays = 127)) as SaveAlarmResult.Saved
        repository.setScheduledTrigger(missedAlarm.alarm.id, created - 1.hours)
        val report = repository.reschedule()
        assertTrue(report.missed.any { it.alarmId == missedAlarm.alarm.id })
        assertEquals(null, repository.findSession(AlarmSessionStateMachine.sessionId(missedAlarm.alarm.id, created - 1.hours)))
        assertEquals(80L, database.walletDao().balance(userId))
    }

    @Test
    fun walletInsertAbort_rollsBackTheDismiss_andRetryPaysOnce() = runBlocking {
        val driver = GatedSQLiteDriver()
        val database = fixture.openWithDriver(driver)
        val userId = RoomProfileRepository(database, fixture.time).initialize().id
        val repository = RoomAlarmRepository(database, fixture.time)
        val claim = ClaimAlarmRewardUseCase(repository)
        val scheduled = Instant.fromEpochMilliseconds(fixture.epochMillis) + 1.hours
        val session = ring(repository, AlarmDraft(hour = 8), scheduled)
        val entered = CompletableDeferred<Unit>()
        val release = CountDownLatch(1)
        val outcome = AtomicReference("wait")
        driver.armPurchaseWalletInsert(PurchaseInsertGate(entered, release, outcome))
        val thrown = supervisorScope {
            val job = async(Dispatchers.IO) { claim.dismiss(session.sessionId) }
            try {
                withTimeout(10_000) { entered.await() }
                outcome.set("abort")
            } finally {
                release.countDown()
            }
            runCatching { withTimeout(10_000) { job.await() } }.exceptionOrNull()
        }
        assertNotNull(thrown)
        database.close()
        val reopened = fixture.open()
        val again = RoomAlarmRepository(reopened, fixture.time)
        val retry = ClaimAlarmRewardUseCase(again)
        assertEquals(AlarmPhase.RINGING, again.findSession(session.sessionId)?.phase)
        assertEquals(0, reopened.rewardCount(userId))
        assertIs<ClaimAlarmRewardResult.Awarded>(retry.dismiss(session.sessionId))
        assertEquals(1, reopened.rewardCount(userId))
        assertIs<ClaimAlarmRewardResult.AlreadyClaimed>(retry.dismiss(session.sessionId))
        assertEquals(1, reopened.rewardCount(userId))
    }

    @Test
    fun reschedule_afterTimeAndZoneChange_isIdempotent() = runBlocking {
        fixture.zoneId = "UTC"
        fixture.epochMillis = LocalDateTime(LocalDate(2026, 6, 15), LocalTime(6, 0)).toInstant(TimeZone.UTC).toEpochMilliseconds()
        val (database, _) = fixture.seededDatabase()
        val repository = RoomAlarmRepository(database, fixture.time)
        val scheduler = RecordingScheduler()
        val useCase = RescheduleAllAlarmsUseCase(repository, scheduler)
        val saved = repository.upsert(AlarmDraft(hour = 7, minute = 0, weekdays = 127)) as SaveAlarmResult.Saved
        val first = useCase.invoke()
        assertEquals(listOf(saved.alarm.id), first.armed.map { it.id })
        assertTrue(first.missed.isEmpty())
        assertEquals(1, scheduler.scheduled.size)
        val armedAt = first.armed.single().scheduledTriggerAt
        assertNotNull(armedAt)
        fixture.epochMillis = armedAt.toEpochMilliseconds() + 1.hours.inWholeMilliseconds
        val second = useCase.invoke()
        assertEquals(1, second.missed.size)
        assertEquals(armedAt, second.missed.single().scheduledAt)
        val third = useCase.invoke()
        assertTrue(third.missed.isEmpty())
        assertEquals(1, database.alarmDao().missKeys().size)
        val utcTrigger = repository.find(saved.alarm.id)?.scheduledTriggerAt
        fixture.zoneId = "Asia/Saigon"
        val shifted = useCase.invoke()
        val saigonTrigger = shifted.armed.single().scheduledTriggerAt
        assertNotNull(saigonTrigger)
        assertTrue(saigonTrigger != utcTrigger)
        assertEquals(7, saigonTrigger.toLocalDateTime(TimeZone.of("Asia/Saigon")).hour)
    }

    @Test
    fun fire_armsTheNextOccurrence_andOneShotIsCancelled() = runBlocking {
        fixture.zoneId = "UTC"
        fixture.epochMillis = LocalDateTime(LocalDate(2026, 6, 15), LocalTime(7, 0, 1))
            .toInstant(TimeZone.UTC)
            .toEpochMilliseconds()
        val (database, _) = fixture.seededDatabase()
        val repository = RoomAlarmRepository(database, fixture.time)
        val scheduler = RecordingScheduler()
        val arm = ArmNextOccurrenceUseCase(repository, scheduler)
        val repeating = repository.upsert(AlarmDraft(hour = 7, minute = 0, weekdays = 127)) as SaveAlarmResult.Saved
        val firedAt = Instant.fromEpochMilliseconds(fixture.epochMillis - 1_000L)
        repository.beginRinging(repeating.alarm.id, firedAt, Instant.fromEpochMilliseconds(fixture.epochMillis), true)
        val next = arm.invoke(repeating.alarm.id)
        assertNotNull(next)
        assertEquals(16, next.scheduledTriggerAt?.toLocalDateTime(TimeZone.UTC)?.day)
        assertEquals(7, next.scheduledTriggerAt?.toLocalDateTime(TimeZone.UTC)?.hour)
        assertEquals(listOf(repeating.alarm.id), scheduler.scheduled.map { it.id })
        val oneShot = repository.upsert(AlarmDraft(hour = 8, minute = 0, weekdays = 0)) as SaveAlarmResult.Saved
        repository.beginRinging(oneShot.alarm.id, firedAt, Instant.fromEpochMilliseconds(fixture.epochMillis), true)
        assertEquals(null, arm.invoke(oneShot.alarm.id))
        assertEquals(false, repository.find(oneShot.alarm.id)?.enabled)
        assertTrue(scheduler.cancelled.contains(oneShot.alarm.id))
    }

    @Test
    fun dismissDuringPendingSnooze_paysOnce() = runBlocking {
        val (database, userId) = fixture.seededDatabase()
        val repository = RoomAlarmRepository(database, fixture.time)
        val claim = ClaimAlarmRewardUseCase(repository)
        val now = Instant.fromEpochMilliseconds(fixture.epochMillis)
        val session = ring(repository, AlarmDraft(hour = 8), now + 6.hours)
        val snoozed = repository.snooze(session.sessionId, now)
        assertEquals(AlarmPhase.SNOOZED, snoozed?.phase)
        assertEquals(1, snoozed?.snoozeCount)
        assertIs<ClaimAlarmRewardResult.Awarded>(claim.dismiss(session.sessionId))
        assertIs<ClaimAlarmRewardResult.AlreadyClaimed>(claim.dismiss(session.sessionId))
        assertEquals(1, database.rewardCount(userId))
        assertEquals(80L, database.walletDao().balance(userId))
    }

    @Test
    fun snoozeAcrossMidnight_staysArmed() = runBlocking {
        fixture.zoneId = "UTC"
        val whenLocal = LocalDateTime(LocalDate(2026, 6, 15), LocalTime(23, 58))
        fixture.epochMillis = whenLocal.toInstant(TimeZone.UTC).toEpochMilliseconds()
        val (database, userId) = fixture.seededDatabase()
        val repository = RoomAlarmRepository(database, fixture.time)
        val now = Instant.fromEpochMilliseconds(fixture.epochMillis)
        val session = ring(repository, AlarmDraft(hour = 7, weekdays = 127), now + 6.hours)
        val snoozed = repository.snooze(session.sessionId, now)
        val until = snoozed?.snoozeUntil
        assertNotNull(until)
        val local = until.toLocalDateTime(TimeZone.UTC)
        assertEquals(16, local.day)
        assertEquals(0, local.hour)
        assertEquals(3, local.minute)
        val report = RescheduleAllAlarmsUseCase(repository, RecordingScheduler()).invoke()
        assertEquals(session.sessionId, report.snoozes.single().sessionId)
        fixture.epochMillis = LocalDateTime(LocalDate(2026, 6, 16), LocalTime(0, 2))
            .toInstant(TimeZone.UTC)
            .toEpochMilliseconds()
        assertIs<ClaimAlarmRewardResult.Awarded>(ClaimAlarmRewardUseCase(repository).dismiss(session.sessionId))
        val credited = database.alarmDao().findClaim(AlarmRewardPolicy.claimKey(LocalDate(2026, 6, 16)))
        assertNotNull(credited)
        assertEquals("2026-06-16", credited.localDate)
        assertNull(database.alarmDao().findClaim(AlarmRewardPolicy.claimKey(LocalDate(2026, 6, 15))))
        assertEquals(1, database.rewardCount(userId))
        assertEquals(80L, database.walletDao().balance(userId))
    }

    @Test
    fun snoozeAtSpringForward_usesFiveRealMinutes() = runBlocking {
        val zone = TimeZone.of("America/Los_Angeles")
        fixture.zoneId = zone.id
        val now = LocalDateTime(LocalDate(2026, 3, 8), LocalTime(1, 58)).toInstant(zone)
        fixture.epochMillis = now.toEpochMilliseconds()
        val (database, _) = fixture.seededDatabase()
        val repository = RoomAlarmRepository(database, fixture.time)
        val session = ring(repository, AlarmDraft(hour = 7, weekdays = 127), now + 6.hours)
        val snoozed = repository.snooze(session.sessionId, now)
        val until = snoozed?.snoozeUntil
        assertNotNull(until)
        assertEquals(now + 5.minutes, until)
        val local = until.toLocalDateTime(zone)
        assertEquals(3, local.hour)
        assertEquals(3, local.minute)
    }

    @Test
    fun staleRingingSession_timesOutOnReschedule_withoutAReward() = runBlocking {
        val (database, userId) = fixture.seededDatabase()
        val repository = RoomAlarmRepository(database, fixture.time)
        val now = Instant.fromEpochMilliseconds(fixture.epochMillis)
        val session = ring(repository, AlarmDraft(hour = 8), now + 6.hours)
        database.alarmDao().upsertSession(
            AlarmSessionEntity(
                sessionId = session.sessionId,
                alarmId = session.alarmId,
                userId = session.userId,
                scheduledAt = session.scheduledAt.toEpochMilliseconds(),
                phase = AlarmPhase.RINGING.name,
                snoozeCount = 0,
                ringStartedAt = (now - 11.minutes).toEpochMilliseconds(),
                snoozeUntil = null,
                systemTriggered = true,
                createdOrEditedAt = session.createdOrEditedAt.toEpochMilliseconds(),
                rewardClaimed = false,
                updatedAt = now.toEpochMilliseconds(),
            ),
        )
        repository.reschedule()
        assertEquals(AlarmPhase.TIMED_OUT, repository.findSession(session.sessionId)?.phase)
        assertEquals(false, repository.find(session.alarmId)?.enabled)
        assertEquals(0, database.rewardCount(userId))
    }

    @Test
    fun rescheduleSkipsTheOccurrenceThatIsFiring() = runBlocking {
        val (database, _) = fixture.seededDatabase()
        val repository = RoomAlarmRepository(database, fixture.time)
        val now = Instant.fromEpochMilliseconds(fixture.epochMillis)
        val saved = repository.upsert(AlarmDraft(hour = 8, weekdays = 0)) as SaveAlarmResult.Saved
        val armed = now - 1.minutes
        repository.setScheduledTrigger(saved.alarm.id, armed)
        val report = repository.reschedule(saved.alarm.id, armed)
        assertTrue(report.missed.isEmpty())
        assertEquals(true, repository.find(saved.alarm.id)?.enabled)
    }

    @Test
    fun dismissAfterTenMinutesOfRinging_timesOut_andExactlyTenStillPays() = runBlocking {
        val (database, _) = fixture.seededDatabase()
        val repository = RoomAlarmRepository(database, fixture.time)
        val claim = ClaimAlarmRewardUseCase(repository)
        val now = Instant.fromEpochMilliseconds(fixture.epochMillis)
        val stale = repository.beginRinging(
            (repository.upsert(AlarmDraft(hour = 9)) as SaveAlarmResult.Saved).alarm.id,
            now + 6.hours,
            now - 10.minutes - 1.minutes,
            true,
        )
        assertNotNull(stale)
        assertEquals(AlarmRewardDenial.TIMED_OUT, denial(claim.dismiss(stale.sessionId)))
        fixture.epochMillis = (now + 24.hours).toEpochMilliseconds()
        val boundaryNow = Instant.fromEpochMilliseconds(fixture.epochMillis)
        val boundary = repository.beginRinging(
            (repository.upsert(AlarmDraft(hour = 10)) as SaveAlarmResult.Saved).alarm.id,
            boundaryNow + 6.hours,
            boundaryNow - 10.minutes,
            true,
        )
        assertNotNull(boundary)
        assertIs<ClaimAlarmRewardResult.Awarded>(claim.dismiss(boundary.sessionId))
        assertEquals(AlarmPhase.DISMISSED, repository.findSession(boundary.sessionId)?.phase)
    }

    private suspend fun ring(
        repository: RoomAlarmRepository,
        draft: AlarmDraft,
        scheduledAt: Instant,
    ): io.github.tavantuan24.asalife.domain.alarm.AlarmSession {
        val saved = repository.upsert(draft)
        val alarm = (saved as SaveAlarmResult.Saved).alarm
        return repository.beginRinging(
            alarmId = alarm.id,
            scheduledAt = scheduledAt,
            ringStartedAt = Instant.fromEpochMilliseconds(fixture.epochMillis),
            systemTriggered = true,
        ) ?: error("session was not created")
    }

    private fun denial(result: ClaimAlarmRewardResult): AlarmRewardDenial =
        (result as ClaimAlarmRewardResult.Denied).reason
}

private class RecordingScheduler : AlarmScheduler {
    val scheduled = mutableListOf<AlarmRule>()
    val snoozes = mutableListOf<Triple<String, Long, Long>>()
    val cancelled = mutableListOf<String>()

    override suspend fun schedule(rule: AlarmRule): ScheduleResult {
        scheduled += rule
        return ScheduleResult.Success(rule.id, AlarmCapability.Exact, null)
    }

    override suspend fun scheduleSnooze(
        alarmId: String,
        triggerAtEpochMillis: Long,
        originEpochMillis: Long,
    ): ScheduleResult {
        snoozes += Triple(alarmId, triggerAtEpochMillis, originEpochMillis)
        return ScheduleResult.Success(alarmId, AlarmCapability.Exact, triggerAtEpochMillis)
    }

    override suspend fun cancel(alarmId: String) {
        cancelled += alarmId
    }

    override fun capability(): AlarmCapability = AlarmCapability.Exact
}
