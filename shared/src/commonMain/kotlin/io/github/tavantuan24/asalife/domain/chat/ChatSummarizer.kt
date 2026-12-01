package io.github.tavantuan24.asalife.domain.chat

import io.github.tavantuan24.asalife.data.remote.ChatMemoryDto
import io.github.tavantuan24.asalife.data.remote.ChatTurnDto
import io.github.tavantuan24.asalife.data.remote.SummarizeReplyDto
import io.github.tavantuan24.asalife.data.remote.SummarizeRequestDto
import io.github.tavantuan24.asalife.data.remote.toOpOrNull
import io.github.tavantuan24.asalife.domain.repository.ChatHistoryStore
import io.github.tavantuan24.asalife.domain.repository.ChatMemoryStore
import kotlinx.coroutines.sync.Mutex

/** Lines that must pile up after the cursor before a fold; the newest [SUMMARY_KEEP_RECENT] always stay as history. */
const val SUMMARY_TRIGGER = 30
const val SUMMARY_KEEP_RECENT = 20
const val SUMMARY_CHUNK = 40
/** With no summary yet, only this many latest lines are folded; older ones stay in the transcript only. */
const val SUMMARY_BACKLOG = 200

/** Folds the oldest unsummarized chat lines into the kept summary, one chunk per call, one call at a time. */
class ChatSummarizer(
    private val history: ChatHistoryStore,
    private val memory: ChatMemoryStore,
    private val remote: suspend (SummarizeRequestDto) -> SummarizeReplyDto?,
    private val clock: () -> Long,
) {
    private val gate = Mutex()

    /** True when a new summary was saved. */
    suspend fun maybeSummarize(): Boolean {
        if (!gate.tryLock()) return false
        try {
            val lines = orderedChatLines(runCatching { history.lines() }.getOrElse { return false })
            val base = memory.summary()
            val after = if (base == null) lines.takeLast(SUMMARY_BACKLOG) else lines.filter { base.comesBefore(it) }
            if (after.size <= SUMMARY_TRIGGER) return false
            val chunk = after.dropLast(SUMMARY_KEEP_RECENT).take(SUMMARY_CHUNK)
            val refs = chatMemoryRefs(memory.list())
            val reply = remote(
                SummarizeRequestDto(
                    installId = runCatching { history.installId() }.getOrElse { return false },
                    summary = base?.text,
                    turns = chunk.map { ChatTurnDto(it.role, it.content.take(CHAT_HISTORY_TURN_CHARS)) },
                    memory = refs.map { ChatMemoryDto(it.ref, it.memory.kind.name, it.memory.text) },
                ),
            ) ?: return false
            val text = reply.summary.trim().take(CHAT_SUMMARY_MAX).ifEmpty { return false }
            val last = chunk.last()
            val ops = reply.memory.orEmpty().mapNotNull { it.toOpOrNull(refs) }
            return memory.saveSummary(base, ChatSummary(text, last.createdAtEpochMillis, last.id), ops, clock())
        } finally {
            gate.unlock()
        }
    }
}
