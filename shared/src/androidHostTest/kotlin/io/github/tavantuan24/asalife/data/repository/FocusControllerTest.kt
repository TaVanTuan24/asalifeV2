package io.github.tavantuan24.asalife.data.repository

import io.github.tavantuan24.asalife.data.local.AsaLifeDatabase
import io.github.tavantuan24.asalife.data.local.FileDatabaseFixture
import io.github.tavantuan24.asalife.domain.focus.FocusPolicy
import io.github.tavantuan24.asalife.feature.focus.FocusController
import io.github.tavantuan24.asalife.platform.FocusScheduler
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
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

    @After
    fun tearDown() = fixture.close()

    private fun controller(database: AsaLifeDatabase) = FocusController(
        profiles = fixture.repository(database),
        settings = RoomSettingsRepository(database),
        quests = fixture.quests(database),
        time = fixture.time,
        scheduler = scheduler,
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
        assertFalse(again.settle())
        again.resume()
        assertEquals(15 * minute, scheduled.last())
        fixture.epochMillis += 14 * minute
        assertFalse(again.settle())
        assertEquals(0, database.rewardCount(userId))
        fixture.epochMillis += 1 * minute
        assertTrue(again.settle())
        assertFalse(controller(database).settle())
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
        assertTrue(focus.settle())
        focus.start()
        fixture.epochMillis += 30 * minute
        assertTrue(focus.settle())
        assertEquals(1, database.rewardCount(userId))
        focus.start()
        focus.cancel()
        assertNull(scheduled.last())
        assertNull(RoomSettingsRepository(database).focusSession(userId))
    }
}
