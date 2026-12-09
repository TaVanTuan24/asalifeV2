package io.github.tavantuan24.asalife.domain.chat

import kotlin.test.Test
import kotlin.test.assertEquals

class ChatPlainTextTest {
    @Test
    fun stripsSimpleMarkdown() {
        assertEquals(
            "Tớ đặt báo thức 6:30 sáng mai (một lần) nhé.",
            chatPlainText("Tớ đặt báo thức **6:30 sáng mai** (một lần) nhé."),
        )
        assertEquals("rất quan trọng và cũng thế", chatPlainText("__rất__ *quan trọng* và `cũng` thế"))
        assertEquals("Việc hôm nay\n• Uống nước\n• Đi bộ", chatPlainText("## Việc hôm nay\n* Uống nước\n* Đi bộ"))
    }

    @Test
    fun leavesPlainTextAlone() {
        listOf(
            "Chào cậu, tớ là Asa.",
            "2 * 3 = 6",
            "giá_trị_a và #1 trong danh sách",
            "- việc một\n- việc hai",
            "**chưa đóng",
        ).forEach { assertEquals(it, chatPlainText(it)) }
    }
}
