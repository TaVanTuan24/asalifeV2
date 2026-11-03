package io.github.tavantuan24.asalife.domain.usecase

import io.github.tavantuan24.asalife.domain.model.CompleteQuestResult
import io.github.tavantuan24.asalife.domain.repository.QuestRepository
import kotlinx.datetime.LocalDate

class CompleteQuestUseCase(
    private val questRepository: QuestRepository,
) {
    suspend operator fun invoke(
        userId: String,
        questId: String,
        displayedDate: LocalDate,
        attemptId: String,
    ): CompleteQuestResult = questRepository.complete(userId, questId, displayedDate, attemptId)
}
