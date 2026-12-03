package io.github.tavantuan24.asalife.alarm

import kotlin.test.assertEquals
import org.junit.Test

class AsaWakeUpAudioTest {
    @Test
    fun trimKeepsTheVoiceWithAShortLeadInAndTail() {
        val rate = 1_000
        val samples = FloatArray(1_000).also { for (i in 400 until 500) it[i] = 0.5f }
        val trimmed = trimSpeechSilence(samples, rate)
        // 20 ms before the voice, 60 ms after it.
        assertEquals(20 + 100 + 60, trimmed.size)
        assertEquals(0.5f, trimmed[20])
        assertEquals(0, trimSpeechSilence(FloatArray(0), rate).size)
        assertEquals(10, trimSpeechSilence(FloatArray(10), rate).size)
    }

    @Test
    fun pausesAreShortAfterACommaAndLongerAfterASentence() {
        val rate = 1_000
        val chunks = listOf(FloatArray(5), FloatArray(5), FloatArray(5))
        val joined = withPauses(chunks, listOf("Tuấn ơi,", "dậy thôi nè.", "Tớ đây!"), rate)
        assertEquals(listOf(5, 150, 5, 320, 5), joined.map { it.size })
    }
}
