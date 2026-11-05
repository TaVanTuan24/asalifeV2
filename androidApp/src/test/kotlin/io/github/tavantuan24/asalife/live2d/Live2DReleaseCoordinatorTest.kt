package io.github.tavantuan24.asalife.live2d

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Live2DReleaseCoordinatorTest {
    @Test
    fun dropSuccess_returnsTrueWithoutDeferredRelease() {
        var waits = 0
        lateinit var coordinator: Live2DReleaseCoordinator
        coordinator = Live2DReleaseCoordinator(
            awaitLatch = { latch, _ ->
                waits += 1
                coordinator.onWindowDestroyed()
                latch.count == 0L
            },
        )
        assertTrue(coordinator.dropWindowAndWait())
        var released = 0
        assertTrue(coordinator.retainUntilDropped { released += 1 })
        assertEquals(0, released)
        assertEquals(null, coordinator.pollAction())
        assertFalse(coordinator.isStopped())
        assertEquals(1, waits)
    }

    @Test
    fun dropTimeout_returnsFalse_andReleasesLater() {
        var now = 0L
        val waits = mutableListOf<Long>()
        val coordinator = Live2DReleaseCoordinator(
            releaseWaitMs = RELEASE_WAIT_MS,
            nanoTime = { now },
            awaitLatch = { _, waitMs ->
                waits += waitMs
                now += waitMs * 1_000_000L
                false
            },
        )
        assertFalse(coordinator.dropWindowAndWait())
        var released = 0
        assertFalse(coordinator.retainUntilDropped { released += 1 })
        assertEquals(0, released)
        assertEquals(ReleaseAction.DROP_WINDOW, coordinator.pollAction())
        coordinator.onWindowDestroyed()
        assertEquals(1, released)
        assertEquals(null, coordinator.pollAction())
        assertEquals(RELEASE_WAIT_MS, waits.sum())
        assertFalse(coordinator.isStopped())
    }

    @Test
    fun secondShutdown_doesNotWait() {
        var now = 0L
        var waits = 0
        val coordinator = Live2DReleaseCoordinator(
            nanoTime = { now },
            awaitLatch = { _, waitMs ->
                waits += 1
                now += waitMs * 1_000_000L
                false
            },
        )
        assertFalse(coordinator.shutdownAndWait(onRenderThread = false))
        assertEquals(1, waits)
        assertTrue(coordinator.isQuit())
        assertFalse(coordinator.shutdownAndWait(onRenderThread = false))
        assertEquals(1, waits)
        assertFalse(coordinator.isStopped())
        coordinator.onThreadExited()
        assertTrue(coordinator.isStopped())
        assertFalse(coordinator.isQuit())
        assertEquals(null, coordinator.pollAction())
    }

    @Test
    fun dropAfterStopped_returnsTrueWithoutWaiting() {
        var waits = 0
        val coordinator = Live2DReleaseCoordinator(
            awaitLatch = { _, _ ->
                waits += 1
                false
            },
        )
        coordinator.onThreadExited()
        assertTrue(coordinator.isStopped())
        assertTrue(coordinator.dropWindowAndWait())
        assertEquals(0, waits)
        assertTrue(coordinator.shutdownAndWait(onRenderThread = false))
        assertEquals(0, waits)
    }

    @Test
    fun dropAndShutdown_shareOneWaitBudget() {
        var now = 0L
        val waits = mutableListOf<Long>()
        val coordinator = Live2DReleaseCoordinator(
            releaseWaitMs = RELEASE_WAIT_MS,
            nanoTime = { now },
            awaitLatch = { _, waitMs ->
                waits += waitMs
                now += waitMs * 1_000_000L
                false
            },
        )
        assertFalse(coordinator.dropWindowAndWait())
        assertFalse(coordinator.shutdownAndWait(onRenderThread = false))
        assertEquals(RELEASE_WAIT_MS, waits.sum())
        assertTrue(waits.sum() <= RELEASE_WAIT_MS)
    }

    @Test
    fun renderThreadShutdown_doesNotConsumeTheMainWait() {
        var waits = 0
        val coordinator = Live2DReleaseCoordinator(
            awaitLatch = { _, _ ->
                waits += 1
                false
            },
        )
        assertFalse(coordinator.shutdownAndWait(onRenderThread = true))
        assertEquals(0, waits)
        assertTrue(coordinator.isQuit())
        assertFalse(coordinator.shutdownAndWait(onRenderThread = false))
        assertEquals(1, waits)
    }
}
