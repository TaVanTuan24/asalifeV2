package io.github.tavantuan24.asalife.app

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest

class PlannerSectionWriteTest {
    @Test
    fun leavingPlannerWhileTheWriteIsHeld_stillSavesTheNewSection() = runTest {
        val held = CompletableDeferred<Unit>()
        var stored = "Schedule"
        val composition = launch {
            persistPlannerSection(Mutex()) {
                held.await()
                stored = "Alarms"
            }
        }
        advanceUntilIdle()
        // Leaving Planner cancels the composition scope while the database write is still pending.
        composition.cancel()
        held.complete(Unit)
        advanceUntilIdle()
        assertEquals("Alarms", stored)
    }

    @Test
    fun failedWrite_reportsFalse_soTheWarningShows() = runTest {
        assertFalse(persistPlannerSection(Mutex()) { error("disk full") })
        assertTrue(persistPlannerSection(Mutex()) { })
    }
}
