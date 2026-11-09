package io.github.tavantuan24.asalife.tts.ami

import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.assertEquals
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
    }

    private fun resource(name: String): String =
        javaClass.classLoader.getResourceAsStream(name)!!.bufferedReader().readText()
}
