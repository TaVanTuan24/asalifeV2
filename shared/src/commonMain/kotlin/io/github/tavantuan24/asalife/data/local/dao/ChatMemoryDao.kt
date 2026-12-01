package io.github.tavantuan24.asalife.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import io.github.tavantuan24.asalife.data.local.entity.ChatMemoryEntity
import io.github.tavantuan24.asalife.data.local.entity.ChatSummaryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ChatMemoryDao {
    @Query("SELECT * FROM chat_memories ORDER BY createdAt ASC, id ASC")
    fun observe(): Flow<List<ChatMemoryEntity>>

    @Query("SELECT * FROM chat_memories ORDER BY createdAt ASC, id ASC")
    suspend fun all(): List<ChatMemoryEntity>

    @Query("DELETE FROM chat_memories WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM chat_memories")
    suspend fun clear()

    @Query("SELECT * FROM chat_summary WHERE id = 1")
    suspend fun summary(): ChatSummaryEntity?

    @Query("DELETE FROM chat_summary")
    suspend fun clearSummary()
}
