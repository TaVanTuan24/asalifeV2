package io.github.tavantuan24.asalife.tts.ami

import io.github.tavantuan24.asalife.feature.settings.AmiVoiceChoice
import io.github.tavantuan24.asalife.platform.SpeechEngine
import io.github.tavantuan24.asalife.platform.SpeechResult
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.ExecutionException
import java.util.concurrent.FutureTask
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Test

class SelectingSpeechEngineTest {
    @Test
    fun missingPack_usesTheSystemVoice() {
        val system = RecordingSpeech()
        val engine = engine(system, packReady = false) { error("should not run") }
        val result = runBlocking { engine.speak("Xin chào") }
        assertEquals(SpeechResult.Success, result)
        assertEquals(listOf("Xin chào"), system.spoken)
    }

    @Test
    fun engineError_fallsBackForThatUtterance() {
        val system = RecordingSpeech()
        val engine = engine(system, packReady = true) { error("onnx") }
        val result = runBlocking { engine.speak("Xin chào. Hôm nay thế nào?") }
        assertEquals(SpeechResult.Success, result)
        assertEquals(listOf("Xin chào. Hôm nay thế nào?"), system.spoken)
    }

    @Test
    fun verifiedAmi_playsOnDeviceAudio() {
        val system = RecordingSpeech()
        val player = RecordingPlayer()
        val engine = SelectingSpeechEngine(
            system = system,
            player = player,
            voice = { AmiVoiceChoice.AMI },
            packReady = { true },
            synthesize = { _, _ -> FloatArray(48) { 0.05f } },
        )
        val result = runBlocking { engine.speak("Xin chào") }
        assertEquals(SpeechResult.Success, result)
        assertTrue(system.spoken.isEmpty())
        assertEquals(1, player.writes)
    }

    @Test
    fun pipeline_playsTheFirstSentenceWhileTheNextIsSynthesized() {
        val order = Collections.synchronizedList(mutableListOf<String>())
        val playing = CountDownLatch(1)
        val release = CountDownLatch(1)
        val player = object : PcmPlayer {
            override fun write(samples: FloatArray, sampleRate: Int) {
                order += "play"
                playing.countDown()
                release.await(3, TimeUnit.SECONDS)
            }

            override fun stop() {
                release.countDown()
            }
        }
        val engine = SelectingSpeechEngine(
            system = RecordingSpeech(),
            player = player,
            voice = { AmiVoiceChoice.AMI },
            packReady = { true },
            synthesize = { text, _ ->
                if (text.startsWith("Hai")) assertTrue(playing.await(3, TimeUnit.SECONDS))
                order += text
                FloatArray(32) { 0.05f }
            },
        )
        runBlocking {
            val job = launch(Dispatchers.Default) {
                engine.speak("Một. Hai.")
            }
            assertTrue(playing.await(3, TimeUnit.SECONDS))
            release.countDown()
            job.join()
        }
        assertTrue(order.indexOf("play") < order.indexOf("Hai."))
        assertTrue(order.contains("Một."))
    }

    @Test
    fun stop_cancelsSentencesThatHaveNotStarted() {
        var synthesized = 0
        lateinit var engine: SelectingSpeechEngine
        val player = object : PcmPlayer {
            override fun write(samples: FloatArray, sampleRate: Int) = Unit
            override fun stop() = Unit
        }
        engine = SelectingSpeechEngine(
            system = RecordingSpeech(),
            player = player,
            voice = { AmiVoiceChoice.AMI },
            packReady = { true },
            synthesize = { _, cancelled ->
                synthesized += 1
                if (synthesized == 1) engine.stop()
                if (cancelled()) FloatArray(0) else FloatArray(16) { 0.05f }
            },
        )
        val result = runBlocking { engine.speak("Một. Hai. Ba. Bốn.") }
        assertEquals(SpeechResult.Success, result)
        assertEquals(1, synthesized)
    }

    @Test
    fun sentencesPlayInOrder() {
        val synthesized = mutableListOf<String>()
        var writes = 0
        val engine = SelectingSpeechEngine(
            system = RecordingSpeech(),
            player = object : PcmPlayer {
                override fun write(samples: FloatArray, sampleRate: Int) {
                    writes += 1
                }

                override fun stop() = Unit
            },
            voice = { AmiVoiceChoice.AMI },
            packReady = { true },
            synthesize = { text, _ ->
                synthesized += text
                FloatArray(24) { 0.05f }
            },
        )
        val result = runBlocking { engine.speak("Một. Hai. Ba.") }
        assertEquals(SpeechResult.Success, result)
        assertEquals(listOf("Một.", "Hai.", "Ba."), synthesized)
        assertEquals(3, writes)
    }

    @Test
    fun streamSynthesize_playsTheFirstSliceBeforeTheRestFinishes() {
        val order = Collections.synchronizedList(mutableListOf<String>())
        val playing = CountDownLatch(1)
        val release = CountDownLatch(1)
        val player = object : PcmPlayer {
            override fun write(samples: FloatArray, sampleRate: Int) {
                order += "play"
                playing.countDown()
                release.await(3, TimeUnit.SECONDS)
            }

            override fun stop() {
                release.countDown()
            }
        }
        val engine = SelectingSpeechEngine(
            system = RecordingSpeech(),
            player = player,
            voice = { AmiVoiceChoice.AMI },
            packReady = { true },
            synthesize = { _, _ -> FloatArray(24) { 0.05f } },
            streamSynthesize = { _, _, onPcm, timing ->
                timing.prefillMs = 12
                timing.arMs = 80
                timing.steps = 8
                timing.estimatedFrames = 8
                timing.liveFrames = 4
                timing.liveElapsedMs = 200
                onPcm(FloatArray(9_600) { index -> 0.2f * kotlin.math.sin(index * 0.08f) })
                assertTrue(playing.await(3, TimeUnit.SECONDS))
                order += "rest"
                onPcm(FloatArray(9_600) { index -> 0.2f * kotlin.math.sin(index * 0.08f) })
                FloatArray(19_200) { 0.05f }
            },
        )
        runBlocking {
            val job = launch(Dispatchers.Default) { engine.speak("Xin chào") }
            assertTrue(playing.await(3, TimeUnit.SECONDS))
            release.countDown()
            job.join()
        }
        assertTrue(order.indexOf("play") < order.indexOf("rest"))
    }

    @Test
    fun streamedSentences_doNotInsertSilenceBetweenThem() {
        val chunks = Collections.synchronizedList(mutableListOf<FloatArray>())
        val player = object : PcmPlayer {
            override fun write(samples: FloatArray, sampleRate: Int) {
                chunks += samples
            }

            override fun stop() = Unit
        }
        val engine = SelectingSpeechEngine(
            system = RecordingSpeech(),
            player = player,
            voice = { AmiVoiceChoice.AMI },
            packReady = { true },
            synthesize = { _, _ -> FloatArray(24) { 0.05f } },
            streamSynthesize = { _, _, onPcm, timing ->
                timing.prefillMs = 8
                timing.arMs = 40
                timing.steps = 4
                val pcm = FloatArray(4_800) { index -> 0.2f * kotlin.math.sin(index * 0.08f) }
                onPcm(pcm)
                pcm
            },
        )
        val result = runBlocking { engine.speak("Một. Hai.") }
        assertEquals(SpeechResult.Success, result)
        assertEquals(2, chunks.size)
        assertTrue(chunks.none { piece -> piece.isNotEmpty() && piece.all { sample -> sample == 0f } })
        assertTrue(chunks.all { it.size == 4_800 })
    }

    @Test
    fun slowGeneration_holdsSlicesUntilTheSentenceCanPlayWithoutGaps() {
        val chunks = Collections.synchronizedList(mutableListOf<FloatArray>())
        val player = object : PcmPlayer {
            override fun write(samples: FloatArray, sampleRate: Int) {
                chunks += samples
            }

            override fun stop() = Unit
        }
        val slice = FloatArray(15_360) { index -> 0.2f * kotlin.math.sin(index * 0.08f) }
        val engine = SelectingSpeechEngine(
            system = RecordingSpeech(),
            player = player,
            voice = { AmiVoiceChoice.AMI },
            packReady = { true },
            synthesize = { _, _ -> FloatArray(24) { 0.05f } },
            streamSynthesize = { _, _, onPcm, timing ->
                timing.estimatedFrames = 40
                for (k in 1..3) {
                    timing.liveFrames = 4 * k
                    timing.liveElapsedMs = 200L * 4 * k
                    onPcm(slice)
                }
                FloatArray(slice.size * 3)
            },
        )
        val result = runBlocking { engine.speak("Một câu khá dài.") }
        assertEquals(SpeechResult.Success, result)
        assertEquals(1, chunks.size)
        assertEquals(slice.size * 3, chunks.single().size)
    }

    @Test
    fun stop_cancelsQueuedAudioAndReturnsBeforeWriterDrain() {
        val entered = CountDownLatch(1)
        val allowDrain = CountDownLatch(1)
        val haiQueued = CountDownLatch(1)
        val stopReturned = CountDownLatch(1)
        val writes = AtomicInteger()
        val systemStops = AtomicInteger()
        val playerStops = AtomicInteger()
        val synthesized = Collections.synchronizedList(mutableListOf<String>())
        val player = object : PcmPlayer {
            override fun write(samples: FloatArray, sampleRate: Int) {
                if (writes.incrementAndGet() == 1) {
                    entered.countDown()
                    if (!allowDrain.await(3, TimeUnit.SECONDS)) error("writer was left blocked")
                }
            }

            override fun stop() {
                playerStops.incrementAndGet()
            }
        }
        val system = object : SpeechEngine {
            override suspend fun speak(text: String): SpeechResult = SpeechResult.Success

            override fun stop() {
                systemStops.incrementAndGet()
            }
        }
        lateinit var engine: SelectingSpeechEngine
        engine = SelectingSpeechEngine(
            system = system,
            player = player,
            voice = { AmiVoiceChoice.AMI },
            packReady = { true },
            synthesize = { text, cancelled ->
                synthesized += text
                if (text.startsWith("Ba")) {
                    haiQueued.countDown()
                    assertTrue(stopReturned.await(3, TimeUnit.SECONDS))
                }
                if (cancelled()) FloatArray(0) else FloatArray(32) { 0.05f }
            },
        )
        try {
            runBlocking {
                var first: SpeechResult? = null
                val job = launch(Dispatchers.Default) {
                    first = engine.speak("Một. Hai. Ba.")
                }
                assertTrue(entered.await(3, TimeUnit.SECONDS))
                assertTrue(haiQueued.await(3, TimeUnit.SECONDS))
                val stopper = FutureTask<Unit> {
                    engine.stop()
                    stopReturned.countDown()
                }
                Thread(stopper).start()
                try {
                    stopper.get(3, TimeUnit.SECONDS)
                } catch (wrapped: ExecutionException) {
                    throw wrapped.cause ?: wrapped
                }
                assertEquals(1, systemStops.get())
                assertEquals(1, playerStops.get())
                assertEquals(1, writes.get())
                val again = launch(Dispatchers.Default) { engine.speak("Mới.") }
                again.join()
                assertEquals(2, writes.get())
                allowDrain.countDown()
                job.join()
                assertEquals(SpeechResult.Success, first)
                assertEquals(2, writes.get())
                assertTrue(synthesized.containsAll(listOf("Một.", "Hai.", "Ba.", "Mới.")))
            }
        } finally {
            stopReturned.countDown()
            allowDrain.countDown()
        }
    }

    @Test
    fun playback_keepsTheGenerationCapturedAtSpeakStart() {
        val generation = AtomicLong(5L)
        val seen = Collections.synchronizedList(mutableListOf<Long>())
        val player = object : PcmPlayer {
            override fun generation(): Long = generation.get()
            override fun write(samples: FloatArray, sampleRate: Int) = error("unbound write")
            override fun write(samples: FloatArray, sampleRate: Int, generation: Long) {
                seen += generation
            }

            override fun stop() = Unit
        }
        val engine = SelectingSpeechEngine(
            system = RecordingSpeech(),
            player = player,
            voice = { AmiVoiceChoice.AMI },
            packReady = { true },
            synthesize = { _, _ ->
                // Advances while this sentence is synthesized, before its audio is queued.
                generation.addAndGet(4L)
                FloatArray(4) { 0.2f }
            },
        )
        val result = runBlocking { engine.speak("Một. Hai.") }
        assertEquals(SpeechResult.Success, result)
        assertEquals(listOf(5L, 5L), seen.toList())
        assertEquals(13L, generation.get())
    }

    @Test
    fun retiredFailure_doesNotStopReplacementPlayback() {
        val oldEntered = CountDownLatch(1)
        val releaseOld = CountDownLatch(1)
        val failureReady = CountDownLatch(1)
        val replacementWrote = CountDownLatch(1)
        val failureHandled = CountDownLatch(1)
        val stops = AtomicInteger()
        val writes = AtomicInteger()
        val player = object : PcmPlayer {
            override fun write(samples: FloatArray, sampleRate: Int) {
                val call = writes.incrementAndGet()
                if (call == 1) {
                    oldEntered.countDown()
                    if (!releaseOld.await(3, TimeUnit.SECONDS)) error("old writer left blocked")
                } else {
                    replacementWrote.countDown()
                }
            }

            override fun stop() {
                stops.incrementAndGet()
            }
        }
        val system = RecordingSpeech()
        val engine = SelectingSpeechEngine(
            system = system,
            player = player,
            voice = { AmiVoiceChoice.AMI },
            packReady = { true },
            synthesize = { text, _ ->
                when {
                    text.startsWith("Hai") -> {
                        failureReady.countDown()
                        error("onnx")
                    }
                    text.startsWith("Tiếp") -> {
                        if (!failureHandled.await(3, TimeUnit.SECONDS)) error("replacement waited on the retired failure")
                        FloatArray(8) { 0.8f }
                    }
                    else -> FloatArray(8) { 0.2f }
                }
            },
        )
        try {
            runBlocking {
                var firstResult: SpeechResult? = null
                val first = launch(Dispatchers.Default) {
                    firstResult = engine.speak("Một. Hai.")
                }
                assertTrue(oldEntered.await(3, TimeUnit.SECONDS), "old write did not start")
                assertTrue(failureReady.await(3, TimeUnit.SECONDS), "failure did not become ready while the writer drained")
                var secondResult: SpeechResult? = null
                val second = launch(Dispatchers.Default) {
                    secondResult = engine.speak("Mới. Tiếp.")
                }
                assertTrue(replacementWrote.await(3, TimeUnit.SECONDS), "replacement did not play")
                assertEquals(0, stops.get())
                releaseOld.countDown()
                first.join()
                assertEquals(SpeechResult.Success, firstResult)
                assertEquals(0, stops.get())
                assertTrue(system.spoken.isEmpty())
                failureHandled.countDown()
                second.join()
                assertEquals(SpeechResult.Success, secondResult)
                assertEquals(0, stops.get())
                assertEquals(3, writes.get())
            }
        } finally {
            releaseOld.countDown()
            failureHandled.countDown()
        }
    }

    @Test
    fun retiredCancellation_doesNotStopReplacementPlayback() {
        val oldEntered = CountDownLatch(1)
        val releaseOld = CountDownLatch(1)
        val replacementWrote = CountDownLatch(1)
        val cancelHandled = CountDownLatch(1)
        val playerStops = AtomicInteger()
        val systemStops = AtomicInteger()
        val writes = AtomicInteger()
        val player = object : PcmPlayer {
            override fun write(samples: FloatArray, sampleRate: Int) {
                val call = writes.incrementAndGet()
                if (call == 1) {
                    oldEntered.countDown()
                    if (!releaseOld.await(3, TimeUnit.SECONDS)) error("old writer left blocked")
                } else {
                    replacementWrote.countDown()
                }
            }

            override fun stop() {
                playerStops.incrementAndGet()
            }
        }
        val system = object : SpeechEngine {
            override suspend fun speak(text: String): SpeechResult = SpeechResult.Success
            override fun stop() {
                systemStops.incrementAndGet()
            }
        }
        val engine = SelectingSpeechEngine(
            system = system,
            player = player,
            voice = { AmiVoiceChoice.AMI },
            packReady = { true },
            synthesize = { text, _ ->
                when {
                    text.startsWith("Tiếp") -> {
                        if (!cancelHandled.await(3, TimeUnit.SECONDS)) error("replacement waited on retired cancellation")
                        FloatArray(8) { 0.8f }
                    }
                    else -> FloatArray(8) { 0.2f }
                }
            },
        )
        try {
            runBlocking {
                val first = launch(Dispatchers.Default) { engine.speak("Một.") }
                assertTrue(oldEntered.await(3, TimeUnit.SECONDS), "old write did not start")
                var secondResult: SpeechResult? = null
                val second = launch(Dispatchers.Default) {
                    secondResult = engine.speak("Mới. Tiếp.")
                }
                assertTrue(replacementWrote.await(3, TimeUnit.SECONDS), "replacement did not play")
                assertEquals(0, playerStops.get())
                first.cancel()
                releaseOld.countDown()
                first.join()
                assertTrue(first.isCancelled)
                assertEquals(0, playerStops.get())
                assertEquals(0, systemStops.get())
                cancelHandled.countDown()
                second.join()
                assertEquals(SpeechResult.Success, secondResult)
                assertEquals(0, playerStops.get())
                assertEquals(0, systemStops.get())
                assertEquals(3, writes.get())
            }
        } finally {
            releaseOld.countDown()
            cancelHandled.countDown()
        }
    }

    private fun engine(system: RecordingSpeech, packReady: Boolean, ami: (String) -> FloatArray) =
        SelectingSpeechEngine(
            system = system,
            player = RecordingPlayer(),
            voice = { AmiVoiceChoice.AMI },
            packReady = { packReady },
            synthesize = { text, _ -> ami(text) },
        )
}

private class RecordingPlayer : PcmPlayer {
    var writes = 0
    override fun write(samples: FloatArray, sampleRate: Int) {
        writes += 1
    }

    override fun stop() = Unit
}

private class RecordingSpeech : SpeechEngine {
    val spoken = ArrayList<String>()
    override suspend fun speak(text: String): SpeechResult {
        spoken += text
        return SpeechResult.Success
    }

    override fun stop() = Unit
}
