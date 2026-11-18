package io.github.tavantuan24.asalife.domain.focus

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FocusPolicyTest {
    private val minute = 60_000L
    private val t0 = 1_700_000_000_000L

    @Test
    fun pausedTime_doesNotCount_andTwentyFiveRealMinutesFinish() {
        val first = FocusPolicy.start(t0)
        val paused = FocusPolicy.pause(first, t0 + 10 * minute)
        assertEquals(10 * minute, FocusPolicy.elapsed(paused, t0 + 70 * minute))
        assertFalse(paused.running)
        val resumed = FocusPolicy.resume(paused, t0 + 70 * minute)
        assertEquals(1 * minute, FocusPolicy.remaining(resumed, t0 + 84 * minute))
        assertFalse(FocusPolicy.done(resumed, t0 + 84 * minute))
        assertTrue(FocusPolicy.done(resumed, t0 + 85 * minute))
        assertEquals(0L, FocusPolicy.remaining(resumed, t0 + 200 * minute))
    }

    @Test
    fun clockMovedBack_neverMakesTimeNegative() {
        val paused = FocusPolicy.pause(FocusPolicy.start(t0), t0 + 3 * minute)
        val resumed = FocusPolicy.resume(paused, t0 + 4 * minute)
        assertEquals(3 * minute, FocusPolicy.elapsed(resumed, t0 - 5 * minute))
        assertEquals(0L, FocusPolicy.elapsed(FocusPolicy.start(t0), t0 - minute))
        assertEquals(FocusPolicy.DURATION_MILLIS, FocusPolicy.remaining(FocusPolicy.start(t0), t0 - minute))
    }

    @Test
    fun pauseRightAway_staysAPausedSession() {
        val paused = FocusPolicy.pause(FocusPolicy.start(t0), t0)
        assertEquals(FocusSession(t0, 0L, false), paused)
        assertEquals(paused, FocusPolicy.pause(paused, t0 + minute))
    }
}
