package io.github.tavantuan24.asalife.data.repository

import io.github.tavantuan24.asalife.data.local.AsaLifeDatabase
import io.github.tavantuan24.asalife.data.local.canCredit
import io.github.tavantuan24.asalife.data.local.dao.QuestDayRow
import io.github.tavantuan24.asalife.data.local.entity.QuestProgressEntity
import io.github.tavantuan24.asalife.data.local.entity.WalletTransactionEntity
import io.github.tavantuan24.asalife.data.local.inImmediate
import io.github.tavantuan24.asalife.data.local.isUniqueConstraint
import io.github.tavantuan24.asalife.domain.model.CompleteQuestResult
import io.github.tavantuan24.asalife.domain.model.DailyQuest
import io.github.tavantuan24.asalife.domain.model.DayProgress
import io.github.tavantuan24.asalife.domain.model.DayStreak
import io.github.tavantuan24.asalife.domain.model.PersonalGoal
import io.github.tavantuan24.asalife.domain.model.QuestAttempt
import io.github.tavantuan24.asalife.domain.model.QuestDefinition
import io.github.tavantuan24.asalife.domain.model.QuestStatus
import io.github.tavantuan24.asalife.domain.repository.QuestRepository
import io.github.tavantuan24.asalife.domain.time.TimeEnvironment
import io.github.tavantuan24.asalife.domain.time.TimeSnapshot
import io.github.tavantuan24.asalife.domain.usecase.DailyQuestPolicy
import kotlin.coroutines.cancellation.CancellationException
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.minus
import kotlinx.datetime.LocalDate

class RoomQuestRepository(
    private val database: AsaLifeDatabase,
    private val time: TimeEnvironment,
) : QuestRepository {
    override suspend fun prepareDay(userId: String): TimeSnapshot =
        database.inImmediate {
            val snapshot = time.snapshot()
            val date = snapshot.localDate.toString()
            val now = snapshot.instant.toEpochMilliseconds()
            database.questDao().enabledDefinitions().forEach { definition ->
                val existing = database.questDao().findAttemptByKey(
                    userId = userId,
                    questId = definition.id,
                    localDate = date,
                    attempt = DailyQuestPolicy.ATTEMPT,
                )
                if (existing == null) {
                    database.questDao().insertProgress(
                        QuestProgressEntity(
                            id = newId(),
                            userId = userId,
                            questId = definition.id,
                            localDate = date,
                            attempt = DailyQuestPolicy.ATTEMPT,
                            zoneAtStart = snapshot.zone.id,
                            status = QuestStatus.AVAILABLE,
                            elapsedMillis = 0L,
                            runningSinceElapsedMillis = null,
                            bootSessionId = null,
                            updatedAt = now,
                        ),
                    )
                }
            }
            snapshot
        }

    override fun observeDay(userId: String, date: LocalDate): Flow<List<DailyQuest>> =
        combine(
            database.questDao().observeDay(userId, date.toString()),
            database.settingsDao().observePersonalGoal(userId),
        ) { rows, goal ->
            val custom = goal?.takeIf { it.isNotBlank() }
            rows.map { row ->
                val quest = row.toDailyQuest()
                if (quest.definition.id == PersonalGoal.QUEST_ID) quest.copy(customTitle = custom) else quest
            }.sortedBy { DailyQuestPolicy.displayOrder(it.definition.id) }
        }

    override fun observeWeek(userId: String, today: LocalDate): Flow<List<DayProgress>> {
        val days = (6 downTo 0).map { today.minus(it, DateTimeUnit.DAY) }
        return database.questDao().observeClaimedByDay(userId, days.first().toString(), today.toString()).map { rows ->
            val done = rows.associate { it.localDate to it.done }
            days.map { DayProgress(it, done[it.toString()] ?: 0) }
        }
    }

    override fun observeStreak(userId: String, today: LocalDate): Flow<DayStreak> =
        database.questDao().observeClaimedDates(userId, today.toString()).map { rows ->
            DayStreak.from(rows.map(LocalDate::parse), today)
        }

    override suspend fun setPersonalGoal(userId: String, goal: String) {
        database.settingsDao().setPersonalGoal(userId, PersonalGoal.normalize(goal))
    }

    override suspend fun complete(
        userId: String,
        questId: String,
        displayedDate: LocalDate,
        attemptId: String,
    ): CompleteQuestResult {
        val key = DailyQuestPolicy.rewardKey(userId, questId, displayedDate, DailyQuestPolicy.ATTEMPT)
        return try {
            database.inImmediate {
                completeLocked(userId, questId, displayedDate, attemptId)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            if (!error.isUniqueConstraint()) throw error
            reconcileReward(key, userId, questId, displayedDate, attemptId)
        }
    }

    @OptIn(ExperimentalUuidApi::class)
    private suspend fun completeLocked(
        userId: String,
        questId: String,
        displayedDate: LocalDate,
        attemptId: String,
    ): CompleteQuestResult {
        val snapshot = time.snapshot()
        if (snapshot.localDate != displayedDate) {
            return CompleteQuestResult.DayChanged
        }
        val definition = database.questDao().findDefinition(questId)
            ?: return CompleteQuestResult.InvalidQuest
        if (!definition.enabled || definition.rewardAmount <= 0L || definition.dailyLimit <= 0) {
            return CompleteQuestResult.InvalidQuest
        }
        val attempt = database.questDao().findAttempt(attemptId)
            ?: return CompleteQuestResult.InvalidAttempt
        val dateText = displayedDate.toString()
        if (
            attempt.userId != userId ||
            attempt.questId != questId ||
            attempt.localDate != dateText ||
            attempt.attempt != DailyQuestPolicy.ATTEMPT
        ) {
            return CompleteQuestResult.InvalidAttempt
        }
        val key = DailyQuestPolicy.rewardKey(userId, questId, displayedDate, DailyQuestPolicy.ATTEMPT)
        val existing = database.walletDao().findByIdempotencyKey(key)
        if (existing != null) {
            if (rewardMatches(existing, userId, questId, dateText, attempt.id, definition.rewardAmount) &&
                attempt.status == QuestStatus.CLAIMED
            ) {
                return CompleteQuestResult.AlreadyClaimed(existing.id)
            }
            error("Reward key does not match the stored claim")
        }
        val claimed = database.questDao().claimedCount(userId, questId, dateText)
        if (claimed >= definition.dailyLimit) {
            return CompleteQuestResult.DailyLimitReached
        }
        if (attempt.status != QuestStatus.AVAILABLE) {
            return CompleteQuestResult.InvalidAttempt
        }
        val balance = database.walletDao().balance(userId)
        if (!balance.canCredit(definition.rewardAmount)) {
            error("Reward would overflow the ledger")
        }
        val transactionId = Uuid.random().toString()
        val now = snapshot.instant.toEpochMilliseconds()
        database.walletDao().insert(
            WalletTransactionEntity(
                id = transactionId,
                userId = userId,
                type = REWARD_TYPE,
                amountSigned = definition.rewardAmount,
                sourceType = QUEST_SOURCE,
                sourceId = attempt.id,
                createdAt = now,
                idempotencyKey = key,
                questId = questId,
                localDate = dateText,
                attempt = DailyQuestPolicy.ATTEMPT,
                zoneAtAward = snapshot.zone.id,
            ),
        )
        val updated = database.questDao().markClaimed(attempt.id, now)
        check(updated == 1) { "Claim was not applied" }
        return CompleteQuestResult.Awarded(transactionId, definition.rewardAmount)
    }

    private suspend fun reconcileReward(
        key: String,
        userId: String,
        questId: String,
        displayedDate: LocalDate,
        attemptId: String,
    ): CompleteQuestResult {
        val existing = database.walletDao().findByIdempotencyKey(key)
            ?: error("Unique reward conflict could not be reconciled")
        val attempt = database.questDao().findAttempt(attemptId)
        val definition = database.questDao().findDefinition(questId)
        if (
            attempt != null &&
            definition != null &&
            attempt.status == QuestStatus.CLAIMED &&
            rewardMatches(existing, userId, questId, displayedDate.toString(), attempt.id, definition.rewardAmount)
        ) {
            return CompleteQuestResult.AlreadyClaimed(existing.id)
        }
        error("Unique reward conflict could not be reconciled")
    }

    private fun rewardMatches(
        existing: WalletTransactionEntity,
        userId: String,
        questId: String,
        dateText: String,
        attemptId: String,
        amount: Long,
    ): Boolean =
        existing.userId == userId &&
            existing.type == REWARD_TYPE &&
            existing.amountSigned == amount &&
            existing.sourceType == QUEST_SOURCE &&
            existing.sourceId == attemptId &&
            existing.questId == questId &&
            existing.localDate == dateText &&
            existing.attempt == DailyQuestPolicy.ATTEMPT

    @OptIn(ExperimentalUuidApi::class)
    private fun newId(): String = Uuid.random().toString()

    private fun QuestDayRow.toDailyQuest(): DailyQuest {
        val date = LocalDate.parse(localDate)
        return DailyQuest(
            definition = QuestDefinition(
                id = questId,
                title = title,
                kind = kind,
                rewardAmount = rewardAmount,
                dailyLimit = dailyLimit,
                enabled = enabled,
            ),
            attempt = QuestAttempt(
                id = attemptId,
                questId = questId,
                localDate = date,
                attempt = attempt,
                status = status,
            ),
            claimedCount = claimedCount,
            earnedAmount = earnedAmount,
        )
    }

    private companion object {
        const val REWARD_TYPE = "REWARD"
        const val QUEST_SOURCE = "QUEST"
    }
}
