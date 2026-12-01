package io.github.tavantuan24.asalife.feature.chat

import io.github.tavantuan24.asalife.data.remote.ChatMemoryOpDto
import io.github.tavantuan24.asalife.data.remote.SummarizeReplyDto
import io.github.tavantuan24.asalife.data.remote.SummarizeRequestDto
import io.github.tavantuan24.asalife.domain.chat.ChatSummarizer
import io.github.tavantuan24.asalife.domain.chat.SUMMARIZE_BODY_MAX
import io.github.tavantuan24.asalife.domain.chat.ChatSummary
import io.github.tavantuan24.asalife.domain.repository.MemoryChatHistoryStore
import io.github.tavantuan24.asalife.domain.repository.MemoryChatMemoryStore
import io.github.tavantuan24.asalife.platform.ChatMessage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest

class ChatSummarizerTest {
    private suspend fun history(count: Int) = MemoryChatHistoryStore(newId = { "install-0001" }).apply {
        (1..count).forEach { append(ChatMessage("l" + it.toString().padStart(5, '0'), if (it % 2 == 0) "assistant" else "user", "tin $it", it.toLong())) }
    }

    @Test
    fun underThresholdDoesNothing() = runTest {
        var calls = 0
        val summarizer = ChatSummarizer(history(30), MemoryChatMemoryStore(), { calls += 1; SummarizeReplyDto("x") }, { 1L })
        assertFalse(summarizer.maybeSummarize())
        assertEquals(0, calls)
    }

    @Test
    fun foldsOldestKeepsNewest20() = runTest {
        val requests = mutableListOf<SummarizeRequestDto>()
        val memory = MemoryChatMemoryStore()
        val summarizer = ChatSummarizer(history(61), memory, { requests += it; SummarizeReplyDto("tóm tắt") }, { 1L })
        assertTrue(summarizer.maybeSummarize())
        val chunk = requests.single().turns
        assertEquals(40, chunk.size)
        assertEquals("tin 1", chunk.first().content)
        assertEquals("tin 40", chunk.last().content)
        assertEquals(ChatSummary("tóm tắt", 40L, "l00040"), memory.summary())
        assertFalse(summarizer.maybeSummarize())
        assertEquals(1, requests.size)
    }

    @Test
    fun backlogSkipsToLatest200() = runTest {
        val requests = mutableListOf<SummarizeRequestDto>()
        val summarizer = ChatSummarizer(history(5000), MemoryChatMemoryStore(), { requests += it; SummarizeReplyDto("tóm tắt") }, { 1L })
        assertTrue(summarizer.maybeSummarize())
        assertEquals("tin 4801", requests.single().turns.first().content)
        assertNull(requests.single().summary)
        assertEquals("install-0001", requests.single().installId)
    }

    @Test
    fun failureLeavesCursor() = runTest {
        val memory = MemoryChatMemoryStore()
        val summarizer = ChatSummarizer(history(61), memory, { null }, { 1L })
        assertFalse(summarizer.maybeSummarize())
        assertNull(memory.summary())
    }

    @Test
    fun clearWithNoSummaryYetDuringCallDropsResult() = runTest {
        val memory = MemoryChatMemoryStore()
        val lines = history(61)
        val gate = CompletableDeferred<Unit>()
        val started = CompletableDeferred<Unit>()
        val summarizer = ChatSummarizer(lines, memory, {
            started.complete(Unit)
            gate.await()
            SummarizeReplyDto("tóm tắt chuyện đã xóa")
        }, { 1L })
        val run = async { summarizer.maybeSummarize() }
        started.await()
        lines.clear()
        gate.complete(Unit)
        assertFalse(run.await())
        assertNull(memory.summary())
    }

    @Test
    fun foldStaysUnderTheBodyCap() = runTest {
        val requests = mutableListOf<SummarizeRequestDto>()
        val wide = MemoryChatHistoryStore(newId = { "install-0001" }).apply {
            (1..61).forEach { append(ChatMessage("l" + it.toString().padStart(5, '0'), "user", "語".repeat(1000), it.toLong())) }
        }
        val memory = MemoryChatMemoryStore()
        val summarizer = ChatSummarizer(wide, memory, { requests += it; SummarizeReplyDto("tóm tắt") }, { 1L })
        assertTrue(summarizer.maybeSummarize())
        val sent = requests.single()
        val bytes = kotlinx.serialization.json.Json.encodeToString(SummarizeRequestDto.serializer(), sent).encodeToByteArray().size
        assertTrue(bytes <= SUMMARIZE_BODY_MAX, "request was $bytes bytes")
        assertTrue(sent.turns.isNotEmpty())
        assertEquals("l" + sent.turns.size.toString().padStart(5, '0'), memory.summary()!!.coveredId)
    }

    @Test
    fun clearDuringCallDropsResult() = runTest {
        val memory = MemoryChatMemoryStore()
        memory.saveSummary(null, ChatSummary("cũ", 0L, ""), emptyList(), 1L)
        val gate = CompletableDeferred<Unit>()
        val started = CompletableDeferred<Unit>()
        val summarizer = ChatSummarizer(history(61), memory, {
            started.complete(Unit)
            gate.await()
            SummarizeReplyDto("mới")
        }, { 1L })
        val run = async { summarizer.maybeSummarize() }
        started.await()
        memory.clearSummary()
        gate.complete(Unit)
        assertFalse(run.await())
        assertNull(memory.summary())
    }

    @Test
    fun oneAtATime() = runTest {
        var calls = 0
        val gate = CompletableDeferred<Unit>()
        val started = CompletableDeferred<Unit>()
        val summarizer = ChatSummarizer(history(61), MemoryChatMemoryStore(), {
            calls += 1
            started.complete(Unit)
            gate.await()
            SummarizeReplyDto("tóm tắt")
        }, { 1L })
        val first = async { summarizer.maybeSummarize() }
        started.await()
        assertFalse(summarizer.maybeSummarize())
        gate.complete(Unit)
        assertTrue(first.await())
        assertEquals(1, calls)
    }

    @Test
    fun summaryOpsSaveWithoutNotes() = runTest {
        val memory = MemoryChatMemoryStore()
        val summarizer = ChatSummarizer(
            history(61),
            memory,
            { SummarizeReplyDto("tóm tắt", listOf(ChatMemoryOpDto("add", kind = "HABIT", text = "chạy bộ sáng"))) },
            { 1L },
        )
        assertTrue(summarizer.maybeSummarize())
        val row = memory.list().single()
        assertEquals("chạy bộ sáng", row.text)
        assertNull(row.sourceMessageId)
    }
}
