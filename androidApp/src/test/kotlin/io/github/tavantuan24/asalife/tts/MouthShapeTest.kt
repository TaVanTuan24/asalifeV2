package io.github.tavantuan24.asalife.tts

import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Test

class MouthShapeTest {
    @Test
    fun level_isClosedForSilenceAndOpenForLoudSpeech() {
        assertEquals(0f, MouthShape.level(0f))
        assertEquals(0f, MouthShape.level(MouthShape.SILENT_RMS))
        assertEquals(1f, MouthShape.level(0.5f))
        val mid = MouthShape.level((MouthShape.SILENT_RMS + MouthShape.FULL_RMS) / 2f)
        assertTrue(mid in 0.45f..0.55f, "mid=$mid")
    }

    @Test
    fun smooth_opensFasterThanItCloses() {
        val opening = MouthShape.smooth(0f, 1f, 1f / 30f)
        val closing = 1f - MouthShape.smooth(1f, 0f, 1f / 30f)
        assertTrue(opening > closing, "opening=$opening closing=$closing")
        assertTrue(opening < 1f)
        assertEquals(0.4f, MouthShape.smooth(0.4f, 1f, 0f))
    }

    @Test
    fun handover_takesTheMouthFastAndGivesItBackSlowly() {
        val frame = 1f / 30f
        val taken = MouthShape.handover(0f, speaking = true, deltaSeconds = frame)
        val givenBack = 1f - MouthShape.handover(1f, speaking = false, deltaSeconds = frame)
        assertTrue(taken > givenBack, "taken=$taken givenBack=$givenBack")
        var weight = 0f
        repeat(15) { weight = MouthShape.handover(weight, speaking = true, deltaSeconds = frame) }
        assertTrue(weight > 0.99f, "weight after 0.5 s=$weight")
        // A 0.2 s pause between sentences keeps most of the mouth with the voice.
        repeat(6) { weight = MouthShape.handover(weight, speaking = false, deltaSeconds = frame) }
        assertTrue(weight > 0.5f, "weight after a pause=$weight")
    }

    @Test
    fun systemLevel_followsEachWordThenCloses() {
        val start = 1_000_000_000L
        assertEquals(0f, MouthShape.systemLevel(start + 5_000_000L, startedNanos = 0L, lastWordNanos = 0L))
        val word = start + 100_000_000L
        val rising = MouthShape.systemLevel(word + 25_000_000L, start, word)
        val peak = MouthShape.systemLevel(word + 50_000_000L, start, word)
        val closed = MouthShape.systemLevel(word + 400_000_000L, start, word)
        assertTrue(rising in 0.4f..0.6f, "rising=$rising")
        assertTrue(peak > 0.95f, "peak=$peak")
        assertEquals(0f, closed)
    }

    @Test
    fun systemLevel_flapsWhenTheEngineSendsNoWords() {
        val start = 1_000_000_000L
        val samples = (0 until 30).map { MouthShape.systemLevel(start + it * 33_333_333L, start, lastWordNanos = 0L) }
        assertTrue(samples.max() > 0.6f)
        assertTrue(samples.min() < 0.1f)
    }
}
