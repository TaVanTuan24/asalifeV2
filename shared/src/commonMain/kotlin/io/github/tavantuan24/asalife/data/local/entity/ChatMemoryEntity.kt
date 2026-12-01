package io.github.tavantuan24.asalife.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "chat_memories")
data class ChatMemoryEntity(
    @PrimaryKey val id: String,
    val kind: String,
    val text: String,
    val createdAt: Long,
    val updatedAt: Long,
    val sourceMessageId: String?,
    val previousText: String?,
)
