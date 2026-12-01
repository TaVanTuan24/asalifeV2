package io.github.tavantuan24.asalife.data.repository

import androidx.room.PooledConnection
import androidx.room.immediateTransaction
import androidx.room.useWriterConnection
import io.github.tavantuan24.asalife.data.local.AsaLifeDatabase
import io.github.tavantuan24.asalife.data.local.entity.ChatMemoryEntity
import io.github.tavantuan24.asalife.domain.chat.CHAT_SUMMARY_MAX
import io.github.tavantuan24.asalife.domain.chat.ChatMemory
import io.github.tavantuan24.asalife.domain.chat.ChatMemoryKind
import io.github.tavantuan24.asalife.domain.chat.ChatMemoryNote
import io.github.tavantuan24.asalife.domain.chat.ChatMemoryOp
import io.github.tavantuan24.asalife.domain.chat.ChatSummary
import io.github.tavantuan24.asalife.domain.chat.cleanChatMemoryText
import io.github.tavantuan24.asalife.domain.chat.planChatMemoryOps
import io.github.tavantuan24.asalife.domain.repository.ChatMemoryStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomChatMemoryStore(
    private val database: AsaLifeDatabase,
    private val newId: () -> String,
) : ChatMemoryStore {
    override fun observe(): Flow<List<ChatMemory>> =
        database.chatMemoryDao().observe().map { rows -> rows.mapNotNull { it.toDomain() } }

    override suspend fun list(): List<ChatMemory> = database.chatMemoryDao().all().mapNotNull { it.toDomain() }

    override suspend fun apply(ops: List<ChatMemoryOp>, sourceMessageId: String?, now: Long): List<ChatMemoryNote> =
        database.useWriterConnection { connection ->
            connection.immediateTransaction { applyOps(ops, sourceMessageId, now) }
        }

    override suspend fun undo(memoryId: String, sourceMessageId: String): Boolean =
        database.useWriterConnection { connection ->
            connection.immediateTransaction {
                val row = readRows().firstOrNull { it.id == memoryId && it.sourceMessageId == sourceMessageId }
                when {
                    row == null -> false
                    row.previousText == null -> {
                        deleteRow(memoryId)
                        true
                    }
                    else -> {
                        writeRow(row.copy(text = row.previousText, sourceMessageId = null, previousText = null))
                        true
                    }
                }
            }
        }

    override suspend fun edit(memoryId: String, text: String, now: Long): Boolean {
        val clean = cleanChatMemoryText(text) ?: return false
        return database.useWriterConnection { connection ->
            connection.immediateTransaction {
                val row = readRows().firstOrNull { it.id == memoryId } ?: return@immediateTransaction false
                writeRow(row.copy(text = clean, updatedAt = now, sourceMessageId = null, previousText = null))
                true
            }
        }
    }

    override suspend fun delete(memoryId: String) = database.chatMemoryDao().delete(memoryId)

    override suspend fun clear() = database.chatMemoryDao().clear()

    override suspend fun summary(): ChatSummary? =
        database.chatMemoryDao().summary()?.let { ChatSummary(it.text, it.coveredCreatedAt, it.coveredId) }

    override suspend fun saveSummary(base: ChatSummary?, next: ChatSummary, ops: List<ChatMemoryOp>, now: Long): Boolean =
        database.useWriterConnection { connection ->
            connection.immediateTransaction {
                if (readSummary() != base) return@immediateTransaction false
                // Same transaction as a history clear would take: never save a summary of deleted lines.
                val covered = usePrepared("SELECT 1 FROM chat_messages WHERE id = ?") { statement ->
                    statement.bindText(1, next.coveredId)
                    statement.step()
                }
                if (!covered) return@immediateTransaction false
                usePrepared(
                    "INSERT OR REPLACE INTO chat_summary (id, text, coveredCreatedAt, coveredId, updatedAt) VALUES (1, ?, ?, ?, ?)",
                ) { statement ->
                    statement.bindText(1, next.text.take(CHAT_SUMMARY_MAX))
                    statement.bindLong(2, next.coveredCreatedAt)
                    statement.bindText(3, next.coveredId)
                    statement.bindLong(4, now)
                    statement.step()
                }
                applyOps(ops, null, now)
                true
            }
        }

    override suspend fun clearSummary() = database.chatMemoryDao().clearSummary()

    private suspend fun PooledConnection.applyOps(ops: List<ChatMemoryOp>, sourceMessageId: String?, now: Long): List<ChatMemoryNote> {
        val plan = planChatMemoryOps(readRows(), ops, sourceMessageId, now, newId)
        plan.deletes.forEach { deleteRow(it) }
        plan.upserts.forEach { writeRow(it) }
        return plan.notes
    }

    private suspend fun PooledConnection.readRows(): List<ChatMemory> =
        usePrepared(
            "SELECT id, kind, text, createdAt, updatedAt, sourceMessageId, previousText FROM chat_memories ORDER BY createdAt ASC, id ASC",
        ) { statement ->
            buildList {
                while (statement.step()) {
                    val kind = ChatMemoryKind.fromStored(statement.getText(1)) ?: continue
                    add(
                        ChatMemory(
                            id = statement.getText(0),
                            kind = kind,
                            text = statement.getText(2),
                            createdAt = statement.getLong(3),
                            updatedAt = statement.getLong(4),
                            sourceMessageId = if (statement.isNull(5)) null else statement.getText(5),
                            previousText = if (statement.isNull(6)) null else statement.getText(6),
                        ),
                    )
                }
            }
        }

    private suspend fun PooledConnection.readSummary(): ChatSummary? =
        usePrepared("SELECT text, coveredCreatedAt, coveredId FROM chat_summary WHERE id = 1") { statement ->
            if (statement.step()) ChatSummary(statement.getText(0), statement.getLong(1), statement.getText(2)) else null
        }

    private suspend fun PooledConnection.writeRow(row: ChatMemory) {
        usePrepared(
            "INSERT OR REPLACE INTO chat_memories (id, kind, text, createdAt, updatedAt, sourceMessageId, previousText) VALUES (?, ?, ?, ?, ?, ?, ?)",
        ) { statement ->
            statement.bindText(1, row.id)
            statement.bindText(2, row.kind.name)
            statement.bindText(3, row.text)
            statement.bindLong(4, row.createdAt)
            statement.bindLong(5, row.updatedAt)
            row.sourceMessageId?.let { statement.bindText(6, it) } ?: statement.bindNull(6)
            row.previousText?.let { statement.bindText(7, it) } ?: statement.bindNull(7)
            statement.step()
        }
    }

    private suspend fun PooledConnection.deleteRow(id: String) {
        usePrepared("DELETE FROM chat_memories WHERE id = ?") { statement ->
            statement.bindText(1, id)
            statement.step()
        }
    }
}

private fun ChatMemoryEntity.toDomain(): ChatMemory? {
    val kind = ChatMemoryKind.fromStored(kind) ?: return null
    return ChatMemory(id, kind, text, createdAt, updatedAt, sourceMessageId, previousText)
}
