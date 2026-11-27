package io.github.tavantuan24.asalife.asahome.engine

import android.os.Handler
import android.os.Looper
import android.os.Message
import android.os.Messenger
import kotlin.test.assertEquals
import kotlin.test.assertTrue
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

/** Review round 2 (t283u): host service register / reply / reconnect, handler off the main thread. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
@LooperMode(LooperMode.Mode.PAUSED)
class AsaHomeHostServiceTest {
    @After
    fun tearDown() {
        AsaHomeHostService.handlerFactory = null
    }

    private class Engine {
        val got = mutableListOf<String>()
        val messenger = Messenger(object : Handler(Looper.getMainLooper()) {
            override fun handleMessage(msg: Message) {
                BridgeIpc.jsonOf(msg)?.let { got += it }
            }
        })
    }

    private fun pump(until: () -> Boolean) {
        val end = System.currentTimeMillis() + 5_000
        while (!until() && System.currentTimeMillis() < end) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun register_reply_inOrder_offMainThread_thenReconnect() {
        val threads = mutableListOf<Boolean>()
        AsaHomeHostService.handlerFactory = {
            AsaHomeHostHandler { env ->
                threads += Looper.myLooper() == Looper.getMainLooper()
                listOf(BridgeEnvelope("r-${env.id}", "echo", JsonObject(mapOf("n" to JsonPrimitive(env.id))), replyTo = env.id))
            }
        }
        val controller = Robolectric.buildService(AsaHomeHostService::class.java).create()
        val service = controller.get()
        val host = Messenger(service.onBind(null))
        val first = Engine()
        host.send(Message.obtain(null, BridgeIpc.MSG_REGISTER).apply { replyTo = first.messenger })
        for (i in 1..5) host.send(BridgeIpc.envelope(BridgeEnvelope("e$i", "engine.ping").encode()))
        pump { first.got.size >= 5 }
        assertEquals((1..5).map { "r-e$it" }, first.got.map { BridgeEnvelope.decode(it).let { d -> (d as DecodeResult.Ok).envelope.id } }, "replies keep arrival order")
        assertTrue(threads.none { it }, "store I/O never runs on the main thread")

        // The engine process restarted: a new messenger registers and gets the next replies.
        val second = Engine()
        host.send(Message.obtain(null, BridgeIpc.MSG_REGISTER).apply { replyTo = second.messenger })
        host.send(BridgeIpc.envelope(BridgeEnvelope("e6", "engine.ping").encode()))
        pump { second.got.isNotEmpty() }
        assertEquals(1, second.got.size)
        assertEquals(5, first.got.size)
        assertTrue(service.pushToEngine(BridgeEnvelope("p1", "asa.command")))
        pump { second.got.size >= 2 }
        assertEquals(2, second.got.size)

        // Garbage never reaches the handler.
        val before = threads.size
        host.send(BridgeIpc.envelope("{not json"))
        pump { false }
        assertEquals(before, threads.size)
        controller.destroy()
    }

    @Test
    fun noHandler_engineGetsNothing_noCrash() {
        val controller = Robolectric.buildService(AsaHomeHostService::class.java).create()
        val host = Messenger(controller.get().onBind(null))
        val e = Engine()
        host.send(Message.obtain(null, BridgeIpc.MSG_REGISTER).apply { replyTo = e.messenger })
        host.send(BridgeIpc.envelope(BridgeEnvelope("e1", "engine.ready").encode()))
        pump { false }
        assertTrue(e.got.isEmpty())
        controller.destroy()
    }

    @Test
    fun outbox_requeueFront_keepsOrder_andCap() {
        val q = ArrayDeque(listOf("b", "c"))
        BridgeOutbox.requeueFront(q, "a", 3)
        assertEquals(listOf("a", "b", "c"), q.toList())
        BridgeOutbox.requeueFront(q, "z", 3)
        assertEquals(listOf("z", "a", "b"), q.toList(), "full: the failed message still goes first, newest gives way")
    }

    @Test
    fun rebindBackoff_grows_andCaps() {
        assertEquals(listOf(500L, 1_000L, 2_000L, 4_000L), (0..3).map { BridgeBackoff.delayMs(it) })
        assertEquals(BridgeBackoff.MAX_MS, BridgeBackoff.delayMs(10))
        assertEquals(BridgeBackoff.MAX_MS, BridgeBackoff.delayMs(1000))
    }
}
