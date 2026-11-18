package io.github.tavantuan24.asalife.data.local

data class QuestSeed(
    val id: String,
    val title: String,
    val kind: String,
    val rewardAmount: Long,
    val dailyLimit: Int,
)

object QuestSeeds {
    val all: List<QuestSeed> = listOf(
        QuestSeed("wake", "Thức dậy", "WAKE", 30L, 1),
        QuestSeed("start_day", "Bắt đầu ngày làm việc hoặc học tập", "START_DAY", 20L, 1),
        QuestSeed("personal_goal", "Hoàn thành mục tiêu cá nhân", "PERSONAL_GOAL", 50L, 1),
        QuestSeed("focus", "Tập trung 25 phút", "FOCUS", 40L, 1),
    )

    const val DAILY_BUDGET = 140L
    const val FUTURE_FIVE_QUEST_BUDGET = 240L

    val order: List<String> = all.map { it.id }
}
