package io.github.tavantuan24.asalife.data.local.dao

data class QuestDayRow(
    val questId: String,
    val title: String,
    val kind: String,
    val rewardAmount: Long,
    val dailyLimit: Int,
    val enabled: Boolean,
    val attemptId: String,
    val localDate: String,
    val attempt: Int,
    val status: String,
    val claimedCount: Int,
    val earnedAmount: Long,
)
