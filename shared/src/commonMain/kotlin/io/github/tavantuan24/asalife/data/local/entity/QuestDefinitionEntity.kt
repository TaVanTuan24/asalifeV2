package io.github.tavantuan24.asalife.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "quest_definitions")
data class QuestDefinitionEntity(
    @PrimaryKey val id: String,
    val title: String,
    val kind: String,
    val rewardAmount: Long,
    val dailyLimit: Int,
    val enabled: Boolean,
)
