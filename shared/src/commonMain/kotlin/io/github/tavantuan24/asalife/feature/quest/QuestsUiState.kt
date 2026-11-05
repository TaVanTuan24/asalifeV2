package io.github.tavantuan24.asalife.feature.quest

import io.github.tavantuan24.asalife.domain.model.CompleteQuestResult
import io.github.tavantuan24.asalife.domain.model.DailyQuest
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
        val earnedToday: Long = dailyEarned,
        val maxToday: Long = dailyMaximum,
    ) : QuestsUiState
}

object QuestMessages {
    const val ACTION_ERROR = "Chưa thể hoàn tất thao tác. Vui lòng thử lại."

    fun forResult(result: CompleteQuestResult): String = when (result) {
        is CompleteQuestResult.Awarded -> "Bạn nhận được ${result.amount} xu."
        is CompleteQuestResult.AlreadyClaimed -> "Bạn đã nhận thưởng nhiệm vụ này hôm nay."
        CompleteQuestResult.DailyLimitReached -> "Bạn đã nhận thưởng nhiệm vụ này hôm nay."
        CompleteQuestResult.DayChanged -> "Ngày đã thay đổi. Danh sách nhiệm vụ đã được làm mới."
        CompleteQuestResult.InvalidQuest -> ACTION_ERROR
        CompleteQuestResult.InvalidAttempt -> ACTION_ERROR
    }
}
