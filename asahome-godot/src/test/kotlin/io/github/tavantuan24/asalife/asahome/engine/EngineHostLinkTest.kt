package io.github.tavantuan24.asalife.asahome.engine

import android.os.DeadObjectException
import android.os.Handler
import android.os.IBinder
import android.os.IInterface
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.os.Parcel
import android.os.RemoteException
import java.io.FileDescriptor
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.serialization.json.JsonObject
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Review round 3: the outbox flush must stop at the first failure and keep the order (the r2
 * loop requeued the failed message and spun forever), and the host only forgets a dead engine.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
class EngineHostLinkTest {
    private class Harness {
        val delayed = mutableListOf<Pair<Long, () -> Unit>>()
        var binds = 0
        var reconnects = mutableListOf<Int>()
        val logs = mutableListOf<String>()
        val replies = Messenger(Handler(Looper.getMainLooper()))
        val link = EngineHostLink(
            replies = replies,
            maxQueued = 8,
            rebind = { binds++; true },
            postDelayed = { d, b -> delayed += d to b },
            onReconnected = { reconnects += it },
            log = { logs += it },
        )
    }

    @Test
    fun flush_stopsAtFirstFailure_keepsOrder_noSpin_thenResendsInOrder() {
        val h = Harness()
        listOf("a", "b", "c", "d", "e").forEach(h.link::deliver)   // queued: no host yet
        assertEquals(5, h.link.outbox.size)
        val flaky = FlakyBinder(okCalls = 3)                          // register + a + b, then dead
        h.link.connected(Messenger(flaky))
        assertEquals(listOf("a", "b"), flaky.got)
        assertEquals(4, flaky.calls, "exactly one failed send, no infinite loop")
        assertNull(h.link.host)
        assertEquals(listOf("c", "d", "e"), h.link.outbox.toList(), "the failed message stays at the front")
        assertEquals(1, h.delayed.size, "one rebind scheduled")
        assertEquals(BridgeBackoff.delayMs(0), h.delayed.single().first)
        h.link.deliver("f")
        assertEquals(listOf("c", "d", "e", "f"), h.link.outbox.toList())
        h.delayed.removeAt(0).second()
        assertEquals(1, h.binds)
        val good = FlakyBinder(okCalls = 100)
        h.link.connected(Messenger(good))
        assertEquals(listOf("c", "d", "e", "f"), good.got, "order kept across the reconnect")
        assertTrue(h.link.outbox.isEmpty())
        assertEquals(listOf(0), h.reconnects, "second connection tells the engine to resync")
        h.link.deliver("g")
        assertEquals("g", good.got.last())
    }

    @Test
    fun deliver_whileQueueNotEmpty_goesBehindTheQueue_andFullQueueCountsDrops() {
        val h = Harness()
        repeat(10) { h.link.deliver("m$it") }
        assertEquals(8, h.link.outbox.size)
        assertEquals(2, h.link.dropped)
        val b = FlakyBinder(okCalls = 100)
        h.link.connected(Messenger(b))
        assertEquals((0 until 8).map { "m$it" }, b.got)
        assertEquals(0, h.link.dropped)
        assertEquals(listOf(2), h.reconnects, "lost messages make the engine resync even on the first connection")
    }

    @Test
    fun registerFailure_schedulesRebind_backoffGrows_destroyStopsEverything() {
        val h = Harness()
        h.link.connected(Messenger(FlakyBinder(okCalls = 0)))
        assertNull(h.link.host)
        assertEquals(1, h.delayed.size)
        h.link.bindingDied("again")            // already pending: no second timer
        assertEquals(1, h.delayed.size)
        h.delayed.removeAt(0).second()
        h.link.bindingDied("died")
        assertEquals(BridgeBackoff.delayMs(1), h.delayed.single().first)
        h.link.deliver("x")
        h.link.destroy()
        h.delayed.removeAt(0).second()
        assertEquals(1, h.binds, "no rebind after destroy")
        assertTrue(h.link.outbox.isEmpty())
        h.link.connected(Messenger(FlakyBinder(okCalls = 100)))
        assertNull(h.link.host, "a late connection after destroy is ignored")
    }

    @Test
    fun hostSend_onlyDeadClearsTheEngine_sizeGuard_dropsAreLogged() {
        val logs = mutableListOf<String>()
        val env = BridgeEnvelope("h1", "scene.load", JsonObject(emptyMap()))
        assertEquals(HostSend.Outcome.NO_ENGINE, HostSend.send(null, env) { logs += it })
        assertEquals(HostSend.Outcome.SENT, HostSend.send(Messenger(FlakyBinder(1)), env) { logs += it })
        assertEquals(HostSend.Outcome.DEAD, HostSend.send(Messenger(FlakyBinder(0)), env) { logs += it })
        assertEquals(HostSend.Outcome.ERROR, HostSend.send(Messenger(FlakyBinder(0) { RemoteException("busy") }), env) { logs += it })
        val big = BridgeEnvelope("h2", "scene.load", JsonObject(mapOf("pad" to kotlinx.serialization.json.JsonPrimitive("x".repeat(HostSend.MAX_ENVELOPE_BYTES)))))
        val flaky = FlakyBinder(10)
        assertEquals(HostSend.Outcome.TOO_LARGE, HostSend.send(Messenger(flaky), big) { logs += it })
        assertEquals(0, flaky.calls, "an oversized envelope never reaches the binder")
        assertTrue(logs.all { "scene.load" in it }, "every drop names its type: $logs")
        assertFalse(logs.isEmpty())
    }
    @Test
    fun poisonMessage_nonDeadRemoteException_dropsHead_counts_asksResync_keepsHost() {
        var poisons = 0
        val logs = mutableListOf<String>()
        val link = EngineHostLink(
            replies = Messenger(Handler(Looper.getMainLooper())),
            maxQueued = 8,
            rebind = { true },
            postDelayed = { _, _ -> },
            onReconnected = {},
            onPoison = { poisons++ },
            log = { logs += it },
        )
        listOf("a", "bad", "c").forEach(link::deliver)
        lateinit var fb: FlakyBinder
        fb = FlakyBinder(okCalls = 2) { fb.okCalls = 100; RemoteException("TransactionTooLarge") }   // register + a, then "bad" refused
        link.connected(Messenger(fb))
        assertEquals(listOf("a", "c"), fb.got, "the poison head is dropped and the rest still goes out")
        assertEquals(1, link.poisoned)
        assertEquals(1, poisons, "the engine is asked to resync once")
        assertTrue(link.host != null, "a refused message is not a dead engine")
        assertTrue(link.outbox.isEmpty())
        fb.okCalls = 0
        link.deliver("d")                       // live send refused the same way
        assertEquals(2, link.poisoned)
        assertTrue(link.host != null)
        assertTrue(link.outbox.isEmpty(), "never stuck behind a message that can never be delivered")
        assertTrue(logs.any { "dropped" in it })
    }

    @Test
    fun hostSend_limitIs200kChars() {
        // round F TECH 3: the one cap is 256 K chars on both sides (was 200 K here, 256 K in decode)
        assertEquals(262_144, HostSend.MAX_ENVELOPE_BYTES)
        val ok = BridgeEnvelope("h3", "scene.load", JsonObject(mapOf("pad" to kotlinx.serialization.json.JsonPrimitive("x".repeat(150_000)))))
        // round E: 150 K chars travel as 5 chunks of <= 64 KB
        assertEquals(HostSend.Outcome.SENT, HostSend.send(Messenger(FlakyBinder(5)), ok) {})
        val over = BridgeEnvelope("h4", "scene.load", JsonObject(mapOf("pad" to kotlinx.serialization.json.JsonPrimitive("\u00e2".repeat(263_000)))))
        assertEquals(HostSend.Outcome.TOO_LARGE, HostSend.send(Messenger(FlakyBinder(1)), over) {})
    }
}
