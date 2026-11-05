package io.github.tavantuan24.asalife.live2d

import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Live2DFailureGateTest {
    @Test
    fun shutdown_dropsGlErrors() {
        var calls = 0
        val gate = Live2DFailureGate { calls += 1 }
        gate.beginShutdown()
        gate.report(IllegalStateException("eglSwapBuffers 0x300d"))
        assertEquals(0, calls)
        assertFalse(gate.isFailed())
        assertTrue(gate.isShuttingDown())
    }

    @Test
    fun failureBeforeShutdown_notifiesOnce() {
        var calls = 0
        val gate = Live2DFailureGate { calls += 1 }
        val error = IllegalStateException("eglCreateContext")
        gate.report(error)
        gate.report(error)
        assertEquals(1, calls)
        assertTrue(gate.isFailed())
        gate.beginShutdown()
        gate.report(IllegalStateException("eglDestroySurface"))
        assertEquals(1, calls)
    }

    @Test
    fun failureAfterRecreate_reportsOnTheNextStage() {
        var calls = 0
        val retired = Live2DFailureGate { calls += 1 }
        retired.beginShutdown()
        retired.report(IllegalStateException("eglDestroySurface"))
        retired.report(IllegalStateException("eglMakeCurrent"))
        assertEquals(0, calls)
        assertFalse(retired.isFailed())

        val recreated = Live2DFailureGate { calls += 1 }
        val error = IllegalStateException("eglCreateContext")
        recreated.report(error)
        recreated.report(error)
        assertEquals(1, calls)
        assertTrue(recreated.isFailed())
        assertFalse(recreated.isShuttingDown())
    }

    @Test
    fun concurrentReports_invokeCallbackAtMostOnce() {
        val calls = AtomicInteger()
        val gate = Live2DFailureGate { calls.incrementAndGet() }
        val start = CountDownLatch(1)
        val done = CountDownLatch(100)
        repeat(100) {
            Thread {
                start.await()
                gate.report(IllegalStateException("egl"))
                done.countDown()
            }.start()
        }
        start.countDown()
        assertTrue(done.await(10, TimeUnit.SECONDS))
        assertEquals(1, calls.get())
        assertTrue(gate.isFailed())
    }

    @Test
    fun shutdownMidFlight_skipsCallbackAndKeepsFailed() {
        val calls = AtomicInteger()
        val claimed = CountDownLatch(1)
        val release = CountDownLatch(1)
        val gate = Live2DFailureGate(
            onFailed = { calls.incrementAndGet() },
            afterClaim = {
                claimed.countDown()
                assertTrue(release.await(5, TimeUnit.SECONDS))
            },
        )
        val worker = Thread { gate.report(IllegalStateException("egl")) }
        worker.start()
        assertTrue(claimed.await(5, TimeUnit.SECONDS))
        gate.beginShutdown()
        release.countDown()
        worker.join(5_000)
        assertEquals(0, calls.get())
        assertTrue(gate.isFailed())
        assertTrue(gate.isShuttingDown())
    }

    @Test
    fun retiredSession_doesNotReleaseTheNextContext() {
        val first = Live2DGlSessions.open()
        val second = Live2DGlSessions.open()
        var releases = 0
        Live2DGlSessions.close(first) { releases += 1 }
        assertEquals(0, releases)
        Live2DGlSessions.close(second) { releases += 1 }
        assertEquals(1, releases)
        Live2DGlSessions.close(second) { releases += 1 }
        assertEquals(1, releases)
    }
}
