package io.github.tavantuan24.asalife.data.remote

import io.github.tavantuan24.asalife.domain.chat.CHAT_HISTORY_TURN_CHARS
import io.github.tavantuan24.asalife.domain.chat.CHAT_SUMMARY_MAX
import io.github.tavantuan24.asalife.domain.chat.ChatSummary
import io.github.tavantuan24.asalife.domain.chat.chatMemoryRefs
import io.github.tavantuan24.asalife.domain.chat.comesBefore
import io.github.tavantuan24.asalife.domain.chat.orderedChatLines
import io.github.tavantuan24.asalife.domain.repository.ChatHistoryStore
import io.github.tavantuan24.asalife.domain.repository.ChatMemoryStore
import kotlinx.coroutines.sync.Mutex
import kotlinx.serialization.json.Json
import io.github.tavantuan24.asalife.domain.chat.ChatSummaryFolder

/** Lines that must pile up after the cursor before a fold; the newest [SUMMARY_KEEP_RECENT] always stay as history. */
const val SUMMARY_TRIGGER = 30
const val SUMMARY_KEEP_RECENT = 20
const val SUMMARY_CHUNK = 40
/** With no summary yet, only this many latest lines are folded; older ones stay in the transcript only. */
const val SUMMARY_BACKLOG = 200
/** Bytes a fold request may take; the server rejects bodies over 64 KiB. */
const val SUMMARIZE_BODY_MAX = 56_000

/** Folds the oldest unsummarized chat lines into the kept summary, one chunk per call, one call at a time. */
private val bodyJson = Json { explicitNulls = false }

private fun bodyBytes(request: SummarizeRequestDto): Int =
    bodyJson.encodeToString(SummarizeRequestDto.serializer(), request).encodeToByteArray().size

class ChatSummarizer(
    private val history: ChatHistoryStore,
    private val memory: ChatMemoryStore,
    private val remote: suspend (SummarizeRequestDto) -> SummarizeReplyDto?,
    private val clock: () -> Long,
) : ChatSummaryFolder {
    private val gate = Mutex()

    /** True when a new summary was saved. */
    override suspend fun maybeSummarize(): Boolean {
        if (!gate.tryLock()) return false
        try {
            val lines = orderedChatLines(runCatching { history.lines() }.getOrElse { return false })
            val base = memory.summary()
            val after = if (base == null) lines.takeLast(SUMMARY_BACKLOG) else lines.filter { base.comesBefore(it) }
            if (after.size <= SUMMARY_TRIGGER) return false
            var chunk = after.dropLast(SUMMARY_KEEP_RECENT).take(SUMMARY_CHUNK)
            val refs = chatMemoryRefs(memory.list())
            val installId = runCatching { history.installId() }.getOrElse { return false }
            fun request() = SummarizeRequestDto(
                installId = installId,
                summary = base?.text,
                turns = chunk.map { ChatTurnDto(it.role, it.content.take(CHAT_HISTORY_TURN_CHARS)) },
                memory = refs.map { ChatMemoryDto(it.ref, it.memory.kind.name, it.memory.text) },
            )
            // Wide characters can push 40 turns past the server's body cap; a rejected fold would repeat forever.
            var body = request()
            while (chunk.size > 1 && bodyBytes(body) > SUMMARIZE_BODY_MAX) {
                chunk = chunk.dropLast(1)
                body = request()
            }
            val reply = remote(body) ?: return false
            // History may have been cleared while the call ran; a summary of deleted lines must not come back.
            if (runCatching { history.lines() }.getOrElse { return false }.none { it.id == chunk.last().id }) return false
            val text = reply.summary.trim().take(CHAT_SUMMARY_MAX).ifEmpty { return false }
            val last = chunk.last()
            val ops = reply.memory.orEmpty().mapNotNull { it.toOpOrNull(refs) }
            return memory.saveSummary(base, ChatSummary(text, last.createdAtEpochMillis, last.id), ops, clock())
        } finally {
            gate.unlock()
        }
    }
}
