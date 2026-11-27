package io.github.tavantuan24.asalife.asahome.engine

import android.app.Application
import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Binder
import android.os.DeadObjectException
import android.os.Handler
import android.os.IBinder
import android.os.IInterface
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.os.Parcel
import androidx.test.core.app.ApplicationProvider
import java.io.FileDescriptor
import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * Round E TECH: binder liveness retry, bind-before-unbind (two services, Robolectric), 64 KB
 * transactions with chunked scene.load and its limits, and a fuzz pass over BridgeEnvelope.decode
 * and the engine outbox.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
class EngineRoundETest {
    /** Throws DeadObjectException on the next [deadFirst] transacts while (optionally) still answering pings. */
    private class BlipBinder(var deadFirst: Int, var alive: Boolean = true) : IBinder {
        val got = mutableListOf<String>()
        var raw = 0
        var calls = 0
        val asm = BridgeIpc.Reassembler()
        override fun transact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
            calls++
            if (deadFirst > 0) { deadFirst--; throw DeadObjectException() }
            data.setDataPosition(0)
            data.enforceInterface("android.os.IMessenger")
            if (data.readInt() != 0) {
                val m = Message.CREATOR.createFromParcel(data)
                raw++
                if (m.what != BridgeIpc.MSG_REGISTER) asm.accept(m)?.let { got += it }
            }
            return true
        }
        override fun getInterfaceDescriptor(): String = "android.os.IMessenger"
        override fun pingBinder(): Boolean = alive
        override fun isBinderAlive(): Boolean = alive
        override fun queryLocalInterface(descriptor: String): IInterface? = null
        override fun dump(fd: FileDescriptor, args: Array<out String>?) = Unit
        override fun dumpAsync(fd: FileDescriptor, args: Array<out String>?) = Unit
        override fun linkToDeath(recipient: IBinder.DeathRecipient, flags: Int) = Unit
        override fun unlinkToDeath(recipient: IBinder.DeathRecipient, flags: Int): Boolean = true
    }

    private fun link(rebinds: MutableList<Int>, maxQueued: Int = EngineHostLink.MAX_QUEUED) = EngineHostLink(
        replies = Messenger(Handler(Looper.getMainLooper())),
        maxQueued = maxQueued,
        rebind = { rebinds += 1; true },
        postDelayed = { _, _ -> },
        onReconnected = {},
    )

    private fun env(id: String, type: String) = BridgeEnvelope(id = id, type = type, payload = JsonObject(emptyMap()))

    @Test
    fun deadObject_onLiveBinder_retriesOnce_noRebind_bothSides() {
        // engine side
        val rebinds = mutableListOf<Int>()
        val l = link(rebinds)
        val b = BlipBinder(deadFirst = 0)
        l.connected(Messenger(b))
        b.deadFirst = 1
        val a = """{"v":1,"id":"a","type":"engine.ready","payload":{}}"""
        l.deliver(a)
        assertEquals(listOf(a), b.got)
        assertEquals(1, l.liveRetries)
        assertTrue(rebinds.isEmpty() && l.host != null, "a live binder keeps the host, no rebind")
        // a binder that is really dead still goes the rebind way
        b.alive = false
        b.deadFirst = 1
        l.deliver("""{"v":1,"id":"b","type":"event.ui","payload":{}}""")
        assertNull(l.host)
        assertEquals(1, l.outbox.size, "kept for the resend")
        // host side
        val hb = BlipBinder(deadFirst = 1)
        val r0 = HostSend.liveRetries
        assertEquals(HostSend.Outcome.SENT, HostSend.send(Messenger(hb), env("h1", "host.hello")) {})
        assertEquals(r0 + 1, HostSend.liveRetries)
        assertEquals(1, hb.got.size)
        val dead = BlipBinder(deadFirst = 5, alive = false)
        assertEquals(HostSend.Outcome.DEAD, HostSend.send(Messenger(dead), env("h2", "host.hello")) {})
        assertEquals(1, dead.calls, "a dead binder is not retried")
    }

    @Test
    fun bindSwap_bindsNewBeforeUnbindingOld_refusedBindKeepsOld_staleGenIgnored() {
        val calls = mutableListOf<String>()
        var accept = true
        val swap = BindSwap(make = { g -> "c$g" }, bind = { c -> calls += "bind:$c"; accept }, unbind = { c -> calls += "unbind:$c" })
        assertTrue(swap.bindFirst())
        assertTrue(swap.rebind())
        assertEquals(listOf("bind:c1", "bind:c2", "unbind:c1"), calls)
        assertTrue(swap.isCurrent(2) && !swap.isCurrent(1))
        accept = false
        assertFalse(swap.rebind())
        assertEquals("c2", swap.current, "a refused bind keeps the working connection")
        assertEquals(listOf("bind:c1", "bind:c2", "unbind:c1", "bind:c3", "unbind:c3"), calls)
        swap.release()
        assertNull(swap.current)
        assertFalse(swap.isCurrent(2))
    }

    class SvcA : Service() { override fun onBind(intent: Intent?): IBinder = Binder() }
    class SvcB : Service() { override fun onBind(intent: Intent?): IBinder = Binder() }

    @Test
    fun twoServiceRebind_robolectric_newConnectionUpFirst_oldUnbound_noStaleCallbacks() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val sa = shadowOf(app)
        val binderA = Binder()
        val binderB = Binder()
        sa.setComponentNameAndServiceForBindService(ComponentName(app, SvcA::class.java), binderA)
        val connected = mutableListOf<Pair<Int, IBinder>>()
        val events = mutableListOf<String>()
        lateinit var swap: BindSwap<ServiceConnection>
        var target: Class<*> = SvcA::class.java
        fun conn(g: Int) = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
                if (swap.isCurrent(g) && service != null) connected += g to service
            }
            override fun onServiceDisconnected(name: ComponentName?) = Unit
        }
        swap = BindSwap(
            make = ::conn,
            bind = { c -> events += "bind"; app.bindService(Intent(app, target), c, Context.BIND_AUTO_CREATE) },
            unbind = { c -> events += "unbind"; app.unbindService(c) },
        )
        assertTrue(swap.bindFirst())
        shadowOf(Looper.getMainLooper()).idle()
        val first = swap.current!!
        target = SvcB::class.java          // the host service came back under another component
        sa.setComponentNameAndServiceForBindService(ComponentName(app, SvcB::class.java), binderB)
        assertTrue(swap.rebind())
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(listOf("bind", "bind", "unbind"), events)
        assertEquals(listOf(1 to (binderA as IBinder), 2 to (binderB as IBinder)), connected)
        assertTrue(sa.unboundServiceConnections.contains(first), "the old connection was unbound")
        assertFalse(sa.unboundServiceConnections.contains(swap.current!!), "the new one stays bound")
        assertTrue(sa.boundServiceConnections.contains(swap.current!!))
        assertEquals(1, swap.swaps)
    }

    @Test
    fun chunks_64kPerTransaction_sceneLoadJoins_limitsHold() {
        assertEquals(64 * 1024, BridgeIpc.MAX_TXN_BYTES)
        val big = BridgeEnvelope(id = "s", type = "scene.load", payload = JsonObject(mapOf("pad" to JsonPrimitive("é😀x".repeat(40_000)))))
        val json = big.encode()
        assertTrue(json.length in (BridgeIpc.MAX_TXN_CHARS * 3 + 1)..HostSend.MAX_ENVELOPE_BYTES, "${json.length}")
        val msgs = BridgeIpc.messages(json)
        assertTrue(msgs.size >= 4 && msgs.all { it.what == BridgeIpc.MSG_CHUNK })
        msgs.forEach { m ->
            val part = BridgeIpc.jsonOf(m)!!
            assertTrue(part.length <= BridgeIpc.MAX_TXN_CHARS, "each transaction <= 64 KB")
            assertFalse(Character.isHighSurrogate(part.last()), "never splits a surrogate pair")
        }
        // through the real Messenger path, host side
        val hb = BlipBinder(deadFirst = 0)
        assertEquals(HostSend.Outcome.SENT, HostSend.send(Messenger(hb), big) {})
        assertEquals(listOf(json), hb.got)
        assertEquals(msgs.size, hb.raw)
        // a small one stays one plain envelope
        assertEquals(listOf(BridgeIpc.MSG_ENVELOPE), BridgeIpc.messages("""{"a":1}""").map { it.what })
        // limit: over 200 K chars is refused before any transaction
        val tooBig = BridgeEnvelope(id = "x", type = "scene.load", payload = JsonObject(mapOf("p" to JsonPrimitive("y".repeat(HostSend.MAX_ENVELOPE_BYTES)))))
        val hb2 = BlipBinder(0)
        assertEquals(HostSend.Outcome.TOO_LARGE, HostSend.send(Messenger(hb2), tooBig) {})
        assertEquals(0, hb2.calls)
        // the reassembler drops out-of-order, oversized and interleaved streams
        val asm = BridgeIpc.Reassembler(maxChars = 100_000)
        assertNull(asm.accept(BridgeIpc.messages(json)[1]))
        for (m in BridgeIpc.messages(json)) assertNull(asm.accept(m))
        assertEquals(0, asm.joined)
        assertTrue(asm.dropped >= 1, "an envelope over the cap is dropped, not delivered")
        val asm2 = BridgeIpc.Reassembler()
        val a = BridgeIpc.messages(json)
        val b = BridgeIpc.messages(json)
        asm2.accept(a[0])
        var out: String? = null
        for (m in b) asm2.accept(m)?.let { out = it }
        assertEquals(json, out)
        assertEquals(1, asm2.joined)
        assertEquals(1, asm2.dropped)
        // engine side: a big message from the engine also goes in chunks
        val rebinds = mutableListOf<Int>()
        val l = link(rebinds)
        val eb = BlipBinder(0)
        l.connected(Messenger(eb))
        l.deliver(json)
        assertEquals(listOf(json), eb.got)
    }

    @Test
    fun fuzz_decode_neverThrows_outboxKeepsOrderUnderRandomFailures() {
        val rnd = Random(0xA5A)
        val alphabet = "{}[]\":,0123456789abcdefvtypeidpayload \\u00e9\n-."
        val seeds = listOf(
            """{"v":1,"id":"a","type":"engine.ready","payload":{}}""",
            """{"v":1,"id":"b","type":"event.ui","payload":{"action":"PET"}}""",
            """{"v":2,"id":"c","type":"x","payload":[]}""",
        )
        repeat(4000) { i ->
            val s = if (i % 2 == 0) {
                val base = StringBuilder(seeds[i % seeds.size])
                repeat(rnd.nextInt(1, 6)) {
                    when (rnd.nextInt(3)) {
                        0 -> if (base.isNotEmpty()) base.deleteCharAt(rnd.nextInt(base.length))
                        1 -> base.insert(rnd.nextInt(base.length + 1), alphabet[rnd.nextInt(alphabet.length)])
                        else -> if (base.isNotEmpty()) base.setCharAt(rnd.nextInt(base.length), alphabet[rnd.nextInt(alphabet.length)])
                    }
                }
                base.toString()
            } else {
                String(CharArray(rnd.nextInt(0, 80)) { alphabet[rnd.nextInt(alphabet.length)] })
            }
            val r = BridgeEnvelope.decode(s)   // must never throw
            if (r is DecodeResult.Ok) assertNotNull(r.envelope.type)
        }
        // outbox: random dead / alive failures never reorder, lose or duplicate
        val rebinds = mutableListOf<Int>()
        val l = link(rebinds, maxQueued = 512)
        val b = BlipBinder(0)
        l.connected(Messenger(b))
        val sent = mutableListOf<String>()
        repeat(300) { i ->
            val json = """{"v":1,"id":"m$i","type":"event.ui","payload":{}}"""
            sent += json
            if (rnd.nextInt(10) == 0) { b.deadFirst = rnd.nextInt(1, 3); b.alive = rnd.nextBoolean() }
            l.deliver(json)
            if (l.host == null) { b.deadFirst = 0; b.alive = true; l.connected(Messenger(b)) }
        }
        l.flush()
        assertEquals(sent, b.got, "every message once, in order")
        assertTrue(l.outbox.isEmpty())
    }
}
