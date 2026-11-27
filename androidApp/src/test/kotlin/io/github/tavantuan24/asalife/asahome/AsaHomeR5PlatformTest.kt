package io.github.tavantuan24.asalife.asahome

import io.github.tavantuan24.asalife.asahome.w3.NotifyFlip
import io.github.tavantuan24.asalife.asahome.w3.RefreshDebouncer
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.Test

/** Round E TECH: widget refresh debounce (~2 s) and invites resync only on a permission flip. */
class AsaHomeR5PlatformTest {
    @Test
    fun widgetRefresh_coalescesInsideTheWindow_thenFiresAgainLater() {
        val queued = mutableListOf<Pair<Long, () -> Unit>>()
        var fires = 0
        val d = RefreshDebouncer(schedule = { delay, b -> queued += delay to b }, fire = { fires++ })
        repeat(5) { d.request() }
        assertEquals(1, queued.size, "five changes in a burst schedule one redraw")
        assertEquals(RefreshDebouncer.WINDOW_MS, queued[0].first)
        assertEquals(2_000L, RefreshDebouncer.WINDOW_MS)
        assertEquals(4, d.coalesced)
        queued.removeAt(0).second()
        assertEquals(1, fires)
        d.request()
        assertEquals(1, queued.size, "after the redraw a new change schedules the next one")
        queued.removeAt(0).second()
        assertEquals(2, fires)
        // from many threads at once: still one pending redraw
        val q2 = java.util.concurrent.ConcurrentLinkedQueue<() -> Unit>()
        val d2 = RefreshDebouncer(schedule = { _, b -> q2 += b }, fire = {})
        val pool = Executors.newFixedThreadPool(8)
        val latch = CountDownLatch(200)
        repeat(200) { pool.execute { d2.request(); latch.countDown() } }
        latch.await()
        pool.shutdown()
        assertEquals(1, q2.size)
        assertEquals(199, d2.coalesced)
    }

    @Test
    fun invitesResync_onlyWhenPermissionFlipsToAllowed() {
        val f = NotifyFlip()
        assertFalse(f.update(true), "first read: no resync")
        assertFalse(f.update(true), "still allowed: no resync per snapshot")
        assertFalse(f.update(false))
        assertFalse(f.update(false))
        assertTrue(f.update(true), "denied -> allowed: resync once")
        assertFalse(f.update(true))
        assertEquals(1, f.resyncs)
    }
}
