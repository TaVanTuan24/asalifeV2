package io.github.tavantuan24.asalife.domain.repository

import io.github.tavantuan24.asalife.domain.chat.CHAT_SUMMARY_MAX
import io.github.tavantuan24.asalife.domain.chat.ChatMemory
import io.github.tavantuan24.asalife.domain.chat.ChatMemoryNote
import io.github.tavantuan24.asalife.domain.chat.ChatMemoryOp
import io.github.tavantuan24.asalife.domain.chat.ChatSummary
import io.github.tavantuan24.asalife.domain.chat.cleanChatMemoryText
import io.github.tavantuan24.asalife.domain.chat.planChatMemoryOps
import io.github.tavantuan24.asalife.platform.ChatIds
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** What Asa remembers and the summary of older chat, both kept only on the phone. */
interface ChatMemoryStore {
    fun observe(): Flow<List<ChatMemory>>

    suspend fun list(): List<ChatMemory>

    suspend fun apply(ops: List<ChatMemoryOp>, sourceMessageId: String?, now: Long): List<ChatMemoryNote>

    /** Undoes what [sourceMessageId] did to [memoryId]; false when the row no longer carries that source. */
    suspend fun undo(memoryId: String, sourceMessageId: String): Boolean

    suspend fun edit(memoryId: String, text: String, now: Long): Boolean

    suspend fun delete(memoryId: String)

    suspend fun clear()

    suspend fun summary(): ChatSummary?

    /** Saves only if the stored summary still equals [base] (null = none); one transaction with [ops]. */
    suspend fun saveSummary(base: ChatSummary?, next: ChatSummary, ops: List<ChatMemoryOp>, now: Long): Boolean

    suspend fun clearSummary()
}

class MemoryChatMemoryStore(
    private val newId: () -> String = { ChatIds.new() },
) : ChatMemoryStore {
    private val rows = MutableStateFlow<List<ChatMemory>>(emptyList())
    private var stored: ChatSummary? = null
    private val gate = Mutex()

    override fun observe(): Flow<List<ChatMemory>> = rows.asStateFlow()

    override suspend fun list(): List<ChatMemory> = rows.value

    override suspend fun apply(ops: List<ChatMemoryOp>, sourceMessageId: String?, now: Long): List<ChatMemoryNote> = gate.withLock {
        applyLocked(ops, sourceMessageId, now)
    }

    private fun applyLocked(ops: List<ChatMemoryOp>, sourceMessageId: String?, now: Long): List<ChatMemoryNote> {
        val plan = planChatMemoryOps(rows.value, ops, sourceMessageId, now, newId)
        val byId = plan.upserts.associateBy { it.id }
        val kept = rows.value.filter { it.id !in plan.deletes }.map { byId[it.id] ?: it }
        rows.value = kept + plan.upserts.filter { up -> kept.none { it.id == up.id } }
        return plan.notes
    }

    override suspend fun undo(memoryId: String, sourceMessageId: String): Boolean = gate.withLock {
        val row = rows.value.firstOrNull { it.id == memoryId && it.sourceMessageId == sourceMessageId } ?: return@withLock false
        rows.value = if (row.previousText == null) {
            rows.value.filterNot { it.id == memoryId }
        } else {
            rows.value.map { if (it.id == memoryId) it.copy(text = row.previousText, sourceMessageId = null, previousText = null) else it }
        }
        true
    }

    override suspend fun edit(memoryId: String, text: String, now: Long): Boolean = gate.withLock {
        val clean = cleanChatMemoryText(text) ?: return@withLock false
        if (rows.value.none { it.id == memoryId }) return@withLock false
        rows.value = rows.value.map {
            if (it.id == memoryId) it.copy(text = clean, updatedAt = now, sourceMessageId = null, previousText = null) else it
        }
        true
    }

    override suspend fun delete(memoryId: String) = gate.withLock {
        rows.value = rows.value.filterNot { it.id == memoryId }
    }

    override suspend fun clear() = gate.withLock {
        rows.value = emptyList()
    }

    override suspend fun summary(): ChatSummary? = stored

    override suspend fun saveSummary(base: ChatSummary?, next: ChatSummary, ops: List<ChatMemoryOp>, now: Long): Boolean = gate.withLock {
        if (stored != base) return@withLock false
        stored = next.copy(text = next.text.take(CHAT_SUMMARY_MAX))
        applyLocked(ops, null, now)
        true
    }

    override suspend fun clearSummary() = gate.withLock {
        stored = null
    }
}
