package io.github.tavantuan24.asalife.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "alarm_sessions",
    foreignKeys = [
        ForeignKey(
            entity = UserProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["userId"],
            onUpdate = ForeignKey.NO_ACTION,
            onDelete = ForeignKey.NO_ACTION,
        ),
        ForeignKey(
            entity = AlarmEntity::class,
            parentColumns = ["id"],
            childColumns = ["alarmId"],
            onUpdate = ForeignKey.NO_ACTION,
            onDelete = ForeignKey.NO_ACTION,
        ),
    ],
    indices = [
        Index(value = ["alarmId"], name = "index_alarm_sessions_alarmId"),
        Index(value = ["userId"], name = "index_alarm_sessions_userId"),
    ],
)
data class AlarmSessionEntity(
    @PrimaryKey val sessionId: String,
    val alarmId: String,
    val userId: String,
    val scheduledAt: Long,
    val phase: String,
    val snoozeCount: Int,
    val ringStartedAt: Long,
    val snoozeUntil: Long?,
    val systemTriggered: Boolean,
    val createdOrEditedAt: Long,
    val rewardClaimed: Boolean,
    val updatedAt: Long,
)
