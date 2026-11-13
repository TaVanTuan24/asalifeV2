package io.github.tavantuan24.asalife.tts.ami

import io.github.tavantuan24.asalife.feature.settings.AmiVoiceChoice
import io.github.tavantuan24.asalife.platform.SpeechEngine
import io.github.tavantuan24.asalife.platform.SpeechResult
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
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
