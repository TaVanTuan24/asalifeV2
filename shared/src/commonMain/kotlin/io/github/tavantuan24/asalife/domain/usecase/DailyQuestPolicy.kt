package io.github.tavantuan24.asalife.domain.usecase

import io.github.tavantuan24.asalife.domain.model.QuestDefinition
import io.github.tavantuan24.asalife.domain.time.TimeSnapshot
import kotlin.time.Instant
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.plus

object DailyQuestPolicy {
    const val DAILY_REWARD_BUDGET = 140L
    const val FUTURE_FIVE_QUEST_DAILY_BUDGET = 240L
    const val ATTEMPT = 1

    val seededQuests: List<QuestDefinition> = listOf(
        QuestDefinition("wake", "Thức dậy", "WAKE", 30L, 1, true),
        QuestDefinition("start_day", "Bắt đầu ngày làm việc hoặc học tập", "START_DAY", 20L, 1, true),
        QuestDefinition("personal_goal", "Hoàn thành mục tiêu cá nhân", "PERSONAL_GOAL", 50L, 1, true),
        QuestDefinition("focus", "Tập trung 25 phút", "FOCUS", 40L, 1, true),
    )

    fun rewardKey(userId: String, questId: String, localDate: LocalDate, attempt: Int): String =
        "reward:$userId:$questId:$localDate:$attempt"

    fun purchaseKey(userId: String, operationId: String): String =
        "purchase:$userId:$operationId"

    fun nextLocalMidnight(snapshot: TimeSnapshot): Instant =
        snapshot.localDate.plus(1, DateTimeUnit.DAY).atStartOfDayIn(snapshot.zone)

    fun displayOrder(questId: String): Int = when (questId) {
        "wake" -> 0
        "start_day" -> 1
        "personal_goal" -> 2
        "focus" -> 3
        else -> 100
    }
}
