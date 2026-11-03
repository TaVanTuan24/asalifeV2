package io.github.tavantuan24.asalife.domain.model

import kotlinx.datetime.LocalDate

data class QuestDefinition(
    val id: String,
    val title: String,
    val kind: String,
    val rewardAmount: Long,
    val dailyLimit: Int,
    val enabled: Boolean,
)

data class QuestAttempt(
    val id: String,
    val questId: String,
    val localDate: LocalDate,
    val attempt: Int,
    val status: String,
)

data class DailyQuest(
    val definition: QuestDefinition,
    val attempt: QuestAttempt,
    val claimedCount: Int,
    val earnedAmount: Long,
) {
    val completedToday: Boolean get() = claimedCount > 0
    val limitReached: Boolean get() = claimedCount >= definition.dailyLimit
    val canComplete: Boolean get() = !limitReached && attempt.status == QuestStatus.AVAILABLE
}

object QuestStatus {
    const val AVAILABLE = "AVAILABLE"
    const val CLAIMED = "CLAIMED"
}
