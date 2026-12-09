package io.github.tavantuan24.asalife.server

import kotlin.test.assertEquals
import org.junit.Test

class ChatEmotionTest {
    @Test
    fun firstKnownTagCounts_everyBlockIsRemoved() {
        assertEquals(EmotionSplit("Dạ vâng.", "agree"), splitEmotion("Dạ vâng. <asa-emotion> agree </asa-emotion>"))
        assertEquals(EmotionSplit("A b", "sad"), splitEmotion("A <asa-emotion>sad</asa-emotion> b <asa-emotion>happy</asa-emotion>"))
    }

    @Test
    fun unknownOrMissingTag_isNull_unclosedBlockStillStripped() {
        assertEquals(EmotionSplit("Ừm", null), splitEmotion("Ừm <asa-emotion>angry</asa-emotion>"))
        assertEquals(EmotionSplit("Ừm", null), splitEmotion("Ừm"))
        assertEquals(EmotionSplit("Ừm", "think"), splitEmotion("Ừm <asa-emotion>think"))
    }
}
