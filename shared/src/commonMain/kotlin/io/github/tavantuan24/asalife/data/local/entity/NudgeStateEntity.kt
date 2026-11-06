package io.github.tavantuan24.asalife.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey

@Entity(
    tableName = "nudge_state",
    foreignKeys = [
        ForeignKey(
            entity = UserProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["userId"],
            onUpdate = ForeignKey.NO_ACTION,
            onDelete = ForeignKey.NO_ACTION,
        ),
    ],
)
data class NudgeStateEntity(
    @PrimaryKey val userId: String,
    val lastWaterAt: Long,
    val lastLunchAt: Long,
    val lastEodAt: Long,
    val weekWindowStart: Long,
    val weekCount: Int,
)
