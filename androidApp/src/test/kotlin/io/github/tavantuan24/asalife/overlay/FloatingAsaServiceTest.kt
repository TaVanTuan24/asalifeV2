package io.github.tavantuan24.asalife.overlay

import android.content.Intent
import android.os.Looper
import android.provider.Settings
import android.view.WindowManager
import io.github.tavantuan24.asalife.domain.overlay.BubbleQuickAction
import io.github.tavantuan24.asalife.domain.overlay.FloatingAsaEvent
import io.github.tavantuan24.asalife.domain.overlay.FloatingAsaPhase
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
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
        awaitMain { app.floatingAsaHub.state.value.phase == FloatingAsaPhase.SHOWN }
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
    fun tapTogglesTheIndependentPanel() {
        ShadowSettings.setCanDrawOverlays(true)
        val app = RuntimeEnvironment.getApplication() as TestAsaLifeApplication
        app.floatingAsaHub.reset()
        app.floatingAsaHub.reduce(FloatingAsaEvent.UserEnable)
        app.floatingAsaHub.reduce(FloatingAsaEvent.ConsentGranted)
        val controller = Robolectric.buildService(FloatingAsaService::class.java, Intent(app, FloatingAsaService::class.java))
            .create()
        controller.startCommand(0, 1)
        awaitMain { app.floatingAsaHub.state.value.phase == FloatingAsaPhase.SHOWN }
        val service = controller.get()
        service.onBubbleTap()
        assertTrue(service.host.isPanelOpen())
        service.onBubbleTap()
        assertFalse(service.host.isPanelOpen(), "a second tap closes the shortcuts")
        service.onBubbleTap()
        assertTrue(service.host.isPanelOpen())
        val firstMonitor = assertNotNull(service.appearanceJob)
        service.onQuickAction(BubbleQuickAction.HIDE)
        assertFalse(service.host.isPanelOpen())
        assertFalse(service.host.isAttached())
        assertTrue(firstMonitor.isCancelled)
        assertNull(service.appearanceJob)
        service.onStartCommand(Intent().setAction(OverlayIntents.ACTION_SHOW), 0, 2)
        assertTrue(service.host.isAttached())
        assertNotSame(firstMonitor, assertNotNull(service.appearanceJob))
        controller.destroy()
    }

    @Test
    fun stopFromThePanel_isPersistedBeforeRestoreCanStartTheServiceAgain() {
        ShadowSettings.setCanDrawOverlays(true)
        val app = RuntimeEnvironment.getApplication() as TestAsaLifeApplication
        app.floatingAsaHub.reset()
        app.floatingAsaHub.reduce(FloatingAsaEvent.UserEnable)
        app.floatingAsaHub.reduce(FloatingAsaEvent.ConsentGranted)
        val controller = Robolectric.buildService(FloatingAsaService::class.java).create()
        controller.startCommand(0, 1)
        awaitMain { app.floatingAsaHub.state.value.phase == FloatingAsaPhase.SHOWN }
        controller.get().onQuickAction(BubbleQuickAction.STOP)

        val stillEnabled = CompletableDeferred<Boolean>()
        CoroutineScope(Dispatchers.Main.immediate).launch {
            val container = app.ownedContainer
            container.overlayController.restore()
            stillEnabled.complete(container.overlayPreferences.read(container.profileRepository.initialize().id).enabled)
        }
        awaitMain { stillEnabled.isCompleted }
        assertFalse(runBlocking { stillEnabled.await() })
        assertEquals(FloatingAsaPhase.OFF, app.floatingAsaHub.state.value.phase)
        assertFalse(controller.get().host.isAttached())
        app.floatingAsaHub.reduce(FloatingAsaEvent.UserEnable)
        app.floatingAsaHub.reduce(FloatingAsaEvent.ConsentGranted)
        controller.destroy()
        assertEquals(FloatingAsaPhase.STARTING, app.floatingAsaHub.state.value.phase)
    }

    private fun awaitMain(condition: () -> Boolean) {
        val looper = shadowOf(Looper.getMainLooper())
        val end = System.nanoTime() + 5_000_000_000L
        while (!condition() && System.nanoTime() < end) {
            looper.idle()
            Thread.sleep(5)
        }
        assertTrue(condition(), "overlay did not finish starting")
    }
}
