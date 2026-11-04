package io.github.tavantuan24.asalife.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "alarm_reward_claims",
    foreignKeys = [
        ForeignKey(
            entity = UserProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["userId"],
            onUpdate = ForeignKey.NO_ACTION,
            onDelete = ForeignKey.NO_ACTION,
        ),
    ],
    indices = [
        Index(value = ["userId"], name = "index_alarm_reward_claims_userId"),
    ],
)
data class AlarmRewardClaimEntity(
    @PrimaryKey val claimKey: String,
    val userId: String,
    val localDate: String,
    val sessionId: String,
    val transactionId: String,
    val createdAt: Long,
)
