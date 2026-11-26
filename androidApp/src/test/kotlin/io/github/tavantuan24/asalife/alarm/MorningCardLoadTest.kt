package io.github.tavantuan24.asalife.alarm

import io.github.tavantuan24.asalife.domain.alarm.AlarmSessionStateMachine
import io.github.tavantuan24.asalife.domain.model.AlarmDraft
import io.github.tavantuan24.asalife.domain.model.SaveAlarmResult
import io.github.tavantuan24.asalife.domain.schedule.ScheduleCategory
import io.github.tavantuan24.asalife.domain.schedule.ScheduleInterval
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestAsaLifeApplication::class)
class MorningCardLoadTest {
    private val app get() = RuntimeEnvironment.getApplication() as TestAsaLifeApplication

    @After
    fun tearDown() = app.deleteDatabaseDir()

    /** Thursday 2026-11-26 06:30 in Saigon. */
    private suspend fun at0630(): String {
        app.zoneId = "Asia/Saigon"
        app.epochMillis = Instant.parse("2026-11-25T23:30:00Z").toEpochMilliseconds()
        return app.ownedContainer.profileRepository.initialize().id
    }

    private suspend fun block(userId: String, start: Int, end: Int) {
        app.ownedContainer.container.scheduleRepository.save(
            userId,
            ScheduleInterval(title = "Học", category = ScheduleCategory.STUDY, startMinute = start, endMinute = end, localDate = "2026-11-26"),
        )
    }

    /** Rings an alarm due now; returns its session id. */
    private suspend fun ring(hour: Int, minute: Int, dismiss: Boolean): String {
        // Rewards need the alarm set at least 5 minutes before it rings.
        app.epochMillis -= 10 * 60_000L
        val saved = app.ownedContainer.alarmRepository.upsert(AlarmDraft(hour = hour, minute = minute, weekdays = 127)) as SaveAlarmResult.Saved
        app.epochMillis += 10 * 60_000L
        val scheduledAt = app.epochMillis
        assertNotNull(AlarmActions.beginRing(app, saved.alarm.id, scheduledAt, resume = false))
        if (dismiss) AlarmActions.dismiss(app, saved.alarm.id, scheduledAt)
        return AlarmSessionStateMachine.sessionId(saved.alarm.id, Instant.fromEpochMilliseconds(scheduledAt))
    }

    @Test
    fun load_afterDismiss_paidTasksAndFirstBlock() = runBlocking {
        val userId = at0630()
        block(userId, 480, 540)
        val session = ring(6, 30, dismiss = true)
        assertEquals(
            MorningCardState(MorningHello.MORNING, 30, 1, 4, 480),
            loadMorningCard(app.ownedContainer.container, session, MorningHello.MORNING),
        )
    }

    @Test
    fun load_alreadyClaimedToday_noXu() = runBlocking {
        at0630()
        ring(6, 30, dismiss = true)
        val second = ring(6, 31, dismiss = true)
        assertEquals(0L, loadMorningCard(app.ownedContainer.container, second, MorningHello.MORNING).paidXu)
    }

    @Test
    fun load_sessionNeverDismissed_givesUpAfterWait() = runBlocking {
        at0630()
        val session = ring(6, 30, dismiss = false)
        val started = System.nanoTime()
        val state = loadMorningCard(app.ownedContainer.container, session, MorningHello.MORNING, waitMillis = 200L, pollMillis = 20L)
        assertTrue((System.nanoTime() - started) / 1_000_000L < 1_500L)
        assertEquals(0L, state.paidXu)
    }

    @Test
    fun load_onlyBlockAlreadyStarted_noFirstBlock() = runBlocking {
        val userId = at0630()
        block(userId, 360, 420)
        val session = ring(6, 30, dismiss = true)
        assertNull(loadMorningCard(app.ownedContainer.container, session, MorningHello.MORNING).firstBlockMinute)
    }
}
