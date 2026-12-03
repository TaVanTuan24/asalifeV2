package io.github.tavantuan24.asalife.live2d

import android.app.Activity
import android.view.View
import android.view.ViewGroup
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Builds a real [Live2DTextureView]. Setting a background drawable throws
 * UnsupportedOperationException on HyperOS; this must keep failing the build
 * if that call comes back.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestAsaLifeApplication::class)
class Live2DTextureViewTest {
    @Test
    fun constructBindAndShutdown_doesNotSetABackground() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        val view = Live2DTextureView(activity)
        activity.addContentView(
            view,
            ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            ),
        )
        try {
            assertNull(view.background)
            view.bind(IdleRenderer()) {}
            view.onPause()
            view.onResume()
            view.shutdownAndWait()
            val secondWaitStarted = System.nanoTime()
            view.shutdownAndWait()
            val secondWaitMs = (System.nanoTime() - secondWaitStarted) / 1_000_000L
            assertTrue("second shutdown waited ${secondWaitMs}ms", secondWaitMs < 100L)
            activity.setContentView(View(activity))
            val deadline = System.nanoTime() + 2_000_000_000L
            while (!view.isRenderThreadStopped() && System.nanoTime() < deadline) {
                Thread.sleep(10)
            }
            assertTrue(view.isRenderThreadStopped())
            assertNull(view.background)
        } finally {
            view.shutdownAndWait()
        }
    }

    @Test
    fun surfaceUpdateBeforeTheFirstDrawnFrame_isNotReportedAsShown() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        val view = Live2DTextureView(activity)
        try {
            view.bind(IdleRenderer()) {}
            var shown = 0
            view.onFrameShown = { shown++ }
            // A recreated activity's new window posts an update while the model still loads.
            view.onSurfaceTextureUpdated(android.graphics.SurfaceTexture(false))
            assertEquals(0, shown)
            assertTrue(view.onFrameShown != null)
        } finally {
            view.shutdownAndWait()
        }
    }

    private class IdleRenderer : Live2DRenderer {
        override fun isFailed(): Boolean = false
        override fun isShuttingDown(): Boolean = false
        override fun beginShutdown() = Unit
        override fun setMotionAllowed(allowed: Boolean) = Unit
        override fun playTap() = Unit
        override fun release() = Unit
        override fun reportFailure(error: Throwable) = Unit
        override fun onSurfaceCreated() = Unit
        override fun onSurfaceChanged(width: Int, height: Int) = Unit
        override fun onDrawFrame() = Unit
    }
}
