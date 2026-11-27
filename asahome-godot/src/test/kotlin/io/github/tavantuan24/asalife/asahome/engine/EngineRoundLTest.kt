package io.github.tavantuan24.asalife.asahome.engine

import android.content.ComponentCallbacks2
import android.content.ComponentName
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import java.time.Duration
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Round L tech review (7.8): the resync after a gate overflow arrives; Android 14+ trim; capped lifecycle log. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], shadows = [ShadowGodotLib::class, ShadowGodotPlugin::class], instrumentedPackages = ["org.godotengine.godot"])
class EngineRoundLTest {
    private val resync = """{"v":1,"id":"rs","type":"request.resync","payload":{"reason":"reconnected","dropped":2}}"""

    /** P2 1: the engine's request.resync after an overflow is not dropped into the same full gate. */
    @Test
    fun gateOverflow_theEnginesResync_reachesTheHost() {
        val sent = mutableListOf<String>()
        lateinit var gate: PermissionGate
        gate = PermissionGate(
            needed = { if ("ask" in it) EnginePermissions.POST_NOTIFICATIONS else null },
            granted = { false },
            ask = { true },
            send = { sent += it },
            maxHeld = 3,
            // the engine answers host.reconnected with request.resync while the gate is still full
            onOverflow = { gate.deliver(resync) },
        )
        gate.deliver("ask")
        gate.deliver("b")
        gate.deliver("c")
        gate.deliver("d")                     // full: dropped -> onOverflow -> the resync comes in
        gate.deliver(resync)                  // a second resync while one already waits: one is enough
        assertEquals(1, gate.resyncBypassed, "the resync bypassed the cap once")
        assertTrue(sent.isEmpty(), "nothing passes while the prompt is open")
        gate.onResult()
        assertEquals(listOf("ask", "b", "c", resync), sent, "the resync reaches the host, in order, after the prompt")
    }

    @Test
    fun activity_gateOverflow_resyncArrivesAtTheHostBinder() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val host = FlakyBinder(okCalls = 1000)
        shadowOf(app).setComponentNameAndServiceForBindService(ComponentName(app, AsaHomeHostService::class.java), host)
        val controller = Robolectric.buildActivity(AsaHomeEngineActivity::class.java).create()
        shadowOf(Looper.getMainLooper()).idle()
        val a = controller.get()
        a.fromEngine("""{"v":1,"id":"inv","type":"event.ui","payload":{"action":"INVITES_SET","on":true}}""")
        repeat(PermissionGate.MAX_HELD + 2) { a.fromEngine("""{"v":1,"id":"p$it","type":"event.ui","payload":{"action":"PING"}}""") }
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(1, a.gateResyncs, "host.reconnected (gate) posted to the engine")
        a.fromEngine(resync)                  // main.gd's answer
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(host.got.none { "request.resync" in it }, "held behind the prompt for now")
        a.onRequestPermissionsResult(EnginePermissions.REQUEST, arrayOf(EnginePermissions.POST_NOTIFICATIONS), intArrayOf(-1))
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(1, host.got.count { "request.resync" in it }, "the resync reached the host binder (${host.got.size} messages)")
        controller.destroy()
    }

    /** P3 1 / round M tech P2 1: API 34+: BACKGROUND posts LOW_MEMORY right away, debounced; a
     *  resume before it runs cancels it. */
    @Test
    fun api34_backgroundTrim_isLowMemory_rightAway_debounced_cancelledOnResume() {
        assertTrue(AsaHomeEngineActivity.trimLevelsGone(34) && !AsaHomeEngineActivity.trimLevelsGone(33))
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        shadowOf(app).setComponentNameAndServiceForBindService(ComponentName(app, AsaHomeHostService::class.java), FlakyBinder(100))
        val controller = Robolectric.buildActivity(AsaHomeEngineActivity::class.java).create().start().resume()
        val a = controller.get()
        var now = 1_000_000L
        a.clock = { now }
        val looper = shadowOf(Looper.getMainLooper())
        fun lows() = a.lifecyclePosted.count { it == "LOW_MEMORY" }
        controller.pause()
        a.onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_BACKGROUND)
        looper.idle()
        assertEquals(0, lows(), "round N tech P2 3: not at once (a ${AsaHomeEngineActivity.BACKGROUND_FLUSH_DELAY_MS} ms grace)")
        looper.idleFor(java.time.Duration.ofMillis(AsaHomeEngineActivity.BACKGROUND_FLUSH_DELAY_MS))
        assertEquals(1, lows(), "LOW_MEMORY after the short grace on BACKGROUND (no 30 s wait)")
        a.onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_BACKGROUND)
        a.onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_BACKGROUND)
        looper.idleFor(java.time.Duration.ofMillis(AsaHomeEngineActivity.BACKGROUND_FLUSH_DELAY_MS))
        assertEquals(1, lows(), "debounced: once per background stay")
        controller.resume()
        // a second stay within the debounce window: nothing
        now += 20_000
        controller.pause()
        a.onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_BACKGROUND)
        looper.idleFor(java.time.Duration.ofMillis(AsaHomeEngineActivity.BACKGROUND_FLUSH_DELAY_MS))
        assertEquals(1, lows(), "not again within ${AsaHomeEngineActivity.LOW_DEBOUNCE_MS} ms")
        controller.resume()
        // after the window: a trim queued, then the user returns before it runs -> cancelled
        now += AsaHomeEngineActivity.LOW_DEBOUNCE_MS
        controller.pause()
        a.onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_BACKGROUND)   // queued on the paused main looper
        controller.resume()
        looper.idle()
        assertEquals(1, lows(), "the overdue LOW_MEMORY never runs after the return (strips kept)")
        assertEquals(1, a.backgroundLowCancelled)
        assertEquals("RESUMED", a.lifecyclePosted.last())
        // round N tech P2 3: a quick shop round trip (back within the grace) flushes nothing
        now += AsaHomeEngineActivity.LOW_DEBOUNCE_MS
        controller.pause()
        a.onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_BACKGROUND)
        looper.idleFor(java.time.Duration.ofMillis(2_000))
        controller.resume()
        looper.idleFor(java.time.Duration.ofMillis(AsaHomeEngineActivity.BACKGROUND_FLUSH_DELAY_MS * 2))
        assertEquals(1, lows(), "a 2 s shop round trip keeps the strips")
        controller.pause().stop().destroy()
    }

    @Config(sdk = [33])
    @Test
    fun api33_backgroundTrim_staysIgnored() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        shadowOf(app).setComponentNameAndServiceForBindService(ComponentName(app, AsaHomeHostService::class.java), FlakyBinder(100))
        val controller = Robolectric.buildActivity(AsaHomeEngineActivity::class.java).create().start().resume()
        val a = controller.get()
        var now = 0L
        a.clock = { now }
        controller.pause()
        now += 60_000
        a.onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_BACKGROUND)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(60))
        assertEquals(0, a.lifecyclePosted.count { it == "LOW_MEMORY" }, "pre-14 devices still get the real RUNNING_* levels")
        controller.resume()
        controller.pause().stop().destroy()
    }

    /** P3 3: the lifecycle log is capped. */
    @Test
    fun lifecyclePosted_isCapped() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        shadowOf(app).setComponentNameAndServiceForBindService(ComponentName(app, AsaHomeHostService::class.java), FlakyBinder(1000))
        val controller = Robolectric.buildActivity(AsaHomeEngineActivity::class.java).create().start().resume()
        repeat(100) { controller.pause().resume() }
        val a = controller.get()
        assertEquals(AsaHomeEngineActivity.LIFECYCLE_KEEP, a.lifecyclePosted.size, "only the last ${AsaHomeEngineActivity.LIFECYCLE_KEEP} kept")
        assertEquals("RESUMED", a.lifecyclePosted.last())
        controller.pause().stop().destroy()
    }
}
