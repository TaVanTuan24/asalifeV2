package io.github.tavantuan24.asalife.data.remote

import io.github.tavantuan24.asalife.domain.chat.ChatMemory
import io.github.tavantuan24.asalife.domain.chat.ChatMemoryKind
import io.github.tavantuan24.asalife.domain.chat.ChatMemoryOp
import io.github.tavantuan24.asalife.domain.chat.ChatSummary
import io.github.tavantuan24.asalife.domain.chat.chatHistoryWindow
import io.github.tavantuan24.asalife.domain.chat.chatMemoryRefs
import io.github.tavantuan24.asalife.platform.ChatMessage
import io.github.tavantuan24.asalife.platform.CompanionContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json

class ChatMemoryWireTest {
    private val json = Json { explicitNulls = false }
    private val tea = ChatMemory("id-tea", ChatMemoryKind.LIKE, "thích trà", 1L, 1L)
    private val name = ChatMemory("id-name", ChatMemoryKind.CALL_USER, "anh Tuấn", 2L, 2L)
    private val context = CompanionContext("Bạn", 1L, null, "Hôm nay")

    @Test
    fun refsAreByPositionNotId() {
        val refs = chatMemoryRefs(listOf(name, tea))
        assertEquals(listOf("m1", "m2"), refs.map { it.ref })
        assertEquals(listOf(tea, name), refs.map { it.memory })
        val encoded = json.encodeToString(context.copy(memory = refs).toChatRequest("install-0001", "chào"))
        assertTrue(encoded.contains("\"memory\":[{\"ref\":\"m1\",\"kind\":\"LIKE\",\"text\":\"thích trà\"}"))
        assertFalse(encoded.contains("id-tea"))
        assertFalse(encoded.contains("id-name"))
    }

    @Test
    fun historyWindowStartsAfterTheCursor_andDropsTheMessageBeingSent() {
        val lines = listOf(
            ChatMessage("a", "user", "một", 1L),
            ChatMessage("b", "assistant", "hai", 2L),
            ChatMessage("c", "user", "ba", 3L),
            ChatMessage("d", "assistant", "bốn", 4L),
            ChatMessage("e", "user", "đang gửi", 5L),
        )
        val window = chatHistoryWindow(lines, ChatSummary("tóm tắt", 2L, "b"))
        assertEquals(listOf("c", "d"), window.map { it.id })
        val request = context.copy(summary = ChatSummary("tóm tắt", 2L, "b"), memory = emptyList())
            .toChatRequest("install-0001", "đang gửi", lines)
        assertEquals(listOf(ChatTurnDto("user", "ba"), ChatTurnDto("assistant", "bốn")), request.history)
        assertEquals("tóm tắt", request.summary)
    }

    @Test
    fun historyWindowCaps() {
        val lines = (1..3000).map { ChatMessage("l$it", if (it % 2 == 0) "assistant" else "user", "$it-" + "x".repeat(1500), it.toLong()) } +
            ChatMessage("now", "user", "đang gửi", 5000L)
        val window = chatHistoryWindow(lines, null)
        assertTrue(window.size <= 20)
        assertTrue(window.all { it.content.length <= 1000 })
        assertTrue(window.sumOf { it.content.length } <= 8000)
        assertEquals("l3000", window.last().id)
    }

    @Test
    fun replyOpsResolveRefs_unknownDropped() {
        val refs = chatMemoryRefs(listOf(tea))
        val reply = ChatReplyDto(
            id = "srv",
            role = "assistant",
            content = "Dạ",
            createdAtEpochMillis = 1L,
            memory = listOf(
                ChatMemoryOpDto("update", ref = "m2", text = "x"),
                ChatMemoryOpDto("add", kind = "LIKE", text = "trà đào"),
                ChatMemoryOpDto("add", kind = "NOPE", text = "y"),
                ChatMemoryOpDto("remove", ref = "m1"),
            ),
        )
        val message = reply.toChatMessageOrNull(memory = refs)!!
        assertEquals(listOf(ChatMemoryOp.Add(ChatMemoryKind.LIKE, "trà đào"), ChatMemoryOp.Remove("id-tea")), message.memory)
    }

    @Test
    fun noMemoryStore_sendsNoMemoryFields() {
        val lines = listOf(ChatMessage("a", "user", "một", 1L), ChatMessage("b", "user", "đang gửi", 2L))
        val request = context.toChatRequest("install-0001", "đang gửi", lines)
        assertNull(request.memory)
        assertNull(request.summary)
        assertEquals(listOf(ChatTurnDto("user", "một")), request.history)
    }
}
