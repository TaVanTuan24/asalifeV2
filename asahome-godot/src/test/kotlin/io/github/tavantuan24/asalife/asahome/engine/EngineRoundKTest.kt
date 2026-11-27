package io.github.tavantuan24.asalife.asahome.engine

import android.content.ComponentCallbacks2
import android.content.ComponentName
import android.os.Handler
import android.os.Looper
import android.os.Messenger
import androidx.test.core.app.ApplicationProvider
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Round K tech review (P2 1-4): every drop is counted and resynced; nothing is lost at exit. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], shadows = [ShadowGodotLib::class, ShadowGodotPlugin::class], instrumentedPackages = ["org.godotengine.godot"])
class EngineRoundKTest {
    /** P2 1: an overflow while connected (a slow host) asks for a resync as soon as the outbox drains. */
    @Test
    fun outboxOverflowWhileConnected_countsDrops_resyncsWhenDrained() {
        val reconnects = mutableListOf<Int>()
        val delayed = mutableListOf<() -> Unit>()
        val link = EngineHostLink(
            replies = Messenger(Handler(Looper.getMainLooper())),
            maxQueued = 4,
            rebind = { true },
            postDelayed = { _, b -> delayed += b },
            onReconnected = { reconnects += it },
        )
        val fb = FlakyBinder(okCalls = 100)
        link.connected(Messenger(fb))
        assertEquals(emptyList(), reconnects, "first clean connection: no resync")
        fb.aliveAlways = true
        fb.failNext = 1_000                               // the host stays alive but every send fails for now
        link.deliver("a")                                 // -> queued, retry later
        assertEquals(listOf("a"), link.outbox.toList())
        repeat(5) { link.deliver("m$it") }                // the host is slow: the outbox overflows while connected
        assertEquals(4, link.outbox.size)
        assertTrue(link.dropped >= 2, "every drop is counted (${link.dropped})")
        // requeueFront itself reports what it dropped (was silent)
        val q = ArrayDeque(listOf("x", "y", "z"))
        assertEquals(1, BridgeOutbox.requeueFront(q, "w", 3))
        assertEquals(listOf("w", "x", "y"), q.toList())
        assertEquals(0, BridgeOutbox.requeueFront(ArrayDeque(listOf("x")), "w", 3))
        // the host catches up: the retry goes through, the outbox drains -> a resync right away
        fb.failNext = 0
        while (delayed.isNotEmpty() && link.outbox.isNotEmpty()) delayed.removeAt(0)()
        assertTrue(link.outbox.isEmpty(), "drained")
        assertEquals(1, reconnects.size, "one resync once drained, without waiting for connected() ($reconnects)")
        assertTrue(reconnects.single() >= 2)
        assertEquals(0, link.dropped)
        assertEquals(1, link.resyncs)
        link.deliver("n")
        assertEquals(1, reconnects.size, "no more resyncs without drops")
    }

    /** P2 2: a full permission gate posts host.reconnected (reason gate). */
    @Test
    fun permissionGateOverflow_firesTheResyncCallback() {
        val overflows = mutableListOf<Int>()
        val gate = PermissionGate(
            needed = { if ("ask" in it) EnginePermissions.POST_NOTIFICATIONS else null },
            granted = { false },
            ask = { true },
            send = {},
            maxHeld = 3,
            onOverflow = { overflows += it },
        )
        gate.deliver("ask")
        gate.deliver("b")
        gate.deliver("c")
        assertEquals(emptyList(), overflows)
        gate.deliver("d")
        gate.deliver("e")
        assertEquals(2, gate.dropped)
        assertEquals(listOf(1), overflows, "fires once per overflow, not per dropped message")
        gate.onResult()
        assertEquals(0, gate.waiting)
        repeat(4) { gate.deliver("ask$it") }
        assertEquals(2, overflows.size, "a later overflow fires again")
    }

    @Test
    fun activityGateOverflow_postsHostReconnectedGate() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val host = FlakyBinder(okCalls = 1000)
        shadowOf(app).setComponentNameAndServiceForBindService(ComponentName(app, AsaHomeHostService::class.java), host)
        val controller = Robolectric.buildActivity(AsaHomeEngineActivity::class.java).create()
        shadowOf(Looper.getMainLooper()).idle()
        val a = controller.get()
        a.fromEngine("""{"v":1,"id":"inv","type":"event.ui","payload":{"action":"INVITES_SET","on":true}}""")
        repeat(PermissionGate.MAX_HELD + 2) { a.fromEngine("""{"v":1,"id":"p$it","type":"event.ui","payload":{"action":"PING"}}""") }
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(1, a.gateResyncs, "the activity posts host.reconnected reason gate")
        controller.destroy()
    }

    /** P2 3: messages the render thread queued just before exit still reach the host in onDestroy. */
    @Test
    fun onDestroy_drainsTheRenderThreadQueue_beforeFlush() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val host = FlakyBinder(okCalls = 100)
        shadowOf(app).setComponentNameAndServiceForBindService(ComponentName(app, AsaHomeHostService::class.java), host)
        val controller = Robolectric.buildActivity(AsaHomeEngineActivity::class.java).create()
        shadowOf(Looper.getMainLooper()).idle()
        val a = controller.get()
        a.fromEngine("""{"v":1,"id":"last1","type":"event.ui","payload":{"action":"PING"}}""")
        a.fromEngine("""{"v":1,"id":"last2","type":"event.ui","payload":{"action":"PING"}}""")
        assertEquals(2, a.exitBacklog(), "posted, not yet handed over")
        controller.destroy()                            // no idle: the posts are removed in onDestroy
        val ids = host.got.filter { "last" in it }.map { if ("last1" in it) "last1" else "last2" }
        assertEquals(listOf("last1", "last2"), ids, "drained into the link and flushed, in order")
        assertEquals(0, a.exitBacklog())
    }

    /** P2 4: UI_HIDDEN (every background) is not LOW_MEMORY; real pressure and onLowMemory are. */
    @Suppress("DEPRECATION")
    @Test
    fun uiHidden_doesNotSendLowMemory() {
        assertFalse(AsaHomeEngineActivity.isLowMemory(ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN))
        assertFalse(AsaHomeEngineActivity.isLowMemory(ComponentCallbacks2.TRIM_MEMORY_BACKGROUND))
        assertFalse(AsaHomeEngineActivity.isLowMemory(ComponentCallbacks2.TRIM_MEMORY_MODERATE))
        assertTrue(AsaHomeEngineActivity.isLowMemory(ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW))
        assertTrue(AsaHomeEngineActivity.isLowMemory(ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL))
        assertTrue(AsaHomeEngineActivity.isLowMemory(ComponentCallbacks2.TRIM_MEMORY_COMPLETE))
        assertFalse(AsaHomeEngineActivity.isLowMemory(ComponentCallbacks2.TRIM_MEMORY_RUNNING_MODERATE))
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        shadowOf(app).setComponentNameAndServiceForBindService(ComponentName(app, AsaHomeHostService::class.java), FlakyBinder(100))
        val controller = Robolectric.buildActivity(AsaHomeEngineActivity::class.java).create().start().resume()
        val a = controller.get()
        a.lifecyclePosted.clear()
        a.onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN)
        assertTrue("LOW_MEMORY" !in a.lifecyclePosted, "UI_HIDDEN sends no LOW_MEMORY")
        a.onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL)
        a.onLowMemory()
        assertEquals(listOf("LOW_MEMORY", "LOW_MEMORY"), a.lifecyclePosted.filter { it == "LOW_MEMORY" })
        controller.pause().stop().destroy()
    }
}
