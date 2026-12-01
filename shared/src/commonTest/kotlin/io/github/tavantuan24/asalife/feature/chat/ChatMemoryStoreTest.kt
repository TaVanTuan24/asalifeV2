package io.github.tavantuan24.asalife.feature.chat

import io.github.tavantuan24.asalife.domain.chat.CHAT_MEMORY_MAX
import io.github.tavantuan24.asalife.domain.chat.ChatMemoryKind
import io.github.tavantuan24.asalife.domain.chat.ChatMemoryNote
import io.github.tavantuan24.asalife.domain.chat.ChatMemoryOp
import io.github.tavantuan24.asalife.domain.chat.ChatSummary
import io.github.tavantuan24.asalife.domain.repository.ChatMemoryStore
import io.github.tavantuan24.asalife.domain.repository.MemoryChatMemoryStore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

/** The rules every memory store keeps; the Room store runs the same cases. */
abstract class ChatMemoryStoreContract {
    abstract fun newStore(): ChatMemoryStore

    /** A chat line a summary may cover; stores without a transcript ignore it. */
    open suspend fun seedChatLine(id: String, createdAt: Long) = Unit

    @Test
    fun addSavesWithSource_andNoteSaysSaved() = runTest {
        val store = newStore()
        val notes = store.apply(listOf(ChatMemoryOp.Add(ChatMemoryKind.LIKE, "thích trà sữa")), "msg-1", 10L)
        val saved = store.list().single()
        assertEquals(ChatMemoryKind.LIKE, saved.kind)
        assertEquals("thích trà sữa", saved.text)
        assertEquals("msg-1", saved.sourceMessageId)
        assertNull(saved.previousText)
        assertEquals(listOf<ChatMemoryNote>(ChatMemoryNote.Saved(saved.id, ChatMemoryKind.LIKE, "thích trà sữa")), notes)
    }

    @Test
    fun singleSlotAddReplaces_andUndoRestoresOldName() = runTest {
        val store = newStore()
        store.apply(listOf(ChatMemoryOp.Add(ChatMemoryKind.CALL_USER, "Tú")), "msg-1", 10L)
        store.apply(listOf(ChatMemoryOp.Add(ChatMemoryKind.CALL_USER, "anh Tuấn")), "msg-2", 20L)
        val row = store.list().single()
        assertEquals("anh Tuấn", row.text)
        assertEquals("Tú", row.previousText)
        assertTrue(store.undo(row.id, "msg-2"))
        val restored = store.list().single()
        assertEquals("Tú", restored.text)
        assertNull(restored.sourceMessageId)
        assertNull(restored.previousText)
    }

    @Test
    fun thirtyIsTheCap_thirtyFirstAddIsFull() = runTest {
        val store = newStore()
        store.apply((1..CHAT_MEMORY_MAX).map { ChatMemoryOp.Add(ChatMemoryKind.HABIT, "việc $it") }, null, 1L)
        assertEquals(30, store.list().size)
        val notes = store.apply(listOf(ChatMemoryOp.Add(ChatMemoryKind.LIKE, "thêm")), "msg-9", 2L)
        assertEquals(listOf<ChatMemoryNote>(ChatMemoryNote.Full), notes)
        assertEquals(30, store.list().size)
    }

    @Test
    fun removeYieldsForgot() = runTest {
        val store = newStore()
        store.apply(listOf(ChatMemoryOp.Add(ChatMemoryKind.PEOPLE, "em gái tên Na")), null, 1L)
        val id = store.list().single().id
        val notes = store.apply(listOf(ChatMemoryOp.Remove(id), ChatMemoryOp.Remove("missing")), "msg-3", 2L)
        assertEquals(listOf<ChatMemoryNote>(ChatMemoryNote.Forgot("em gái tên Na")), notes)
        assertTrue(store.list().isEmpty())
    }

    @Test
    fun undoAfterEditDoesNothing() = runTest {
        val store = newStore()
        store.apply(listOf(ChatMemoryOp.Add(ChatMemoryKind.GOAL, "chạy 5km")), "msg-1", 1L)
        val id = store.list().single().id
        assertTrue(store.edit(id, "chạy 10km", 2L))
        assertFalse(store.undo(id, "msg-1"))
        assertEquals("chạy 10km", store.list().single().text)
    }

    @Test
    fun textIsCleanedAndCut() = runTest {
        val store = newStore()
        store.apply(
            listOf(
                ChatMemoryOp.Add(ChatMemoryKind.OTHER, "a\nb"),
                ChatMemoryOp.Add(ChatMemoryKind.OTHER, "x".repeat(200)),
                ChatMemoryOp.Add(ChatMemoryKind.OTHER, "  \n "),
            ),
            null,
            1L,
        )
        assertEquals(listOf("a b", "x".repeat(120)), store.list().map { it.text })
    }

    @Test
    fun saveSummaryRefusesWhenBaseChanged() = runTest {
        val store = newStore()
        seedChatLine("m5", 5L)
        seedChatLine("m9", 9L)
        val first = ChatSummary("cũ", 5L, "m5")
        assertTrue(store.saveSummary(null, first, emptyList(), 1L))
        assertEquals(first, store.summary())
        store.clearSummary()
        assertFalse(store.saveSummary(first, ChatSummary("mới", 9L, "m9"), emptyList(), 2L))
        assertNull(store.summary())
        assertTrue(store.saveSummary(null, ChatSummary("y".repeat(2000), 9L, "m9"), listOf(ChatMemoryOp.Add(ChatMemoryKind.LIKE, "trà")), 3L))
        assertEquals(1500, store.summary()!!.text.length)
        assertNull(store.list().single().sourceMessageId)
    }
}

class ChatMemoryStoreTest : ChatMemoryStoreContract() {
    private var next = 0

    override fun newStore(): ChatMemoryStore = MemoryChatMemoryStore(newId = { "mem-" + next++ })
}
