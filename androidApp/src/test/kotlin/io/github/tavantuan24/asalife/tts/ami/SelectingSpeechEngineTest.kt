package io.github.tavantuan24.asalife.tts.ami

import io.github.tavantuan24.asalife.feature.settings.AmiVoiceChoice
import io.github.tavantuan24.asalife.platform.SpeechEngine
import io.github.tavantuan24.asalife.platform.SpeechResult
import kotlin.test.assertEquals
import kotlin.test.assertTrue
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
