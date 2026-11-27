package io.github.tavantuan24.asalife.asahome.engine

import android.content.ComponentName
import android.content.ComponentCallbacks2
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.godotengine.godot.GodotLib
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements

/** The Godot native library cannot load on the JVM: its static initializer is skipped (native calls are no-ops). */
@Implements(GodotLib::class)
class ShadowGodotLib {
    companion object {
        @JvmStatic
        @Implementation
        fun __staticInitializer__() = Unit
    }
}

/** GodotPlugin's static initializer reflects over GL classes that android-all does not ship. */
@Implements(org.godotengine.godot.plugin.GodotPlugin::class)
class ShadowGodotPlugin {
    companion object {
        @JvmStatic
        @Implementation
        fun __staticInitializer__() = Unit
    }
}

/** Review round 3: basic AsaHomeEngineActivity lifecycle (bind, register, queue, unbind, no rebind after destroy). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], shadows = [ShadowGodotLib::class, ShadowGodotPlugin::class], instrumentedPackages = ["org.godotengine.godot"])
class AsaHomeEngineActivityTest {
    @Test
    fun create_bindsAndRegisters_lifecycleIsSafe_destroyUnbindsAndStopsRebinds() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val host = FlakyBinder(okCalls = 100)
        val component = ComponentName(app, AsaHomeHostService::class.java)
        shadowOf(app).setComponentNameAndServiceForBindService(component, host)
        val controller = Robolectric.buildActivity(AsaHomeEngineActivity::class.java).create()
        shadowOf(Looper.getMainLooper()).idle()
        val bound = shadowOf(app).boundServiceConnections
        assertEquals(1, bound.size, "binds the host service in onCreate")
        assertEquals(1, host.registers, "registers its reply messenger once connected")
        controller.start().resume()
        controller.get().onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW)
        controller.pause().stop()
        // the binding dies: a rebind is scheduled with backoff
        bound.single().onBindingDied(component)
        controller.destroy()
        shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(60))
        assertTrue(shadowOf(app).unboundServiceConnections.isNotEmpty(), "unbinds on destroy")
        assertEquals(1, host.registers, "no rebind or register after destroy")
    }

    /** Round H TECH 2: a message held by the permission gate counts in the exit backlog until it goes out. */
    @Test
    fun exitBacklog_countsAMessageHeldByThePermissionGate() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val host = FlakyBinder(okCalls = 100)
        val component = ComponentName(app, AsaHomeHostService::class.java)
        shadowOf(app).setComponentNameAndServiceForBindService(component, host)
        val controller = Robolectric.buildActivity(AsaHomeEngineActivity::class.java).create()
        shadowOf(Looper.getMainLooper()).idle()
        val activity = controller.get()
        val invites = """{"v":1,"id":"inv1","type":"event.ui","payload":{"action":"INVITES_SET","on":true}}"""
        activity.fromEngine(invites)
        assertEquals(1, activity.exitBacklog(), "posted, not yet on the main thread")
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(1, activity.exitBacklog(), "held behind the notification prompt: the exit still waits")
        assertTrue(host.got.none { "inv1" in it }, "not sent while the prompt is open")
        activity.fromEngine("""{"v":1,"id":"after1","type":"event.ui","payload":{"action":"PING"}}""")
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(2, activity.exitBacklog(), "a later message waits behind it (order kept)")
        activity.onRequestPermissionsResult(EnginePermissions.REQUEST, arrayOf(EnginePermissions.POST_NOTIFICATIONS), intArrayOf(-1))
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(0, activity.exitBacklog(), "answered: both went out, nothing left to wait for")
        assertEquals(listOf("inv1", "after1"), host.got.filter { "inv1" in it || "after1" in it }.map { if ("inv1" in it) "inv1" else "after1" })
        controller.destroy()
    }
}
