package io.github.tavantuan24.asalife.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "alarms",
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
        Index(value = ["userId"], name = "index_alarms_userId"),
    ],
)
data class AlarmEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val label: String,
    val hour: Int,
    val minute: Int,
    val weekdays: Int,
    val enabled: Boolean,
    val speechAssetKey: String,
    val createdAt: Long,
    val createdOrEditedAt: Long,
    val scheduledTriggerAt: Long?,
    @ColumnInfo(defaultValue = "0")
    val dismissChallenge: Boolean = false,
    @ColumnInfo(defaultValue = "0")
    val asaWakeUp: Boolean = false,
    @ColumnInfo(defaultValue = "''")
    val weatherCity: String = "",
)
