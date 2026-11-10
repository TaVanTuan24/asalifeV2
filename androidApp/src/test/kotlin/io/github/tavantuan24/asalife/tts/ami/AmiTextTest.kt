package io.github.tavantuan24.asalife.tts.ami

import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.assertEquals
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
}
