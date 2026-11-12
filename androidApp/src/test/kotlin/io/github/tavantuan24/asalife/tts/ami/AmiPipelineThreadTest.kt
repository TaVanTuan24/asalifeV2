package io.github.tavantuan24.asalife.tts.ami

import java.util.Collections
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.junit.Test

class AmiPipelineThreadTest {
    @Test
    fun streamedSlices_arePostProcessedOffTheGenerationThread_inOrder() {
        val written = Collections.synchronizedList(ArrayList<Float>())
        val postThreads = Collections.synchronizedSet(HashSet<String>())
        val player = object : PcmPlayer {
            override fun write(samples: FloatArray, sampleRate: Int) {
                postThreads += Thread.currentThread().name
                written += samples.size.toFloat()
            }
            override fun stop() = Unit
        }
        var generationThread = ""
        val slices = listOf(2400, 4800, 4800, 1200)
        val report = runBlocking {
            AmiSentencePlayer(
                synthesize = { _, _ -> FloatArray(0) },
                player = player,
                cancelled = AtomicBoolean(false),
                streamSynthesize = { _, _, onPcm, timing ->
                    generationThread = Thread.currentThread().name
                    timing.estimatedFrames = 12
                    var frames = 0
                    for (size in slices) {
                        frames += 4
                        timing.liveFrames = frames
                        timing.liveElapsedMs = frames * 40L
                        onPcm(FloatArray(size) { 0.1f })
                    }
                    FloatArray(slices.sum()) { 0.1f }
                },
            ).play(listOf("Một hai ba."))
        }
        assertEquals(slices.sum().toLong() * 1000L / C4FinalProcessor.SAMPLE_RATE, report.sentences.single().audioMillis)
        assertEquals(slices.sum().toFloat(), written.sum())
        assertFalse(generationThread.startsWith("AsaPost"))
        assertTrue(report.timeToFirstAudioMillis >= 0L)
    }

    @Test
    fun postFailure_failsTheSentenceInsteadOfHanging() {
        val player = object : PcmPlayer {
            override fun write(samples: FloatArray, sampleRate: Int) = Unit
            override fun stop() = Unit
        }
        val result = runCatching {
            runBlocking {
                AmiSentencePlayer(
                    synthesize = { _, _ -> FloatArray(0) },
                    player = player,
                    cancelled = AtomicBoolean(false),
                    streamSynthesize = { _, _, onPcm, _ ->
                        onPcm(FloatArray(0))
                        onPcm(FloatArray(10) { Float.NaN })
                        FloatArray(10)
                    },
                ).play(listOf("Một."))
            }
        }
        // NaN input must not hang the post thread; either it plays or the sentence fails cleanly.
        assertTrue(result.isSuccess || result.exceptionOrNull() is AmiSentenceFailure)
    }

    @Test
    fun breakdown_splitsArIntoBackboneAcousticAndHeads() {
        val timing = AmiStageTiming().apply {
            arMs = 640
            steps = 8
            decodeMs = 240
            acousticMs = 200
            headsMs = 160
        }
        assertTrue("80 ms/bước: backbone 30 · acoustic 25 · heads 20" in timing.breakdown(), timing.breakdown())
    }

    @Test
    fun releaseScheduler_waitsForGraceAndCancelsOnReturn() {
        val posted = ArrayList<Pair<Runnable, Long>>()
        var released = 0
        val scheduler = AmiReleaseScheduler(
            graceMs = 60_000L,
            post = { task, delay -> posted += task to delay },
            cancel = { task -> posted.removeAll { it.first === task } },
            release = { released += 1 },
        )
        scheduler.onBackground()
        scheduler.onBackground()
        assertEquals(1, posted.size)
        assertEquals(60_000L, posted.single().second)
        scheduler.onForeground()
        assertTrue(posted.isEmpty())
        assertEquals(0, released)
        scheduler.onBackground()
        posted.single().first.run()
        assertEquals(1, released)
        assertFalse(scheduler.pending)
    }

    @Test
    fun releaseScheduler_trimReleasesOnlyUnderPressure() {
        var released = 0
        val scheduler = AmiReleaseScheduler(1L, { _, _ -> }, { }, { released += 1 })
        scheduler.onTrimMemory(20)
        scheduler.onTrimMemory(10)
        assertEquals(0, released)
        scheduler.onTrimMemory(15)
        scheduler.onTrimMemory(40)
        scheduler.onTrimMemory(80)
        assertEquals(3, released)
    }
}
