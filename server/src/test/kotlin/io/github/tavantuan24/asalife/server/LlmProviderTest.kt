package io.github.tavantuan24.asalife.server

import kotlin.test.assertEquals
import org.junit.Test

class LlmProviderTest {
    @Test
    fun prefersContentWhenPresent() {
        val body = """{"choices":[{"message":{"role":"assistant","content":"Xin chào"}}]}"""
        assertEquals("Xin chào", completionTextFromProviderBody(body))
    }

    @Test
    fun acceptsNullContentAndUsesReasoningContent() {
        // Shape returned by WandB / DeepSeek-V4: content is null, text is in reasoning_content.
        val body =
            """{"choices":[{"message":{"role":"assistant","content":null,"reasoning_content":"Mình khỏe, cảm ơn bạn."}}]}"""
        assertEquals("Mình khỏe, cảm ơn bạn.", completionTextFromProviderBody(body))
    }

    @Test
    fun blankContentFallsBackToReasoningContent() {
        val body = """{"choices":[{"message":{"content":"  ","reasoning_content":"OK"}}]}"""
        assertEquals("OK", completionTextFromProviderBody(body))
    }

    @Test
    fun fallsBackToReasoningThenMessageTextThenChoiceText() {
        assertEquals(
            "from-reasoning",
            completionTextFromProviderBody("""{"choices":[{"message":{"content":null,"reasoning":"from-reasoning"}}]}"""),
        )
        assertEquals(
            "from-text",
            completionTextFromProviderBody("""{"choices":[{"message":{"content":null,"text":"from-text"}}]}"""),
        )
        assertEquals(
            "from-choice",
            completionTextFromProviderBody("""{"choices":[{"message":{"content":null},"text":"from-choice"}]}"""),
        )
    }

    @Test
    fun truncatedReasoningIsNeverShown() {
        val body =
            """{"choices":[{"finish_reason":"length","message":{"content":null,"reasoning_content":"The user asks"}}]}"""
        assertEquals("", completionTextFromProviderBody(body))
    }

    @Test
    fun contentWinsOverReasoning() {
        val body =
            """{"choices":[{"finish_reason":"stop","message":{"content":"Chào bạn","reasoning_content":"The user greets"}}]}"""
        assertEquals("Chào bạn", completionTextFromProviderBody(body))
    }

    @Test
    fun emptyWhenAllTextFieldsAreNull() {
        assertEquals("", completionTextFromProviderBody("""{"choices":[{"message":{"role":"assistant","content":null}}]}"""))
    }

    @Test
    fun ignoresUnknownKeys() {
        val body =
            """{"id":"x","choices":[{"index":0,"message":{"role":"assistant","content":null,"reasoning_content":"Hi","tool_calls":null}}]}"""
        assertEquals("Hi", completionTextFromProviderBody(body))
    }

    @Test
    fun finishReasonLengthIsParsed() {
        val body =
            """{"choices":[{"finish_reason":"length","message":{"role":"assistant","content":"câu bị cắt"}}]}"""
        val parsed = decodeCompletionResponse(body)
        assertEquals("length", parsed.choices.first().finishReason)
        assertEquals("câu bị cắt", completionText(parsed))
    }
}
