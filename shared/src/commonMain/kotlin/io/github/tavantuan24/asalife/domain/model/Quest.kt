package io.github.tavantuan24.asalife.domain.model

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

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

/**
 * Days in a row with at least one finished task. A day with nothing done yet keeps
 * yesterday's run, so today is never shown as lost; nothing is rewarded or taken away.
 */
data class DayStreak(val current: Int, val best: Int) {
    companion object {
        val NONE = DayStreak(0, 0)

        /** [days]: local days with a finished task, any order; days after [today] are ignored. */
        fun from(days: Collection<LocalDate>, today: LocalDate): DayStreak {
            val sorted = days.filter { it <= today }.distinct().sorted()
            if (sorted.isEmpty()) return NONE
            var best = 0
            var run = 0
            var previous: LocalDate? = null
            for (day in sorted) {
                run = if (previous != null && previous.plus(1, DateTimeUnit.DAY) == day) run + 1 else 1
                best = maxOf(best, run)
                previous = day
            }
            val last = sorted.last()
            val current = if (last == today || last.plus(1, DateTimeUnit.DAY) == today) run else 0
            return DayStreak(current, best)
        }
    }
}

object PersonalGoal {
    const val QUEST_ID = "personal_goal"
    const val MAX_LENGTH = 60

    fun normalize(text: String): String = text.trim().replace(Regex("\\s+"), " ").take(MAX_LENGTH).trim()
}

object QuestStatus {
    const val AVAILABLE = "AVAILABLE"
    const val CLAIMED = "CLAIMED"
}
