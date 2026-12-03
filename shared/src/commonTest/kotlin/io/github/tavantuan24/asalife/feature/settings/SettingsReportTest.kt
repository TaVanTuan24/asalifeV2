package io.github.tavantuan24.asalife.feature.settings

import io.github.tavantuan24.asalife.platform.ChatMessage
import kotlin.test.Test
import kotlin.test.assertEquals

class SettingsReportTest {
    private fun line(id: String, role: String, content: String = "câu $id") = ChatMessage(id, role, content, 0L)

    @Test
    fun reportList_isAsasNewestRepliesFirst_withoutReportedOrUserLines() {
        val lines = listOf(
            line("a1", "assistant"),
            line("u1", "user"),
            line("a2", "assistant"),
            line("a3", "assistant", content = ""), // already reported
            line("a4", "assistant"),
        )
        assertEquals(listOf("a4", "a2", "a1"), reportableReplies(lines).map { it.id })
        assertEquals(listOf("a4"), reportableReplies(lines, limit = 1).map { it.id })
        assertEquals(emptyList(), reportableReplies(listOf(line("u1", "user"))))
    }
}
