package io.github.tavantuan24.asalife.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "schedule_rules",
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
        Index(value = ["userId"], name = "index_schedule_rules_userId"),
    ],
)
data class ScheduleRuleEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val title: String,
    val category: String,
    val weekdaysMask: Int,
    val startMinute: Int,
    val endMinute: Int,
    val localDate: String?,
    val exceptionDates: String,
    val createdAt: Long,
)
