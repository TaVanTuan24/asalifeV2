package io.github.tavantuan24.asalife.live2d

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
}
