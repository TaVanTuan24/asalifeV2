package io.github.tavantuan24.asalife.domain.chat

import io.github.tavantuan24.asalife.platform.ChatMessage

const val CHAT_MEMORY_MAX = 30
const val CHAT_MEMORY_TEXT_MAX = 120
const val CHAT_SUMMARY_MAX = 1500

enum class ChatMemoryKind {
    CALL_USER,
    ASA_SELF,
    HABIT,
    LIKE,
    GOAL,
    PEOPLE,
    OTHER;

    /** One row at most: a new one replaces the old. */
    val singleSlot: Boolean get() = this == CALL_USER || this == ASA_SELF

    companion object {
        fun fromStored(value: String?): ChatMemoryKind? = entries.firstOrNull { it.name == value }
    }
}

/** A lasting fact Asa keeps on the phone. [previousText] lets Bỏ restore what an update replaced. */
data class ChatMemory(
    val id: String,
    val kind: ChatMemoryKind,
    val text: String,
    val createdAt: Long,
    val updatedAt: Long,
    val sourceMessageId: String? = null,
    val previousText: String? = null,
)

sealed interface ChatMemoryOp {
    data class Add(val kind: ChatMemoryKind, val text: String) : ChatMemoryOp

    data class Update(val memoryId: String, val text: String) : ChatMemoryOp

    data class Remove(val memoryId: String) : ChatMemoryOp
}

/** What one applied op did, for the note under Asa's reply. */
sealed interface ChatMemoryNote {
    data class Saved(val memoryId: String, val kind: ChatMemoryKind, val text: String) : ChatMemoryNote

    data class Forgot(val text: String) : ChatMemoryNote

    data object Full : ChatMemoryNote
}

/** Everything up to and including the message ([coveredCreatedAt], [coveredId]) is folded into [text]. */
data class ChatSummary(val text: String, val coveredCreatedAt: Long, val coveredId: String)

const val CHAT_HISTORY_TURNS = 20
const val CHAT_HISTORY_TURN_CHARS = 1000
const val CHAT_HISTORY_TOTAL_CHARS = 8000

/** A memory by its short ref (m1…) for one request; the id never leaves the phone. */
data class ChatMemoryRef(val ref: String, val memory: ChatMemory)

fun chatMemoryRefs(memories: List<ChatMemory>): List<ChatMemoryRef> =
    memories.sortedWith(compareBy({ it.createdAt }, { it.id })).take(CHAT_MEMORY_MAX)
        .mapIndexed { index, memory -> ChatMemoryRef("m${index + 1}", memory) }

/** True when [line] comes after the message this summary already covers (always true with no summary). */
fun ChatSummary?.comesBefore(line: ChatMessage): Boolean =
    this == null || line.createdAtEpochMillis > coveredCreatedAt ||
        (line.createdAtEpochMillis == coveredCreatedAt && line.id > coveredId)

/** Chat lines in the order the transcript keeps them (createdAt, then id), user and Asa only. */
fun orderedChatLines(lines: List<ChatMessage>): List<ChatMessage> =
    lines.filter { it.role == "user" || it.role == "assistant" }.sortedWith(compareBy({ it.createdAtEpochMillis }, { it.id }))

/**
 * The turns sent with a message: lines after the summary cursor, without the message being sent
 * (the last user line), newest kept: at most 20, each cut to 1000 chars, 8000 in total.
 */
fun chatHistoryWindow(lines: List<ChatMessage>, summary: ChatSummary?): List<ChatMessage> {
    val ordered = orderedChatLines(lines)
    val prior = if (ordered.lastOrNull()?.role == "user") ordered.dropLast(1) else ordered
    val recent = prior.filter { summary.comesBefore(it) }.takeLast(CHAT_HISTORY_TURNS)
        .map { it.copy(content = it.content.take(CHAT_HISTORY_TURN_CHARS), action = null, memory = emptyList()) }
    val kept = ArrayDeque<ChatMessage>()
    var total = 0
    for (line in recent.asReversed()) {
        if (total + line.content.length > CHAT_HISTORY_TOTAL_CHARS) break
        total += line.content.length
        kept.addFirst(line)
    }
    return kept.toList()
}

fun cleanChatMemoryText(text: String, max: Int = CHAT_MEMORY_TEXT_MAX): String? =
    text.replace(Regex("""\s+"""), " ").trim().take(max).trim().ifEmpty { null }

/** Rows to write and delete for one batch of ops, worked out on a snapshot so every store applies them alike. */
data class ChatMemoryPlan(val upserts: List<ChatMemory>, val deletes: List<String>, val notes: List<ChatMemoryNote>)

fun planChatMemoryOps(
    existing: List<ChatMemory>,
    ops: List<ChatMemoryOp>,
    sourceMessageId: String?,
    now: Long,
    newId: () -> String,
): ChatMemoryPlan {
    val rows = LinkedHashMap<String, ChatMemory>().apply { existing.forEach { put(it.id, it) } }
    val touched = LinkedHashSet<String>()
    val deletes = LinkedHashSet<String>()
    val notes = mutableListOf<ChatMemoryNote>()
    fun update(row: ChatMemory, text: String) {
        val next = row.copy(text = text, updatedAt = now, sourceMessageId = sourceMessageId, previousText = row.text)
        rows[row.id] = next
        touched += row.id
        notes += ChatMemoryNote.Saved(row.id, row.kind, text)
    }
    for (op in ops) {
        when (op) {
            is ChatMemoryOp.Add -> {
                val text = cleanChatMemoryText(op.text) ?: continue
                val slot = if (op.kind.singleSlot) rows.values.firstOrNull { it.kind == op.kind } else null
                when {
                    slot != null -> if (slot.text != text) update(slot, text)
                    rows.size >= CHAT_MEMORY_MAX -> if (ChatMemoryNote.Full !in notes) notes += ChatMemoryNote.Full
                    else -> {
                        val row = ChatMemory(newId(), op.kind, text, now, now, sourceMessageId)
                        rows[row.id] = row
                        touched += row.id
                        notes += ChatMemoryNote.Saved(row.id, row.kind, text)
                    }
                }
            }
            is ChatMemoryOp.Update -> {
                val text = cleanChatMemoryText(op.text) ?: continue
                val row = rows[op.memoryId] ?: continue
                if (row.text != text) update(row, text)
            }
            is ChatMemoryOp.Remove -> {
                val row = rows.remove(op.memoryId) ?: continue
                touched -= row.id
                if (existing.any { it.id == row.id }) deletes += row.id
                notes += ChatMemoryNote.Forgot(row.text)
            }
        }
    }
    return ChatMemoryPlan(touched.mapNotNull { rows[it] }, deletes.toList(), notes)
}
