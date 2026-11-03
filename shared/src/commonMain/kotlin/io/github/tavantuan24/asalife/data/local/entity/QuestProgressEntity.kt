package io.github.tavantuan24.asalife.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "quest_progress",
    foreignKeys = [
        ForeignKey(
            entity = UserProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["userId"],
            onUpdate = ForeignKey.NO_ACTION,
            onDelete = ForeignKey.NO_ACTION,
        ),
        ForeignKey(
            entity = QuestDefinitionEntity::class,
            parentColumns = ["id"],
            childColumns = ["questId"],
            onUpdate = ForeignKey.NO_ACTION,
            onDelete = ForeignKey.NO_ACTION,
        ),
    ],
    indices = [
        Index(
            value = ["userId", "questId", "localDate", "attempt"],
            unique = true,
            name = "index_quest_progress_userId_questId_localDate_attempt",
        ),
        Index(value = ["questId"], name = "index_quest_progress_questId"),
        Index(value = ["userId", "localDate"], name = "index_quest_progress_userId_localDate"),
    ],
)
data class QuestProgressEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val questId: String,
    val localDate: String,
    val attempt: Int,
    val zoneAtStart: String,
    val status: String,
    val elapsedMillis: Long,
    val runningSinceElapsedMillis: Long?,
    val bootSessionId: String?,
    val updatedAt: Long,
)
