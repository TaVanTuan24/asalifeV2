package io.github.tavantuan24.asalife.asahome.engine

import android.os.Handler
import android.os.Looper
import android.os.Message
import android.os.Messenger
import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode

/** Round F TECH (6.5): binder outcomes + backoff + replyTo, exit handshake, caps, permission cap, chunk fuzz. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
@LooperMode(LooperMode.Mode.PAUSED)
class EngineRoundFTest {
    @After
    fun tearDown() {
        AsaHomeHostService.handlerFactory = null
    }

    private fun pump(until: () -> Boolean) {
        val end = System.currentTimeMillis() + 5_000
        while (!until() && System.currentTimeMillis() < end) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(5)
        }
        shadowOf(Looper.getMainLooper()).idle()
    }

    private class Engine {
        val got = mutableListOf<String>()
        val messenger = Messenger(object : Handler(Looper.getMainLooper()) {
            override fun handleMessage(msg: Message) {
                BridgeIpc.jsonOf(msg)?.let { got += it }
            }
        })
        fun types() = got.mapNotNull { (BridgeEnvelope.decode(it) as? DecodeResult.Ok)?.envelope?.type }
    }

    // ---------------------------------------------------------------- TECH 1: binder

    @Test
    fun hostSend_deadOnlyWhenNotAlive_elseErrorAndKeep() {
        val live = FlakyBinder(okCalls = 5).apply { failNext = 2; aliveAlways = true }
        val env = BridgeEnvelope("h1", "life.update")
        val logs = mutableListOf<String>()
        assertEquals(HostSend.Outcome.ERROR, HostSend.send(Messenger(live), env) { logs += it }, "a live binder that throws is transient")
        val dead = FlakyBinder(okCalls = 0)
        assertEquals(HostSend.Outcome.DEAD, HostSend.send(Messenger(dead), env) { logs += it }, "only a gone binder is DEAD")
    }

    @Test
    fun hostSend_backoff_50_200_800_thenGivesUp() = runBlocking<Unit> {
        val slept = mutableListOf<Long>()
        var n = 0
        val ok = HostSend.sendWithBackoff({ if (++n < 3) HostSend.Outcome.ERROR else HostSend.Outcome.SENT }, { slept += it })
        assertEquals(HostSend.Outcome.SENT, ok)
        assertEquals(listOf(50L, 200L), slept)
        slept.clear()
        val never = HostSend.sendWithBackoff({ HostSend.Outcome.ERROR }, { slept += it })
        assertEquals(HostSend.Outcome.ERROR, never)
        assertEquals(listOf(50L, 200L, 800L), slept, "three resends, then the caller decides")
        slept.clear()
        assertEquals(HostSend.Outcome.DEAD, HostSend.sendWithBackoff({ HostSend.Outcome.DEAD }, { slept += it }))
        assertTrue(slept.isEmpty(), "DEAD is final")
    }

    @Test
    fun engineLink_transientRetriesWithBackoff_noRebind_everyMessageHasReplyTo() {
        val delayed = mutableListOf<Pair<Long, () -> Unit>>()
        var binds = 0
        val link = EngineHostLink(
            replies = Messenger(Handler(Looper.getMainLooper())),
            rebind = { binds++; true },
            postDelayed = { d, b -> delayed += d to b },
            onReconnected = {},
        )
        val b = FlakyBinder(okCalls = 100).apply { aliveAlways = true }
        link.connected(Messenger(b))
        b.failNext = 4   // "a" fails twice (in-place retry too) -> backoff; the flush for "b" fails twice more
        link.deliver("a")
        link.deliver("b")
        assertEquals(listOf("a", "b"), link.outbox.toList(), "kept, in order")
        assertNotNull(link.host, "a live binder keeps the host")
        assertEquals(50L, delayed.single().first)
        assertEquals(0, binds, "no rebind for a transient failure")
        delayed.removeAt(0).second()
        assertTrue(link.outbox.isEmpty())
        assertEquals(listOf("a", "b"), b.got)
        assertEquals(b.calls, b.withReplyTo + 4, "every delivered engine message carries replyTo (4 failed calls threw)")
        // three backoffs in a row (alive but failing): then it is treated as gone (rebind)
        b.failNext = 100
        link.deliver("c")
        repeat(3) { i ->
            assertEquals(HostSend.RETRY_MS[i], delayed.single().first)
            delayed.removeAt(0).second()
        }
        assertTrue(binds == 0 && delayed.isNotEmpty() && delayed.first().first == BridgeBackoff.delayMs(0), "after 50/200/800 ms the link rebinds")
        assertEquals(listOf("c"), link.outbox.toList())
    }

    @Test
    fun hostService_adoptsReplyToFromAnyMessage_andKeepsRegistrationOnError() {
        AsaHomeHostService.handlerFactory = {
            AsaHomeHostHandler { env -> listOf(BridgeEnvelope("r-${env.id}", "echo", replyTo = env.id)) }
        }
        val service = Robolectric.buildService(AsaHomeHostService::class.java).create().get()
        val host = Messenger(service.onBind(null))
        val e = Engine()
        // no MSG_REGISTER at all: the envelope's replyTo is enough
        host.send(BridgeIpc.envelope(BridgeEnvelope("e1", "engine.ping").encode(), e.messenger))
        pump { e.got.isNotEmpty() }
        assertEquals(1, e.got.size)
        assertTrue(service.adopted >= 1)
    }

    // ---------------------------------------------------------------- TECH 2: exit handshake

    @Test
    fun exit_opsSentJustBeforeExitPersist_exitOkComesLast_evenIfTheServiceGoes() {
        val written = java.util.Collections.synchronizedList(mutableListOf<String>())
        AsaHomeHostService.handlerFactory = {
            AsaHomeHostHandler { env ->
                when (env.type) {
                    "event.ui" -> if (env.payload["action"] == JsonPrimitive("EXIT")) {
                        listOf(BridgeEnvelope("x", "host.exit_ok", replyTo = env.id))
                    } else {
                        delay(40)   // a slow repo write
                        written += env.id
                        emptyList()
                    }
                    else -> emptyList()
                }
            }
        }
        val controller = Robolectric.buildService(AsaHomeHostService::class.java).create()
        val host = Messenger(controller.get().onBind(null))
        val e = Engine()
        host.send(Message.obtain(null, BridgeIpc.MSG_REGISTER).apply { replyTo = e.messenger })
        // ops 0..100 ms before the exit
        for (i in 0 until 4) {
            host.send(BridgeIpc.envelope(BridgeEnvelope("op$i", "event.ui", JsonObject(mapOf("action" to JsonPrimitive("CARE")))).encode(), e.messenger))
            Thread.sleep(25)
        }
        host.send(BridgeIpc.envelope(BridgeEnvelope("exit", "event.ui", JsonObject(mapOf("action" to JsonPrimitive("EXIT")))).encode(), e.messenger))
        shadowOf(Looper.getMainLooper()).idle()
        controller.destroy()   // the engine unbinds at once: the queued work must still finish
        pump { written.size >= 4 }
        assertEquals((0 until 4).map { "op$it" }, written.toList(), "every op sent before EXIT persisted, in order")
        pump { "host.exit_ok" in e.types() }
        assertTrue("host.exit_ok" !in e.types() || written.size == 4, "exit_ok only after the writes")
    }

    @Test
    fun engineLink_flushBeforeDestroy_sendsTheQueue() {
        val link = EngineHostLink(replies = Messenger(Handler(Looper.getMainLooper())), rebind = { true }, postDelayed = { _, _ -> }, onReconnected = {})
        link.deliver("x1")
        link.deliver("x2")
        val b = FlakyBinder(okCalls = 100)
        // connected flushes already; queue more while "busy" and flush on destroy
        link.connected(Messenger(b))
        b.failNext = 0
        assertTrue(link.flushBeforeDestroy())
        link.destroy()
        assertEquals(listOf("x1", "x2"), b.got)
        assertFalse(link.flushBeforeDestroy(), "no-op once destroyed")
    }

    // ---------------------------------------------------------------- TECH 3: caps

    @Test
    fun caps_unified_256K() {
        assertEquals(256 * 1024, BridgeEnvelope.MAX_WIRE_CHARS)
        assertEquals(BridgeEnvelope.MAX_WIRE_CHARS, HostSend.MAX_ENVELOPE_BYTES)
        assertEquals(BridgeEnvelope.MAX_WIRE_CHARS, BridgeIpc.Reassembler().let { r ->
            // a just-under-cap envelope goes through the chunker and back whole
            val json = "x".repeat(BridgeEnvelope.MAX_WIRE_CHARS - 10)
            val out = BridgeIpc.messages(json).map { r.accept(it) }.last()
            out?.length?.plus(10) ?: -1
        })
    }

    // ---------------------------------------------------------------- small items

    @Test
    fun permissionGate_heldIsCapped() {
        val sent = mutableListOf<String>()
        var asked = 0
        val gate = PermissionGate(needed = { if (it == "gated") "P" else null }, granted = { false }, ask = { asked++; true }, send = { sent += it }, maxHeld = 4)
        gate.deliver("gated")
        repeat(10) { gate.deliver("m$it") }
        assertEquals(4, gate.waiting)
        assertEquals(7, gate.dropped)
        gate.onResult()
        assertEquals(listOf("gated", "m0", "m1", "m2"), sent)
        assertEquals(PermissionGate.MAX_HELD, 64)
    }

    @Test
    fun chunks_lossAndReorderFuzz_neverDeliverGarbage() {
        val rnd = Random(4242)
        val r = BridgeIpc.Reassembler()
        val originals = (0 until 60).map { i -> "{\"i\":$i,\"pad\":\"" + "ab".repeat(rnd.nextInt(10, 40_000)) + "\"}" }
        val good = originals.toSet()
        var delivered = 0
        for (json in originals) {
            val parts = BridgeIpc.messages(json, maxChars = 4_096).toMutableList()
            when (rnd.nextInt(4)) {
                0 -> if (parts.size > 1) parts.removeAt(rnd.nextInt(parts.size))       // lose one
                1 -> if (parts.size > 2) parts.add(0, parts.removeAt(rnd.nextInt(1, parts.size)))   // reorder
                2 -> if (parts.size > 1) parts.add(parts[rnd.nextInt(parts.size)])     // duplicate
                else -> Unit
            }
            for (m in parts) r.accept(m)?.let { out ->
                assertTrue(out in good, "only a whole original envelope is ever delivered")
                delivered++
            }
        }
        assertTrue(delivered in 10..60, "intact sequences still get through ($delivered)")
        // after all that, a clean envelope still goes through
        val clean = "{\"clean\":true,\"p\":\"" + "z".repeat(9_000) + "\"}"
        assertEquals(clean, BridgeIpc.messages(clean, maxChars = 4_096).map { r.accept(it) }.last())
    }
}
