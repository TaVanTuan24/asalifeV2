package io.github.tavantuan24.asalife.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/** A single row (id 1): the summary of every chat line up to the cursor. */
@Entity(tableName = "chat_summary")
data class ChatSummaryEntity(
    @PrimaryKey val id: Int,
    val text: String,
    val coveredCreatedAt: Long,
    val coveredId: String,
    val updatedAt: Long,
)
