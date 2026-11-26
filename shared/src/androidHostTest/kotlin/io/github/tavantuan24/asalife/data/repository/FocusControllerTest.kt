package io.github.tavantuan24.asalife.data.repository

import io.github.tavantuan24.asalife.data.local.AsaLifeDatabase
import io.github.tavantuan24.asalife.data.local.FileDatabaseFixture
import io.github.tavantuan24.asalife.domain.focus.FocusPolicy
import io.github.tavantuan24.asalife.domain.focus.FocusSession
import io.github.tavantuan24.asalife.feature.focus.FocusController
import io.github.tavantuan24.asalife.feature.focus.FocusSettled
import io.github.tavantuan24.asalife.platform.FocusNotice
import io.github.tavantuan24.asalife.platform.FocusScheduler
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class FocusControllerTest {
    private val fixture = FileDatabaseFixture()
    private val minute = 60_000L
    private val scheduled = mutableListOf<Long?>()
    private val scheduler = object : FocusScheduler {
        override fun schedule(delayMillis: Long) {
            scheduled += delayMillis
        }

        override fun cancel() {
            scheduled += null
        }
    }

    /** running flag and remaining millis per show; null per clear. */
    private val shown = mutableListOf<Pair<Boolean, Long>?>()
    private val notice = object : FocusNotice {
        override fun show(session: FocusSession, nowMillis: Long) {
            shown += session.running to FocusPolicy.remaining(session, nowMillis)
        }

        override fun clear() {
            shown += null
        }
    }

    @After
    fun tearDown() = fixture.close()

    private fun controller(database: AsaLifeDatabase) = FocusController(
        profiles = fixture.repository(database),
        settings = RoomSettingsRepository(database),
        quests = fixture.quests(database),
        time = fixture.time,
        scheduler = scheduler,
        notice = notice,
    )

    @Test
    fun pausedTimeSkipped_rewardOnceAfter25Minutes_andSessionSurvivesRecreation() = runBlocking {
        val (database, userId) = fixture.seededDatabase()
        controller(database).start()
        assertEquals(listOf<Long?>(FocusPolicy.DURATION_MILLIS), scheduled)
        fixture.epochMillis += 10 * minute
        controller(database).pause()
        fixture.epochMillis += 60 * minute
        // A fresh controller (process death) still sees the paused session.
        val again = controller(database)
        assertNull(again.settle())
        again.resume()
        assertEquals(15 * minute, scheduled.last())
        fixture.epochMillis += 14 * minute
        assertNull(again.settle())
        assertEquals(0, database.rewardCount(userId))
        fixture.epochMillis += 1 * minute
        assertNotNull(again.settle())
        assertNull(controller(database).settle())
        assertEquals(1, database.rewardCount(userId))
        assertNull(RoomSettingsRepository(database).focusSession(userId))
        val focus = fixture.attempt(database, userId, "focus", fixture.prepare(database, userId).localDate)
        assertEquals(40L, focus.earnedAmount)
    }

    @Test
    fun secondSessionSameDay_finishesWithoutMoreXu_andCancelClears() = runBlocking {
        val (database, userId) = fixture.seededDatabase()
        val focus = controller(database)
        focus.start()
        fixture.epochMillis += 25 * minute
        assertNotNull(focus.settle())
        focus.start()
        fixture.epochMillis += 30 * minute
        assertNotNull(focus.settle())
        assertEquals(1, database.rewardCount(userId))
        focus.start()
        focus.cancel()
        assertNull(scheduled.last())
        assertNull(RoomSettingsRepository(database).focusSession(userId))
    }

    @Test
    fun startPauseResumeCancel_showAndClearTheNotice() = runBlocking {
        val (database, _) = fixture.seededDatabase()
        val c = controller(database)
        c.start()
        assertEquals(true to FocusPolicy.DURATION_MILLIS, shown.last())
        fixture.epochMillis += 10 * minute
        c.pause()
        assertEquals(false to 15 * minute, shown.last())
        c.resume()
        assertEquals(true to 15 * minute, shown.last())
        c.cancel()
        assertNull(shown.last())
    }

    @Test
    fun settle_clearsTheNotice_andReportsXuOnlyOnce() = runBlocking {
        val (database, _) = fixture.seededDatabase()
        val c = controller(database)
        c.start()
        fixture.epochMillis += 25 * minute
        assertEquals(FocusSettled(40L), c.settle())
        assertNull(shown.last())
        c.start()
        fixture.epochMillis += 25 * minute
        assertEquals(FocusSettled(0L), c.settle())
        assertNull(c.settle())
    }

    @Test
    fun reschedule_showsPausedSession() = runBlocking {
        val (database, _) = fixture.seededDatabase()
        val c = controller(database)
        c.start()
        fixture.epochMillis += 5 * minute
        c.pause()
        shown.clear()
        controller(database).reschedule()
        assertEquals(false to 20 * minute, shown.single())
    }

    @Test
    fun noSession_refreshAndReschedule_leaveTheNoticeAlone() = runBlocking {
        val (database, _) = fixture.seededDatabase()
        val c = controller(database)
        c.start()
        fixture.epochMillis += 25 * minute
        assertNotNull(c.settle())
        shown.clear()
        c.refreshNotice()
        controller(database).reschedule()
        assertEquals(emptyList(), shown)
    }
}
