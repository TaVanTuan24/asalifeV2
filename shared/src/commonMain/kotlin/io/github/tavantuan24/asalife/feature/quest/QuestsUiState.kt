package io.github.tavantuan24.asalife.feature.quest

import io.github.tavantuan24.asalife.domain.model.CompleteQuestResult
import io.github.tavantuan24.asalife.domain.model.DailyQuest
import io.github.tavantuan24.asalife.domain.model.DayProgress
import io.github.tavantuan24.asalife.domain.model.DayStreak
import kotlinx.datetime.LocalDate

sealed interface QuestsUiState {
    data object Loading : QuestsUiState

    data object Empty : QuestsUiState

    data object Error : QuestsUiState

    data class Content(
        val date: LocalDate,
        val zoneId: String,
        val balance: Long,
        val dailyEarned: Long,
        val dailyMaximum: Long,
        val quests: List<DailyQuest>,
        val busyQuestId: String?,
        val message: String?,
        val actionErrorQuestId: String? = null,
        val earnedToday: Long = dailyEarned,
        val maxToday: Long = dailyMaximum,
        /** Last 7 days, oldest first. Empty hides the look-back card. */
        val week: List<DayProgress> = emptyList(),
        val streak: DayStreak = DayStreak.NONE,
        /** The latest personal-goal write. The editor closes only on its own confirmed success. */
        val goalSave: GoalSave? = null,
    ) : QuestsUiState
}

/** One personal-goal write. [request] tells a newer save from an older one that finishes late. */
data class GoalSave(val request: Int, val text: String, val status: GoalSaveStatus)

enum class GoalSaveStatus { SAVING, FAILED, SAVED }

object QuestMessages {
    const val ACTION_ERROR = "Chưa lưu được. Thử lại nhé."
    const val DONE = "Đã xong hôm nay"
    const val DAY_CHANGED = "Sang ngày mới rồi. Việc nhỏ đã được làm mới."

    fun forResult(result: CompleteQuestResult): String = when (result) {
        is CompleteQuestResult.Awarded -> "Xong rồi · +${result.amount} xu"
        is CompleteQuestResult.AlreadyClaimed -> DONE
        CompleteQuestResult.DailyLimitReached -> DONE
        CompleteQuestResult.DayChanged -> DAY_CHANGED
        CompleteQuestResult.InvalidQuest -> ACTION_ERROR
        CompleteQuestResult.InvalidAttempt -> ACTION_ERROR
    }

    fun isCommandError(result: CompleteQuestResult): Boolean = when (result) {
        CompleteQuestResult.InvalidQuest, CompleteQuestResult.InvalidAttempt -> true
        else -> false
    }
}
