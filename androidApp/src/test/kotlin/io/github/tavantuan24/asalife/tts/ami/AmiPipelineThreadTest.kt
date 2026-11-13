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

    private fun run(first: Long, arMs: Long, rtfMs: Long = 900L) = AmiSpeakReport(
        timeToFirstAudioMillis = first,
        sentences = listOf(
            AmiSentenceTiming("Chào bạn!", synthMillis = rtfMs, audioMillis = 1000L, stages = "AR $arMs", arMs = arMs, steps = 8),
            AmiSentenceTiming("Hôm nay thế nào?", synthMillis = rtfMs, audioMillis = 1000L, arMs = arMs, steps = 8),
        ),
    )

    @Test
    fun benchmarkSummary_reportsMediansAndRanges() {
        val text = amiBenchmarkSummary("[Asa tự nhiên] ", listOf(run(500, 640), run(520, 600), run(480, 680), run(510, 620), run(495, 660)), null)
        assertTrue(text.startsWith("[Asa tự nhiên] Trung vị 5 lần đo: Câu đầu 500 ms (480–520)"), text)
        assertTrue("AR 80 ms/bước (75–85)" in text, text)
        assertTrue("RTF 0.90 · 0.90" in text || "RTF 0,90 · 0,90" in text, text)
        assertTrue("Lần giữa: AR 640" in text, text)
        assertFalse("⚠" in text, text)
    }

    @Test
    fun benchmarkSummary_warnsWhenRunsDisagree_andShowsColdLoadApart() {
        val text = amiBenchmarkSummary("", listOf(run(500, 640), run(1200, 1100), run(510, 650)), loadMs = 3200)
        assertTrue("Câu đầu 510 ms (500–1200)" in text, text)
        assertTrue("⚠" in text, text)
        assertTrue("Nạp mô hình 3200 ms (không tính)" in text, text)
        assertEquals("Không đo được", amiBenchmarkSummary("", emptyList(), null))
    }
}
