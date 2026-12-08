package io.github.tavantuan24.asalife.domain.chat

import kotlin.test.Test
import kotlin.test.assertEquals

class ChatEmotionTest {
    @Test
    fun tagsMatchTheServer_caseAndSpaceIgnored_unknownIsNull() {
        assertEquals(
            listOf("neutral", "happy", "laugh", "shy", "love", "think", "surprised", "sad", "sorry", "pout", "proud", "cheer", "sleepy", "agree", "disagree"),
            ChatEmotion.entries.map { it.tag },
        )
        assertEquals(ChatEmotion.CHEER, ChatEmotion.fromTag(" Cheer "))
        assertEquals(null, ChatEmotion.fromTag("angry"))
        assertEquals(null, ChatEmotion.fromTag(null))
    }

    @Test
    fun guess_wholeWordsInOrder_neutralWhenNothingMatches() {
        assertEquals(ChatEmotion.SLEEPY, ChatEmotion.guess("Asa buồn ngủ quá rồi"))
        assertEquals(ChatEmotion.LAUGH, ChatEmotion.guess("Buồn cười thật!"))
        assertEquals(ChatEmotion.SAD, ChatEmotion.guess("Nghe buồn ghê."))
        assertEquals(ChatEmotion.SORRY, ChatEmotion.guess("Xin lỗi nha, Asa buồn quá"))
        assertEquals(ChatEmotion.CHEER, ChatEmotion.guess("Cố lên!!"))
        assertEquals(ChatEmotion.SURPRISED, ChatEmotion.guess("Ơ, thật hả?"))
        // "ơ" inside a word ("bơ") is not a match.
        assertEquals(ChatEmotion.NEUTRAL, ChatEmotion.guess("Bạn ăn bơ chưa"))
    }
}
