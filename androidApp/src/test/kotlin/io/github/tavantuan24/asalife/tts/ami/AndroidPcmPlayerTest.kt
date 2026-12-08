package io.github.tavantuan24.asalife.tts.ami

import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.ExecutionException
import java.util.concurrent.FutureTask
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertTrue
import org.junit.Test

class AndroidPcmPlayerTest {
    @Test
    fun mouthLevel_followsTheAudioAtThePlaybackHead() {
        val track = HeadTrack()
        val player = AndroidPcmPlayer { track }
        assertEquals(null, player.mouthLevel())
        // 24 kHz: 480 frames per 20 ms window. Silence, then speech, then silence again.
        val audio = FloatArray(480 * 3) { index -> if (index in 480 until 960) 0.3f else 0f }
        player.write(audio, 24_000)
        track.head = 100
        assertEquals(0f, player.mouthLevel())
        track.head = 700
        assertEquals(1f, player.mouthLevel())
        track.head = 1_200
        assertEquals(0f, player.mouthLevel())
        // Past what was written the mouth closes.
        track.head = 480 * 3
        assertEquals(null, player.mouthLevel())
        track.head = 700
        player.stop()
        assertEquals(null, player.mouthLevel())
    }

    @Test
    fun mouthLevel_continuesAcrossWrites() {
        val track = HeadTrack()
        val player = AndroidPcmPlayer { track }
        player.write(FloatArray(480), 24_000)
        player.write(FloatArray(700) { 0.3f }, 24_000)
        track.head = 600
        assertEquals(1f, player.mouthLevel())
        track.head = 100
        assertEquals(0f, player.mouthLevel())
    }

    private class HeadTrack : PcmOutput {
        @Volatile var head = 0L
        override fun write(pcm: ShortArray, offset: Int, size: Int): Int = size
        override fun play() = Unit
        override fun pause() = Unit
        override fun flush() = Unit
        override fun release() = Unit
        override fun playState(): Int = 3
        override fun playbackFrames(): Long = head
    }

    @Test
    fun stop_interruptsBlockedWrite() {
        val track = blockingTrack(partial = true)
        val player = AndroidPcmPlayer { track }
        val writer = worker { player.write(FloatArray(4) { 0.25f }, 24_000) }
        assertTrue(track.entered.await(3, TimeUnit.SECONDS))
        val stopper = worker { player.stop() }
        try {
            stopper.await()
            assertEquals(listOf("play", "write", "pause", "flush"), track.eventsCopy())
            assertEquals(1, track.writeCalls.get())
            assertEquals(0, track.releases.get())
        } finally {
            track.allowFinish.countDown()
        }
        writer.await()
        assertEquals(1, track.writeCalls.get())
        assertEquals(1, track.releases.get())
    }

    @Test
    fun stop_doesNotReleaseTrackUntilWriterExits() {
        val track = blockingTrack()
        val player = AndroidPcmPlayer { track }
        val writer = worker { player.write(FloatArray(4) { 0.25f }, 24_000) }
        assertTrue(track.entered.await(3, TimeUnit.SECONDS))
        val stopper = worker {
            player.stop()
            player.stop()
        }
        try {
            stopper.await()
            assertEquals(0, track.releases.get())
            assertEquals(1, track.pauses.get())
            assertEquals(1, track.flushes.get())
            assertTrue(!writer.isDone)
        } finally {
            track.allowFinish.countDown()
        }
        writer.await()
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
        val writer = worker { player.write(FloatArray(2) { 0.25f }, 24_000) }
        assertTrue(firstReady.await(3, TimeUnit.SECONDS))
        val first = tracks[0]
        assertTrue(first.entered.await(3, TimeUnit.SECONDS))
        val stopper = worker { player.stop() }
        try {
            stopper.await()
            assertEquals(0, first.releases.get())
            val replay = worker { player.write(FloatArray(2) { 0.5f }, 24_000) }
            replay.await()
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
        writer.await()
        assertEquals(1, first.releases.get())
        assertEquals(0, tracks[1].releases.get())
        player.stop()
        assertEquals(1, tracks[1].releases.get())
    }

    @Test
    fun stop_beforeAdmit_rejectsStaleGeneration() {
        val creates = AtomicInteger()
        val tracks = Collections.synchronizedList(ArrayList<FakeOutput>())
        val player = AndroidPcmPlayer {
            creates.incrementAndGet()
            openTrack().also { tracks.add(it) }
        }
        val stale = player.generation()
        player.stop()
        player.write(FloatArray(4) { 0.25f }, 24_000, stale)
        assertEquals(0, creates.get())

        player.write(FloatArray(2) { 0.5f }, 24_000)
        assertEquals(1, creates.get())
        val live = tracks.single()
        assertEquals(1, live.writeCalls.get())
        assertEquals(0.5f, live.lastSample)
        player.write(FloatArray(2) { 0.25f }, 16_000, stale)
        assertEquals(1, creates.get())
        assertEquals(1, live.writeCalls.get())
        assertEquals(0, live.releases.get())
        player.stop()
        assertEquals(1, live.releases.get())
    }

    @Test
    fun stop_duringCreate_releasesOnceAndDoesNotWrite() {
        val entered = CountDownLatch(1)
        val allowCreate = CountDownLatch(1)
        val track = openTrack()
        val player = AndroidPcmPlayer {
            entered.countDown()
            if (!allowCreate.await(3, TimeUnit.SECONDS)) error("create left blocked")
            track
        }
        val writer = worker { player.write(FloatArray(2) { 0.25f }, 24_000) }
        try {
            assertTrue(entered.await(3, TimeUnit.SECONDS))
            worker {
                player.stop()
                player.stop()
            }.await()
            assertEquals(0, track.writeCalls.get())
            assertEquals(0, track.releases.get())
        } finally {
            allowCreate.countDown()
        }
        writer.await()
        assertEquals(0, track.writeCalls.get())
        assertEquals(listOf("play", "release"), track.eventsCopy())
        player.stop()
        assertEquals(1, track.releases.get())
    }

    @Test
    fun rateChange_releasesRetiredTrackOnce() {
        val tracks = Collections.synchronizedList(ArrayList<FakeOutput>())
        val first = blockingTrack()
        val player = AndroidPcmPlayer {
            val track = if (tracks.isEmpty()) first else openTrack()
            tracks.add(track)
            track
        }
        val writer = worker { player.write(FloatArray(4) { 0.25f }, 24_000) }
        assertTrue(first.entered.await(3, TimeUnit.SECONDS))
        val replacer = worker { player.write(FloatArray(2) { 0.5f }, 16_000) }
        try {
            replacer.await()
            assertEquals(2, tracks.size)
            val second = tracks[1]
            assertEquals(0, first.releases.get())
            assertEquals(1, first.pauses.get())
            assertEquals(1, first.flushes.get())
            assertEquals(1, second.writeCalls.get())
            assertEquals(0.5f, second.lastSample)
            assertEquals(0, second.releases.get())
            assertEquals(1, first.writeCalls.get())
        } finally {
            first.allowFinish.countDown()
        }
        writer.await()
        assertEquals(1, first.releases.get())
        assertEquals(0, tracks[1].releases.get())
        player.stop()
        assertEquals(1, tracks[1].releases.get())
    }

    @Test
    fun concurrentWrites_oneWriterAtATime_andStopReturnsBeforeDrain() {
        val track = blockingTrack()
        val admitted = CountDownLatch(1)
        track.onPlayState = { admitted.countDown() }
        val player = AndroidPcmPlayer { track }
        val first = worker { player.write(FloatArray(4) { 0.25f }, 24_000) }
        assertTrue(track.entered.await(3, TimeUnit.SECONDS))
        val secondTask = FutureTask<Unit> { player.write(FloatArray(4) { 0.5f }, 24_000) }
        val secondThread = Thread(secondTask, "pcm-second")
        secondThread.start()
        assertTrue(admitted.await(3, TimeUnit.SECONDS), "second writer did not join the output")
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3)
        while (secondThread.state != Thread.State.BLOCKED) {
            if (System.nanoTime() > deadline) error("second writer did not wait for the output")
            Thread.onSpinWait()
        }
        val stopper = worker { player.stop() }
        try {
            stopper.await()
            assertEquals(Thread.State.BLOCKED, secondThread.state)
            assertTrue(!first.isDone)
            assertEquals(1, track.inside.get())
            assertEquals(1, track.maxInside.get())
            assertEquals(1, track.writeCalls.get())
            assertEquals(0.25f, track.lastSample)
            assertEquals(0, track.releases.get())
        } finally {
            track.allowFinish.countDown()
        }
        first.await()
        secondTask.await()
        assertEquals(1, track.writeCalls.get())
        assertEquals(1, track.maxInside.get())
        assertEquals(0, track.inside.get())
        assertEquals(0.25f, track.lastSample)
        assertEquals(1, track.releases.get())
    }

    private fun worker(body: () -> Unit): FutureTask<Unit> {
        val task = FutureTask<Unit> { body() }
        Thread(task).start()
        return task
    }

    private fun FutureTask<Unit>.await() {
        try {
            get(3, TimeUnit.SECONDS)
        } catch (wrapped: ExecutionException) {
            throw wrapped.cause ?: wrapped
        }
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
        val inside = AtomicInteger()
        val maxInside = AtomicInteger()
        var onPlayState: () -> Unit = {}
        @Volatile var lastSample = 0f

        fun eventsCopy(): List<String> = events.toList()

        override fun write(pcm: ShortArray, offset: Int, size: Int): Int {
            val now = inside.incrementAndGet()
            maxInside.updateAndGet { current -> maxOf(current, now) }
            try {
                writeCalls.incrementAndGet()
                events.add("write")
                lastSample = pcm[offset] / 32768f
                entered.countDown()
                if (!pauseSeen.await(3, TimeUnit.SECONDS)) error("pause did not interrupt the write")
                if (!allowFinish.await(3, TimeUnit.SECONDS)) error("writer was left blocked")
                if (releases.get() != 0) error("write after release")
                return if (partial && size > 1) size / 2 else size
            } finally {
                inside.decrementAndGet()
            }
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

        override fun playState(): Int {
            onPlayState()
            return 3
        }
    }

    private fun blockingTrack(partial: Boolean = false): FakeOutput = FakeOutput(CountDownLatch(1), CountDownLatch(1), partial)

    private fun openTrack(): FakeOutput = FakeOutput(CountDownLatch(0), CountDownLatch(0), partial = false)
}
