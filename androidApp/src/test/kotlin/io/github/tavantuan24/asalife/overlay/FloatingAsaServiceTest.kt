package io.github.tavantuan24.asalife.overlay

import android.content.Intent
import android.os.Looper
import android.provider.Settings
import android.view.WindowManager
import io.github.tavantuan24.asalife.domain.overlay.FloatingAsaEvent
import io.github.tavantuan24.asalife.domain.overlay.FloatingAsaPhase
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSettings
import org.robolectric.shadows.ShadowWindowManagerImpl

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestAsaLifeApplication::class)
class FloatingAsaServiceTest {
    @Test
    fun addView_usesOverlayTypeAndPassesOutsideTouches_andRemoveViewRunsOnDestroy() {
        ShadowSettings.setCanDrawOverlays(true)
        val app = RuntimeEnvironment.getApplication() as TestAsaLifeApplication
        app.floatingAsaHub.reset()
        app.floatingAsaHub.reduce(FloatingAsaEvent.UserEnable)
        app.floatingAsaHub.reduce(FloatingAsaEvent.ConsentGranted)
        val controller = Robolectric.buildService(FloatingAsaService::class.java, Intent(app, FloatingAsaService::class.java))
            .create()
        controller.startCommand(0, 1)
        shadowOf(Looper.getMainLooper()).idle()
        val windowManager = app.getSystemService(WindowManager::class.java)
        val views = (shadowOf(windowManager) as ShadowWindowManagerImpl).getViews()
        assertTrue(views.isNotEmpty(), "overlay view was not added")
        val params = views.first().layoutParams as WindowManager.LayoutParams
        assertEquals(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, params.type)
        assertEquals(OverlayWindowHost.OVERLAY_FLAGS, params.flags and OverlayWindowHost.OVERLAY_FLAGS)
        assertEquals(0, params.flags and WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED)
        assertTrue(params.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE != 0)
        assertTrue(params.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL != 0)
        assertEquals(0, params.flags and WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS)
        controller.destroy()
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue((shadowOf(windowManager) as ShadowWindowManagerImpl).getViews().isEmpty())
    }

    @Test
    fun missingPermission_doesNotAddAView_andRevokes() {
        ShadowSettings.setCanDrawOverlays(false)
        val app = RuntimeEnvironment.getApplication() as TestAsaLifeApplication
        app.floatingAsaHub.reset()
        app.floatingAsaHub.reduce(FloatingAsaEvent.UserEnable)
        app.floatingAsaHub.reduce(FloatingAsaEvent.ConsentGranted)
        val controller = Robolectric.buildService(FloatingAsaService::class.java).create()
        controller.startCommand(0, 1)
        shadowOf(Looper.getMainLooper()).idle()
        val windowManager = app.getSystemService(WindowManager::class.java)
        assertTrue((shadowOf(windowManager) as ShadowWindowManagerImpl).getViews().isEmpty())
        assertEquals(FloatingAsaPhase.REVOKED, app.floatingAsaHub.state.value.phase)
        assertFalse(Settings.canDrawOverlays(app))
        controller.destroy()
    }

    @Test
    fun badToken_isSwallowed() {
        ShadowSettings.setCanDrawOverlays(true)
        val app = RuntimeEnvironment.getApplication() as TestAsaLifeApplication
        val windowManager = app.getSystemService(WindowManager::class.java)
        val host = OverlayWindowHost(
            context = app,
            windowManager = object : WindowManager by windowManager {
                override fun addView(view: android.view.View?, params: android.view.ViewGroup.LayoutParams?) {
                    throw WindowManager.BadTokenException("revoked")
                }
            },
            lifecycleOwner = OverlayLifecycleOwner(),
            onRevoked = {},
            onPlaced = {},
            onTap = {},
            onAction = {},
        )
        host.show(0, 0)
        assertFalse(host.isAttached())
    }

    @Test
    fun queuedDrag_afterHide_doesNotReattach() {
        ShadowSettings.setCanDrawOverlays(true)
        val app = RuntimeEnvironment.getApplication() as TestAsaLifeApplication
        val windowManager = app.getSystemService(WindowManager::class.java)
        val host = OverlayWindowHost(
            context = app,
            windowManager = windowManager,
            lifecycleOwner = OverlayLifecycleOwner(),
            onRevoked = {},
            onPlaced = {},
            onTap = {},
            onAction = {},
        )
        host.show(12, 24)
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(host.isAttached())
        host.queueDrag(30f, 16f)
        host.hide()
        shadowOf(Looper.getMainLooper()).idle()
        assertFalse(host.isAttached())
        assertTrue((shadowOf(windowManager) as ShadowWindowManagerImpl).getViews().isEmpty())
        host.finishDrag()
        host.destroy()
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue((shadowOf(windowManager) as ShadowWindowManagerImpl).getViews().isEmpty())
    }

    @Test
    fun tapTogglesPanel_greetingOnlyOnOpen() {
        ShadowSettings.setCanDrawOverlays(true)
        val app = RuntimeEnvironment.getApplication() as TestAsaLifeApplication
        app.floatingAsaHub.reset()
        app.floatingAsaHub.reduce(FloatingAsaEvent.UserEnable)
        app.floatingAsaHub.reduce(FloatingAsaEvent.ConsentGranted)
        val controller = Robolectric.buildService(FloatingAsaService::class.java, Intent(app, FloatingAsaService::class.java))
            .create()
        controller.startCommand(0, 1)
        shadowOf(Looper.getMainLooper()).idle()
        val service = controller.get()
        service.onBubbleTap()
        assertTrue(service.host.ui.panelOpen)
        assertNotNull(service.host.ui.line, "opening greets")
        service.host.ui.line = null
        service.onBubbleTap()
        assertFalse(service.host.ui.panelOpen, "a second tap closes the shortcuts")
        assertNull(service.host.ui.line, "closing does not greet")
        service.onBubbleTap()
        assertTrue(service.host.ui.panelOpen)
        assertNotNull(service.host.ui.line)
        controller.destroy()
    }
}
