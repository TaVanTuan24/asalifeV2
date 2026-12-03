package io.github.tavantuan24.asalife.tts.ami

import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.Test

class AmiTextTest {
    @Test
    fun phonemesMatchSeaG2p() {
        val lexicon = VietnameseSpeechText.load(File("src/main/assets/ami/vi_lexicon.tsv").readText())
        val expected = Json.parseToJsonElement(resource("ami/phonemes.json")).jsonObject
        for ((text, value) in expected) {
            assertEquals(value.jsonPrimitive.content, lexicon.phonemize(text), text)
        }
    }

    @Test
    fun tokensMatchHuggingFaceTokenizer() {
        val tokenizer = PhonemeTokenizer.parse(resource("ami/tokenizer.json"))
        val expected = Json.parseToJsonElement(resource("ami/token_ids.json")).jsonObject
        for ((phonemes, ids) in expected) {
            val actual = tokenizer.encode(phonemes).toList()
            val want = ids.jsonArray.map { it.jsonPrimitive.content.toInt() }
            assertEquals(want, actual, phonemes)
        }
    }

    @Test
    fun sentencesSplitOnPunctuation() {
        assertEquals(
            listOf("Chào bạn!", "Hôm nay thế nào?"),
            amiSentences("Chào bạn! Hôm nay thế nào?"),
        )
        assertEquals(
            listOf("Chào bạn.", "Mình là Asa."),
            amiSentences("Chào bạn. Mình là Asa."),
        )
        assertEquals(listOf("Chào bạn…"), amiSentences("Chào bạn..."))
    }

    @Test
    fun longClausesSplitOnCommasAndWords() {
        val comma = "một hai ba, ".repeat(12).trim().removeSuffix(",")
        val commaParts = amiSentences(comma)
        assertTrue(commaParts.size > 1)
        assertTrue(commaParts.all { it.length <= 96 })
        val words = (1..40).joinToString(" ") { "từ" }
        val wordParts = amiSentences(words)
        assertTrue(wordParts.size > 1)
        assertTrue(wordParts.all { it.length <= 96 })
    }

    @Test
    fun firstSentenceSplitsAtAComma() {
        assertEquals(
            listOf("Chào buổi tối,", "hôm nay của bạn thế nào?"),
            amiSentences("Chào buổi tối, hôm nay của bạn thế nào?"),
        )
    }

    @Test
    fun aClipRenderedAheadKeepsTheFirstSentenceWhole() {
        assertEquals(
            listOf("Tuấn ơi, chào buổi sáng nè!", "Bây giờ là 8 giờ sáng rồi."),
            amiSentences("Tuấn ơi, chào buổi sáng nè! Bây giờ là 8 giờ sáng rồi.", streaming = false),
        )
    }

    @Test
    fun shortGreetingStaysTogether() {
        assertEquals(listOf("Chào bạn!"), amiSentences("Chào bạn!"))
    }

    @Test
    fun longFirstClauseSplitsAfterAFewWords() {
        val words = (1..10).joinToString(" ") { "từ" }
        val parts = amiSentences(words)
        assertEquals("từ từ từ từ", parts.first())
        assertTrue(parts.size > 1)
        assertTrue(parts.all { it.isNotBlank() })
    }

    @Test
    fun summaryIncludesTheStageBreakdown() {
        val report = AmiSpeakReport(
            timeToFirstAudioMillis = 900L,
            sentences = listOf(
                AmiSentenceTiming(
                    text = "Chào bạn!",
                    synthMillis = 800L,
                    audioMillis = 640L,
                    stages = "Prefill 40 · AR 600 (8 bước, 75 ms/bước) · Codec 30",
                ),
            ),
        )
        val text = report.summary()
        assertTrue("Câu đầu 900 ms" in text)
        assertTrue("Prefill 40" in text)
        assertTrue("8 bước" in text)
        assertTrue(" — " in text)
    }

    @Test
    fun summaryShowsAColdLoadSeparatelyAndExplainsRtf() {
        val report = AmiSpeakReport(
            timeToFirstAudioMillis = 450L,
            sentences = listOf(AmiSentenceTiming("Chào bạn!", 700L, 640L, "Văn bản 12 · Prefill 121")),
        )
        val cold = report.summary(loadMs = 3_600L)
        assertTrue("Câu đầu 450 ms (nạp mô hình 3600 ms, không tính)" in cold, cold)
        assertTrue("RTF 1.09 (<1 là kịp đọc liền)" in cold, cold)
        val warm = report.summary()
        assertFalse("nạp mô hình" in warm)
        assertTrue("Văn bản 0" in AmiStageTiming().breakdown())
    }

    @Test
    fun phoneAtRealtime_releasesTheFirstFourFramesImmediately() {
        // Xiaomi numbers from 0.1.0-507d3ee: 54-57 ms per AR step, ~40 ms for the first codec chunk.
        assertEquals(120L, amiLeadNeededMs(framesDone = 4, elapsedMs = 4 * 57L + 40L, estimatedFrames = 12))
        assertEquals(120L, amiLeadNeededMs(framesDone = 4, elapsedMs = 4 * 54L + 40L, estimatedFrames = 60))
        // 320 ms of audio after 4 frames already covers that lead, so nothing waits for the sentence end.
        assertTrue(4 * 80L >= amiLeadNeededMs(4, 4 * 57L + 40L, 60))
    }

    @Test
    fun breakdownAlwaysListsTheStages() {
        val empty = AmiStageTiming().breakdown()
        assertTrue("Prefill 0" in empty)
        assertTrue("AR 0 (0 bước, 0 ms/bước)" in empty)
        assertTrue("Codec 0" in empty)
        assertTrue("C4 0" in empty)
    }

    @Test
    fun playbackChunkFadesTheEdges() {
        val flat = FloatArray(4_800) { 0.4f }
        val faded = fadeAndPad(flat, 48_000)
        assertEquals(4_800 + 1_440, faded.size)
        assertEquals(0f, faded.first())
        assertEquals(0f, faded.last())
        assertTrue(faded[4_799] < 0.05f)
    }

    @Test
    fun bigCoreThreads_followTheFastCluster() {
        val sd870 = listOf(3_200_000L, 2_420_000L, 2_420_000L, 2_420_000L, 1_800_000L, 1_800_000L, 1_800_000L, 1_800_000L)
        assertEquals(4, amiIntraOpThreads(sd870, 8))
        assertEquals(4, amiIntraOpThreads(List(8) { 2_000_000L }, 8))
        assertEquals(2, amiIntraOpThreads(emptyList(), 4))
    }

    private fun resource(name: String): String =
        javaClass.classLoader.getResourceAsStream(name)!!.bufferedReader().readText()

    @Test
    fun leadNeeded_growsWhenThePhoneIsSlowerThanRealtime() {
        assertEquals(120L, amiLeadNeededMs(4, 240, 10))
        val slow = amiLeadNeededMs(4, 400, 40)
        assertTrue(slow > 400L, "slow=$slow")
        assertEquals(120L, amiLeadNeededMs(0, 0, 10))
        assertTrue(amiLeadNeededMs(40, 4_000, 40) >= 120L)
    }

    @Test
    fun jitterBuffer_tracksQueuedAudio() {
        var now = 0L
        val buffer = JitterBuffer { now }
        buffer.hold(FloatArray(48_000))
        assertEquals(1_000L, buffer.heldMs())
        val sent = ArrayList<FloatArray>()
        buffer.release { sent += it }
        assertEquals(0L, buffer.heldMs())
        assertEquals(1_000L, buffer.queuedMs())
        now = 400_000_000L
        assertEquals(600L, buffer.queuedMs())
        buffer.hold(FloatArray(24_000))
        buffer.release { sent += it }
        assertEquals(1_100L, buffer.queuedMs())
        assertEquals(2, sent.size)
    }

    @Test
    fun estimatedFrames_tracksSyllables() {
        assertTrue(estimatedFrames("tɕaːw2 ɓaːn6!") in 8..14)
        assertTrue(estimatedFrames("hom1 naj1 tʰe5 naːw2?") in 13..20)
    }

    @Test
    fun codecStreamSpec_readsTheStateLinks() {
        val json = """
            {"streaming_decode": {"batch_size": 1,
              "transformer_offsets": [{"input_name": "t0", "output_name": "t0o", "shape": [1], "dtype": "int32"}],
              "attention_caches": [{"offset_input_name": "o0", "offset_output_name": "o0o", "offset_shape": [1],
                "cached_keys_input_name": "k0", "cached_keys_output_name": "k0o",
                "cached_values_input_name": "v0", "cached_values_output_name": "v0o",
                "cached_positions_input_name": "p0", "cached_positions_output_name": "p0o",
                "cache_shape": [1, 4, 500, 64], "positions_shape": [1, 500]}]}}
        """.trimIndent()
        val spec = CodecStreamSpec.read(json)
        assertEquals(listOf("t0", "o0", "k0", "v0", "p0"), spec.inputs.map { it.name })
        assertEquals(-1, spec.inputs.single { it.name == "p0" }.fill)
        assertTrue(spec.inputs.single { it.name == "k0" }.isFloat)
        assertEquals("k0o", spec.links.toMap()["k0"])
    }
}
