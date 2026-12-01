package io.github.tavantuan24.asalife.domain.chat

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
