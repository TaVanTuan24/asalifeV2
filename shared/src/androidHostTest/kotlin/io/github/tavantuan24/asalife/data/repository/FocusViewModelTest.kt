package io.github.tavantuan24.asalife.data.repository

import io.github.tavantuan24.asalife.data.local.FileDatabaseFixture
import io.github.tavantuan24.asalife.feature.focus.FocusController
import io.github.tavantuan24.asalife.feature.focus.FocusViewModel
import io.github.tavantuan24.asalife.platform.FocusScheduler
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class FocusViewModelTest {
    private val fixture = FileDatabaseFixture()
    private val clock = TestCoroutineScheduler()
    private val scheduler = object : FocusScheduler {
        override fun schedule(delayMillis: Long) = Unit
        override fun cancel() = Unit
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        fixture.close()
    }

    /** Runs the card's timer for a few seconds of its own time, waiting for Room in between. */
    private fun tick(until: () -> Boolean = { false }) {
        repeat(30) {
            clock.advanceTimeBy(1_000L)
            clock.runCurrent()
            if (until()) return
            Thread.sleep(20)
        }
    }

    // The end alarm posts the done notice only when it settles; a card nobody sees must leave that to it.
    @Test
    fun cardInBackground_leavesTheEndToTheAlarm_cardOnScreenSettles() = runBlocking<Unit> {
        Dispatchers.setMain(UnconfinedTestDispatcher(clock))
        val (database, userId) = fixture.seededDatabase()
        val settings = RoomSettingsRepository(database)
        val focus = FocusController(fixture.repository(database), settings, fixture.quests(database), fixture.time, scheduler)
        val card = FocusViewModel(focus)
        tick()
        focus.start()
        fixture.epochMillis += 25 * 60_000L
        tick()
        assertNotNull(settings.focusSession(userId))
        val watching = CoroutineScope(Dispatchers.Main).launch { card.state.collect { } }
        tick { runBlocking { settings.focusSession(userId) == null } }
        watching.cancel()
        assertNull(settings.focusSession(userId))
    }
}
