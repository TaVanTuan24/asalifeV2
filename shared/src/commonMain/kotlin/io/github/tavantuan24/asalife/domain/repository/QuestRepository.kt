package io.github.tavantuan24.asalife.domain.repository

import io.github.tavantuan24.asalife.domain.model.CompleteQuestResult
import io.github.tavantuan24.asalife.domain.model.DailyQuest
import io.github.tavantuan24.asalife.domain.model.DayProgress
import io.github.tavantuan24.asalife.domain.time.TimeSnapshot
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.datetime.LocalDate

interface QuestRepository {
    suspend fun prepareDay(userId: String): TimeSnapshot

    fun observeDay(userId: String, date: LocalDate): Flow<List<DailyQuest>>

    /** Stores [PersonalGoal.normalize]d text; blank restores the generic title. */
    suspend fun setPersonalGoal(userId: String, goal: String) = Unit

    /** The 7 local days ending on [today], oldest first, with zero for days with nothing finished. */
    fun observeWeek(userId: String, today: LocalDate): Flow<List<DayProgress>> = flowOf(emptyList())

    suspend fun complete(
        userId: String,
        questId: String,
        displayedDate: LocalDate,
        attemptId: String,
    ): CompleteQuestResult
}
