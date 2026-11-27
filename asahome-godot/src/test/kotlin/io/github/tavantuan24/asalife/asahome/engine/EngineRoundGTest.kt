package io.github.tavantuan24.asalife.asahome.engine

import android.os.Looper
import android.os.Messenger
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.isActive
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode

/** Round G TECH (7.3): launchOnHost on a service scope cancelled in onDestroy; undelivered replies reported. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
@LooperMode(LooperMode.Mode.PAUSED)
class EngineRoundGTest {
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

    @Test
    fun launchOnHost_jobsDieWithTheService_noLoopsAccumulate() {
        val base = AsaHomeHostService.liveHostJobs.get()
        val jobs = mutableListOf<Job>()
        repeat(3) { round ->
            val controller = Robolectric.buildService(AsaHomeHostService::class.java).create()
            val service = controller.get()
            // what AsaHomeEngineEntry starts: the outfit watch (an endless loop) and the invites read
            jobs += service.launchOnHost { awaitCancellation() }
            jobs += service.launchOnHost { while (true) kotlinx.coroutines.delay(1_000) }
            shadowOf(Looper.getMainLooper()).idle()
            assertEquals(2, service.hostJobs, "round $round: two live jobs while the room is open")
            controller.destroy()
            shadowOf(Looper.getMainLooper()).idle()
            assertEquals(0, service.hostJobs, "round $round: nothing left after onDestroy")
        }
        pump { AsaHomeHostService.liveHostJobs.get() == base }
        assertEquals(base, AsaHomeHostService.liveHostJobs.get(), "no live launchOnHost jobs after 3 open/close")
        assertTrue(jobs.all { it.isCancelled && it.isCompleted })
        assertTrue(AsaHomeHostService.appScope.isActive, "the app scope (engine messages) is never cancelled")
    }

    @Test
    fun replyNotSent_isReportedAsUndelivered() {
        val undelivered = mutableListOf<String>()
        AsaHomeHostService.handlerFactory = {
            object : AsaHomeHostHandler {
                override suspend fun onEngineMessage(envelope: BridgeEnvelope) = listOf(BridgeEnvelope("u-${envelope.id}", "life.update", replyTo = envelope.id))
                override fun onUndelivered(envelope: BridgeEnvelope) { undelivered += envelope.type }
            }
        }
        val service = Robolectric.buildService(AsaHomeHostService::class.java).create().get()
        val host = Messenger(service.onBind(null))
        // no replyTo anywhere: the host has no engine to send to, so the reply is not SENT
        host.send(BridgeIpc.envelope(BridgeEnvelope("e1", "event.ui").encode(), null))
        pump { undelivered.isNotEmpty() }
        assertEquals(listOf("life.update"), undelivered)
    }
}
