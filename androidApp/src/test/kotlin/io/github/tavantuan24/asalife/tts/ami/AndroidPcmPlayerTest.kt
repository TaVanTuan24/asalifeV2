package io.github.tavantuan24.asalife.tts.ami

import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertTrue
import org.junit.Test

class AndroidPcmPlayerTest {
    @Test
    fun stop_interruptsBlockedWrite() {
        val track = blockingTrack(partial = true)
        val player = AndroidPcmPlayer { track }
        val writer = Thread { player.write(FloatArray(4) { 0.25f }, 24_000) }
        writer.start()
        assertTrue(track.entered.await(3, TimeUnit.SECONDS))
        val stopper = Thread { player.stop() }
        stopper.start()
        try {
            stopper.join(3_000)
            assertTrue(!stopper.isAlive, "stop waited for the blocked write")
            assertEquals(listOf("play", "write", "pause", "flush"), track.eventsCopy())
            assertEquals(1, track.writeCalls.get())
            assertEquals(0, track.releases.get())
        } finally {
            track.allowFinish.countDown()
        }
        writer.join(3_000)
        assertTrue(!writer.isAlive)
        assertEquals(1, track.writeCalls.get())
        assertEquals(1, track.releases.get())
    }

    @Test
    fun stop_doesNotReleaseTrackUntilWriterExits() {
        val track = blockingTrack()
        val player = AndroidPcmPlayer { track }
        val writer = Thread { player.write(FloatArray(4) { 0.25f }, 24_000) }
        writer.start()
        assertTrue(track.entered.await(3, TimeUnit.SECONDS))
        val stopper = Thread {
            player.stop()
            player.stop()
        }
        stopper.start()
        try {
            stopper.join(3_000)
            assertTrue(!stopper.isAlive)
            assertEquals(0, track.releases.get())
            assertEquals(1, track.pauses.get())
            assertEquals(1, track.flushes.get())
            assertTrue(writer.isAlive)
        } finally {
            track.allowFinish.countDown()
        }
        writer.join(3_000)
        assertTrue(!writer.isAlive)
        assertEquals(1, track.releases.get())
        player.stop()
        assertEquals(1, track.releases.get())
    }

    @Test
    fun newPlayback_afterStop_usesFreshTrack() {
        val tracks = Collections.synchronizedList(ArrayList<FakeOutput>())
        val firstReady = CountDownLatch(1)
        val player = AndroidPcmPlayer {
            val track = if (tracks.isEmpty()) blockingTrack() else openTrack()
            tracks.add(track)
            firstReady.countDown()
            track
        }
        val writer = Thread { player.write(FloatArray(2) { 0.25f }, 24_000) }
        writer.start()
        assertTrue(firstReady.await(3, TimeUnit.SECONDS))
        val first = tracks[0]
        assertTrue(first.entered.await(3, TimeUnit.SECONDS))
        val stopper = Thread { player.stop() }
        stopper.start()
        try {
            stopper.join(3_000)
            assertTrue(!stopper.isAlive)
            assertEquals(0, first.releases.get())
            val replay = Thread { player.write(FloatArray(2) { 0.5f }, 24_000) }
            replay.start()
            replay.join(3_000)
            assertTrue(!replay.isAlive)
            assertEquals(2, tracks.size)
            val second = tracks[1]
            assertNotSame(first, second)
            assertEquals(1, second.writeCalls.get())
            assertEquals(1, first.writeCalls.get())
            assertEquals(0.5f, second.lastSample)
            assertEquals(0, second.releases.get())
            assertEquals(0, first.releases.get())
        } finally {
            first.allowFinish.countDown()
        }
        writer.join(3_000)
        assertTrue(!writer.isAlive)
        assertEquals(1, first.releases.get())
        assertEquals(0, tracks[1].releases.get())
        player.stop()
        assertEquals(1, tracks[1].releases.get())
    }

    private class FakeOutput(
        private val pauseSeen: CountDownLatch,
        val allowFinish: CountDownLatch,
        private val partial: Boolean,
    ) : PcmOutput {
        val entered = CountDownLatch(1)
        private val events = Collections.synchronizedList(ArrayList<String>())
        val writeCalls = AtomicInteger()
        val pauses = AtomicInteger()
        val flushes = AtomicInteger()
        val releases = AtomicInteger()
        @Volatile var lastSample = 0f

        fun eventsCopy(): List<String> = events.toList()

        override fun write(pcm: ShortArray, offset: Int, size: Int): Int {
            writeCalls.incrementAndGet()
            events.add("write")
            lastSample = pcm[offset] / 32768f
            entered.countDown()
            if (!pauseSeen.await(3, TimeUnit.SECONDS)) error("pause did not interrupt the write")
            if (!allowFinish.await(3, TimeUnit.SECONDS)) error("writer was left blocked")
            if (releases.get() != 0) error("write after release")
            return if (partial && size > 1) size / 2 else size
        }

        override fun play() {
            events.add("play")
        }

        override fun pause() {
            events.add("pause")
            pauses.incrementAndGet()
            pauseSeen.countDown()
        }

        override fun flush() {
            events.add("flush")
            flushes.incrementAndGet()
        }

        override fun release() {
            events.add("release")
            releases.incrementAndGet()
        }

        override fun playState(): Int = 3
    }

    private fun blockingTrack(partial: Boolean = false): FakeOutput = FakeOutput(CountDownLatch(1), CountDownLatch(1), partial)

    private fun openTrack(): FakeOutput = FakeOutput(CountDownLatch(0), CountDownLatch(0), partial = false)
}
