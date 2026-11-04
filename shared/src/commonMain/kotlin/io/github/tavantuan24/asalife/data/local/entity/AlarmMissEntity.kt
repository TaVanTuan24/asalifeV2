package io.github.tavantuan24.asalife.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    tableName = "alarm_misses",
    primaryKeys = ["alarmId", "scheduledAt"],
    foreignKeys = [
        ForeignKey(
            entity = AlarmEntity::class,
            parentColumns = ["id"],
            childColumns = ["alarmId"],
            onUpdate = ForeignKey.NO_ACTION,
            onDelete = ForeignKey.NO_ACTION,
        ),
    ],
    indices = [
        Index(value = ["alarmId"], name = "index_alarm_misses_alarmId"),
    ],
)
data class AlarmMissEntity(
    val alarmId: String,
    val scheduledAt: Long,
    val notifiedAt: Long,
)
