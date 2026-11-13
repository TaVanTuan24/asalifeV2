package io.github.tavantuan24.asalife.live2d

import android.app.Activity
import android.view.ViewGroup
import android.widget.FrameLayout
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Settings -> Home must reuse the loaded stage instead of reloading the model. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestAsaLifeApplication::class)
class Live2DStageCacheTest {
    @After
    fun tearDown() {
        Live2DStageCache.release()
    }

    @Test
    fun keptStage_survivesDetachAndIsReusedForTheSameActivityAndModel() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        val home = FrameLayout(activity)
        activity.setContentView(home)
        val view = Live2DTextureView(activity)
        view.bind(IdleRenderer()) {}
        Live2DStageCache.adopt(view, activity, "asa/model.json")
        home.addView(view, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        assertTrue(Live2DStageCache.park(view))
        home.removeView(view)
        Thread.sleep(50)
        assertFalse("kept stage must not stop on detach", view.isRenderThreadStopped())

        assertNull(Live2DStageCache.take(activity, "other/model.json"))
        assertTrue("a different model releases the kept stage", waitStopped(view))
    }

    @Test
    fun takeReturnsTheSameStage_andReleaseForActivityStopsIt() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        val home = FrameLayout(activity)
        activity.setContentView(home)
        val view = Live2DTextureView(activity)
        view.bind(IdleRenderer()) {}
        Live2DStageCache.adopt(view, activity, "asa/model.json")
        home.addView(view)
        Live2DStageCache.park(view)
        home.removeView(view)

        val again = Live2DStageCache.take(activity, "asa/model.json")
        assertSame(view, again)
        home.addView(view)
        assertFalse(view.isRenderThreadStopped())

        Live2DStageCache.releaseFor(activity)
        assertTrue(waitStopped(view))
        assertFalse(Live2DStageCache.isHolding(view))
    }

    @Test
    fun parkRefusesAStageThatIsNotKept() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        val view = Live2DTextureView(activity)
        try {
            assertFalse(Live2DStageCache.park(view))
        } finally {
            view.shutdownAndWait()
        }
    }

    @Test
    fun snapshotIsOnlyHandedOverForTheKeptStage() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        val view = Live2DTextureView(activity)
        view.bind(IdleRenderer()) {}
        Live2DStageCache.adopt(view, activity, "asa/model.json")
        // No GL surface under Robolectric: nothing to keep, nothing handed over.
        Live2DStageCache.keepSnapshot(view, activity, "asa/model.json")
        assertNull(Live2DStageCache.takeSnapshot(activity, "asa/model.json"))
        assertNull(view.snapshot())
        Live2DStageCache.dropSnapshot()
        assertNull(Live2DStageCache.takeSnapshot(activity, "other/model.json"))
    }

    private fun waitStopped(view: Live2DTextureView): Boolean {
        val deadline = System.nanoTime() + 2_000_000_000L
        while (!view.isRenderThreadStopped() && System.nanoTime() < deadline) Thread.sleep(10)
        return view.isRenderThreadStopped()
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
