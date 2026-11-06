package io.github.tavantuan24.asalife.data.remote

import io.github.tavantuan24.asalife.platform.CompanionContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ChatDtoMappingTest {
    @Test
    fun context_andReply_roundTrip() {
        val context = CompanionContext(
            displayName = "Bạn",
            coinBalance = 50L,
            equippedAssetKey = "outfit_pajama",
            todaySummary = "Đã hoàn thành: Thức dậy",
        )
        val request = context.toChatRequest("install-0001", "chào")
        assertEquals("install-0001", request.installId)
        assertEquals("chào", request.message)
        assertEquals("Bạn", request.context.displayName)
        assertEquals(50L, request.context.coinBalance)
        assertEquals("outfit_pajama", request.context.equippedAssetKey)
        assertEquals("Đã hoàn thành: Thức dậy", request.context.todaySummary)
        val message = ChatReplyDto(
            id = "id1",
            role = "assistant",
            content = "Chào",
            createdAtEpochMillis = 10L,
        ).toChatMessageOrNull()
        assertEquals("id1", message?.id)
        assertEquals("assistant", message?.role)
        assertEquals("Chào", message?.content)
        assertEquals(10L, message?.createdAtEpochMillis)
    }

    @Test
    fun blankReply_isRejected() {
        assertNull(
            ChatReplyDto(id = "id", role = "assistant", content = "  ", createdAtEpochMillis = 1L)
                .toChatMessageOrNull(),
        )
        assertNull(
            ChatReplyDto(id = "id", role = "user", content = "Chào", createdAtEpochMillis = 1L)
                .toChatMessageOrNull(),
        )
    }
}
