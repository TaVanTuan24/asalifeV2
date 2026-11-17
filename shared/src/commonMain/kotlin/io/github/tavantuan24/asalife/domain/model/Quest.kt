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
    /** The user's own wording, shown instead of the generic title. Never sent to chat. */
    val customTitle: String? = null,
) {
    val completedToday: Boolean get() = claimedCount > 0
    val limitReached: Boolean get() = claimedCount >= definition.dailyLimit
    val canComplete: Boolean get() = !limitReached && attempt.status == QuestStatus.AVAILABLE
}

/** Tasks finished on one local day, for the look-back card. */
data class DayProgress(val date: LocalDate, val done: Int)

object PersonalGoal {
    const val QUEST_ID = "personal_goal"
    const val MAX_LENGTH = 60

    fun normalize(text: String): String = text.trim().replace(Regex("\\s+"), " ").take(MAX_LENGTH).trim()
}

object QuestStatus {
    const val AVAILABLE = "AVAILABLE"
    const val CLAIMED = "CLAIMED"
}
