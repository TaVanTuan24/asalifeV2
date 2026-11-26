package io.github.tavantuan24.asalife.data.repository

import io.github.tavantuan24.asalife.data.local.AsaLifeDatabase
import io.github.tavantuan24.asalife.data.local.canCredit
import io.github.tavantuan24.asalife.data.local.entity.AlarmEntity
import io.github.tavantuan24.asalife.data.local.entity.AlarmMissEntity
import io.github.tavantuan24.asalife.data.local.entity.AlarmRewardClaimEntity
import io.github.tavantuan24.asalife.data.local.entity.AlarmSessionEntity
import io.github.tavantuan24.asalife.data.local.entity.QuestProgressEntity
import io.github.tavantuan24.asalife.data.local.entity.WalletTransactionEntity
import io.github.tavantuan24.asalife.data.local.inImmediate
import io.github.tavantuan24.asalife.domain.alarm.AlarmLimits
import io.github.tavantuan24.asalife.domain.alarm.AlarmPhase
import io.github.tavantuan24.asalife.domain.alarm.AlarmRewardDenial
import io.github.tavantuan24.asalife.domain.alarm.AlarmRewardPolicy
import io.github.tavantuan24.asalife.domain.alarm.AlarmSession
import io.github.tavantuan24.asalife.domain.alarm.AlarmSessionStateMachine
import io.github.tavantuan24.asalife.domain.alarm.AlarmTransition
import io.github.tavantuan24.asalife.domain.alarm.ClaimAlarmRewardResult
import io.github.tavantuan24.asalife.domain.alarm.MissedAlarmDetector
import io.github.tavantuan24.asalife.domain.alarm.NextTriggerCalculator
import io.github.tavantuan24.asalife.domain.model.Alarm
import io.github.tavantuan24.asalife.domain.model.AlarmDraft
import io.github.tavantuan24.asalife.domain.model.AsaWakeUp
import io.github.tavantuan24.asalife.domain.model.CompleteQuestResult
import io.github.tavantuan24.asalife.domain.model.QuestStatus
import io.github.tavantuan24.asalife.domain.model.SaveAlarmResult
import io.github.tavantuan24.asalife.domain.repository.AlarmRepository
import io.github.tavantuan24.asalife.domain.repository.RescheduleReport
import io.github.tavantuan24.asalife.domain.time.TimeEnvironment
import io.github.tavantuan24.asalife.domain.time.TimeSnapshot
import io.github.tavantuan24.asalife.domain.usecase.DailyQuestPolicy
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.LocalDate
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

class RoomAlarmRepository(
    private val database: AsaLifeDatabase,
    private val time: TimeEnvironment,
) : AlarmRepository {
    override fun observe(): Flow<List<Alarm>> = flow {
        val userId = database.profileDao().findProfile()?.id
        if (userId == null) {
            emit(emptyList())
        } else {
            emitAll(database.alarmDao().observe(userId).map { rows -> rows.map { it.toDomain() } })
        }
    }

    override suspend fun list(): List<Alarm> {
        val userId = database.profileDao().findProfile()?.id ?: return emptyList()
        return database.alarmDao().list(userId).map { it.toDomain() }
    }

    override suspend fun count(): Int {
        val userId = database.profileDao().findProfile()?.id ?: return 0
        return database.alarmDao().count(userId)
    }

    override suspend fun find(id: String): Alarm? = database.alarmDao().find(id)?.toDomain()

    @OptIn(ExperimentalUuidApi::class)
    override suspend fun upsert(draft: AlarmDraft): SaveAlarmResult = database.inImmediate {
        if (draft.hour !in 0..23 || draft.minute !in 0..59 || draft.weekdays !in 0..127) {
            return@inImmediate SaveAlarmResult.Invalid
        }
        val profile = database.profileDao().findProfile() ?: return@inImmediate SaveAlarmResult.MissingProfile
        val now = time.snapshot().instant
        val existing = draft.id?.let { database.alarmDao().find(it) }
        if (existing == null && database.alarmDao().count(profile.id) >= AlarmLimits.MAX_ALARMS) {
            return@inImmediate SaveAlarmResult.LimitReached
        }
        if (existing != null && existing.userId != profile.id) return@inImmediate SaveAlarmResult.Invalid
        val label = draft.label.trim().ifEmpty { AlarmLimits.DEFAULT_LABEL }.take(40)
        val wakeUp = draft.asaWakeUp
        val weatherCity = wakeUp.weatherCity.trim().take(AsaWakeUp.MAX_CITY_LENGTH)
        val editedAt = if (
            existing == null ||
            existing.hour != draft.hour ||
            existing.minute != draft.minute ||
            existing.weekdays != draft.weekdays
        ) {
            now.toEpochMilliseconds()
        } else {
            existing.createdOrEditedAt
        }
        val id = existing?.id ?: draft.id?.takeIf { it.isNotBlank() } ?: Uuid.random().toString()
        if (existing == null) {
            database.alarmDao().insert(
                AlarmEntity(
                    id = id,
                    userId = profile.id,
                    label = label,
                    hour = draft.hour,
                    minute = draft.minute,
                    weekdays = draft.weekdays,
                    enabled = draft.enabled,
                    speechAssetKey = AlarmLimits.DEFAULT_SPEECH_KEY,
                    createdAt = now.toEpochMilliseconds(),
                    createdOrEditedAt = editedAt,
                    scheduledTriggerAt = null,
                    dismissChallenge = draft.dismissChallenge,
                    asaWakeUp = wakeUp.enabled,
                    weatherCity = weatherCity,
                ),
            )
        } else {
            database.alarmDao().update(
                id = id,
                label = label,
                hour = draft.hour,
                minute = draft.minute,
                weekdays = draft.weekdays,
                enabled = draft.enabled,
                speechAssetKey = existing.speechAssetKey,
                createdOrEditedAt = editedAt,
                scheduledTriggerAt = existing.scheduledTriggerAt,
                dismissChallenge = draft.dismissChallenge,
            )
            database.alarmDao().updateAsaWakeUp(id, wakeUp.enabled, weatherCity)
        }
        val saved = database.alarmDao().find(id) ?: return@inImmediate SaveAlarmResult.Invalid
        SaveAlarmResult.Saved(saved.toDomain())
    }

    override suspend fun setEnabled(id: String, enabled: Boolean): Alarm? = database.inImmediate {
        val existing = database.alarmDao().find(id) ?: return@inImmediate null
        database.alarmDao().update(
            id = id,
            label = existing.label,
            hour = existing.hour,
            minute = existing.minute,
            weekdays = existing.weekdays,
            enabled = enabled,
            speechAssetKey = existing.speechAssetKey,
            createdOrEditedAt = existing.createdOrEditedAt,
            scheduledTriggerAt = if (enabled) existing.scheduledTriggerAt else null,
            dismissChallenge = existing.dismissChallenge,
        )
        database.alarmDao().find(id)?.toDomain()
    }

    override suspend fun delete(id: String) {
        database.inImmediate {
            database.alarmDao().deleteSessions(id)
            database.alarmDao().deleteMisses(id)
            database.alarmDao().delete(id)
        }
    }

    override suspend fun setScheduledTrigger(id: String, triggerAt: Instant?) {
        database.inImmediate {
            val existing = database.alarmDao().find(id) ?: return@inImmediate
            database.alarmDao().update(
                id = id,
                label = existing.label,
                hour = existing.hour,
                minute = existing.minute,
                weekdays = existing.weekdays,
                enabled = existing.enabled,
                speechAssetKey = existing.speechAssetKey,
                createdOrEditedAt = existing.createdOrEditedAt,
                scheduledTriggerAt = triggerAt?.toEpochMilliseconds(),
                dismissChallenge = existing.dismissChallenge,
            )
        }
    }

    override suspend fun beginRinging(
        alarmId: String,
        scheduledAt: Instant,
        ringStartedAt: Instant,
        systemTriggered: Boolean,
    ): AlarmSession? = database.inImmediate {
        val alarm = database.alarmDao().find(alarmId) ?: return@inImmediate null
        val sessionId = AlarmSessionStateMachine.sessionId(alarmId, scheduledAt)
        val existing = database.alarmDao().findSession(sessionId)
        if (existing != null) return@inImmediate existing.toDomain()
        val session = AlarmSessionStateMachine.start(
            alarmId = alarmId,
            userId = alarm.userId,
            scheduledAt = scheduledAt,
            ringStartedAt = ringStartedAt,
            systemTriggered = systemTriggered,
            createdOrEditedAt = Instant.fromEpochMilliseconds(alarm.createdOrEditedAt),
        )
        database.alarmDao().insertSession(session.toEntity(ringStartedAt.toEpochMilliseconds()))
        session
    }

    override suspend fun findSession(sessionId: String): AlarmSession? =
        database.alarmDao().findSession(sessionId)?.toDomain()

    override suspend fun snooze(sessionId: String, now: Instant): AlarmSession? = database.inImmediate {
        val current = database.alarmDao().findSession(sessionId)?.toDomain() ?: return@inImmediate null
        when (val transition = AlarmSessionStateMachine.snooze(current, now)) {
            is AlarmTransition.Rejected -> null
            is AlarmTransition.Moved -> {
                database.alarmDao().upsertSession(transition.session.toEntity(now.toEpochMilliseconds()))
                transition.session
            }
        }
    }

    override suspend fun resumeSnooze(sessionId: String, now: Instant): AlarmSession? = database.inImmediate {
        val current = database.alarmDao().findSession(sessionId)?.toDomain() ?: return@inImmediate null
        when (val transition = AlarmSessionStateMachine.resumeFromSnooze(current, now)) {
            is AlarmTransition.Rejected -> current
            is AlarmTransition.Moved -> {
                database.alarmDao().upsertSession(transition.session.toEntity(now.toEpochMilliseconds()))
                transition.session
            }
        }
    }

    @OptIn(ExperimentalUuidApi::class)
    override suspend fun dismissAndClaim(
        sessionId: String,
        claimDate: LocalDate?,
        decidedAt: Instant?,
    ): ClaimAlarmRewardResult = database.inImmediate {
        val current = database.alarmDao().findSession(sessionId)?.toDomain()
            ?: return@inImmediate ClaimAlarmRewardResult.Denied(AlarmRewardDenial.NOT_DISMISSED)
        val live = time.snapshot()
        val decisionInstant = decidedAt ?: live.instant
        val snapshot = live.copy(
            instant = decisionInstant,
            localDate = claimDate ?: live.localDate,
        )
        if (
            current.phase == AlarmPhase.RINGING &&
            snapshot.instant - current.ringStartedAt > AlarmSessionStateMachine.RING_TIMEOUT_MINUTES.minutes
        ) {
            val timedOut = AlarmSessionStateMachine.timeout(current, snapshot.instant)
            if (timedOut is AlarmTransition.Moved) {
                database.alarmDao().upsertSession(timedOut.session.toEntity(snapshot.instant.toEpochMilliseconds()))
                finishOneShot(timedOut.session.alarmId, timedOut.session.scheduledAt)
            }
            return@inImmediate ClaimAlarmRewardResult.Denied(AlarmRewardDenial.TIMED_OUT)
        }
        val claimKey = AlarmRewardPolicy.claimKey(snapshot.localDate)
        val existingClaim = database.alarmDao().findClaim(claimKey)
        if (current.phase == AlarmPhase.DISMISSED && (current.rewardClaimed || existingClaim != null)) {
            val transactionId = existingClaim?.transactionId
                ?: database.walletDao().findByIdempotencyKey(
                    DailyQuestPolicy.rewardKey(current.userId, AlarmRewardPolicy.WAKE_QUEST_ID, snapshot.localDate, 1),
                )?.id
                ?: current.sessionId
            return@inImmediate ClaimAlarmRewardResult.AlreadyClaimed(transactionId)
        }
        if (current.phase == AlarmPhase.TIMED_OUT) {
            return@inImmediate ClaimAlarmRewardResult.Denied(AlarmRewardDenial.TIMED_OUT)
        }
        val from = current.phase
        val transition = AlarmSessionStateMachine.dismiss(current)
        val dismissed = (transition as? AlarmTransition.Moved)?.session ?: current
        val nowMillis = snapshot.instant.toEpochMilliseconds()
        val denial = AlarmRewardPolicy.decide(
            phase = dismissed.phase,
            dismissedFrom = from,
            snoozeCount = dismissed.snoozeCount,
            createdOrEditedAt = dismissed.createdOrEditedAt,
            scheduledAt = dismissed.scheduledAt,
            systemTriggered = dismissed.systemTriggered,
            alreadyClaimed = existingClaim != null || dismissed.rewardClaimed,
            missed = false,
            requestingSnoozeReward = false,
        )
        if (denial != null) {
            if (transition is AlarmTransition.Moved) {
                database.alarmDao().upsertSession(dismissed.toEntity(nowMillis))
            }
            finishOneShot(dismissed.alarmId, dismissed.scheduledAt)
            return@inImmediate if (denial == AlarmRewardDenial.ALREADY_CLAIMED && existingClaim != null) {
                ClaimAlarmRewardResult.AlreadyClaimed(existingClaim.transactionId)
            } else {
                ClaimAlarmRewardResult.Denied(denial)
            }
        }
        ensureWakeAttempt(dismissed.userId, snapshot)
        val award = awardWake(dismissed.userId, snapshot)
        val claimed = award is CompleteQuestResult.Awarded || award is CompleteQuestResult.AlreadyClaimed
        database.alarmDao().upsertSession(
            dismissed.copy(rewardClaimed = claimed).toEntity(nowMillis),
        )
        finishOneShot(dismissed.alarmId, dismissed.scheduledAt)
        when (award) {
            is CompleteQuestResult.Awarded -> {
                database.alarmDao().insertClaim(
                    AlarmRewardClaimEntity(
                        claimKey = claimKey,
                        userId = dismissed.userId,
                        localDate = snapshot.localDate.toString(),
                        sessionId = dismissed.sessionId,
                        transactionId = award.transactionId,
                        createdAt = nowMillis,
                    ),
                )
                ClaimAlarmRewardResult.Awarded(award.transactionId, award.amount)
            }
            is CompleteQuestResult.AlreadyClaimed -> {
                database.alarmDao().insertClaim(
                    AlarmRewardClaimEntity(
                        claimKey = claimKey,
                        userId = dismissed.userId,
                        localDate = snapshot.localDate.toString(),
                        sessionId = dismissed.sessionId,
                        transactionId = award.transactionId,
                        createdAt = nowMillis,
                    ),
                )
                ClaimAlarmRewardResult.AlreadyClaimed(award.transactionId)
            }
            else -> ClaimAlarmRewardResult.Denied(AlarmRewardDenial.NOT_DISMISSED)
        }
    }

    override suspend fun timeout(sessionId: String, now: Instant): ClaimAlarmRewardResult = database.inImmediate {
        val current = database.alarmDao().findSession(sessionId)?.toDomain()
            ?: return@inImmediate ClaimAlarmRewardResult.Denied(AlarmRewardDenial.TIMED_OUT)
        if (current.phase == AlarmPhase.TIMED_OUT || current.phase == AlarmPhase.DISMISSED) {
            return@inImmediate ClaimAlarmRewardResult.Denied(AlarmRewardDenial.TIMED_OUT)
        }
        val transition = AlarmSessionStateMachine.timeout(current, now)
        val finished = (transition as? AlarmTransition.Moved)?.session
            ?: return@inImmediate ClaimAlarmRewardResult.Denied(AlarmRewardDenial.TIMED_OUT)
        database.alarmDao().upsertSession(finished.toEntity(now.toEpochMilliseconds()))
        finishOneShot(finished.alarmId, finished.scheduledAt)
        ClaimAlarmRewardResult.Denied(AlarmRewardDenial.TIMED_OUT)
    }

    override suspend fun reschedule(
        activeAlarmId: String?,
        activeScheduledAt: Instant?,
    ): RescheduleReport = database.inImmediate {
        val snapshot = time.snapshot()
        val now = snapshot.instant
        val zone = snapshot.zone
        database.alarmDao().ringing().forEach { entity ->
            val session = entity.toDomain()
            if (session.alarmId == activeAlarmId && session.scheduledAt == activeScheduledAt) return@forEach
            val transition = AlarmSessionStateMachine.timeout(session, now)
            if (transition is AlarmTransition.Moved) {
                database.alarmDao().upsertSession(transition.session.toEntity(now.toEpochMilliseconds()))
                finishOneShot(session.alarmId, session.scheduledAt)
            }
        }
        val alarms = database.alarmDao().listAll()
        val sessions = database.alarmDao().sessionIds().toSet()
        val notified = database.alarmDao().missKeys().toSet()
        val missed = mutableListOf<io.github.tavantuan24.asalife.domain.alarm.MissedOccurrence>()
        val armed = mutableListOf<Alarm>()
        val cancelled = mutableListOf<String>()
        alarms.forEach { entity ->
            val alarm = entity.toDomain()
            if (!alarm.enabled) {
                cancelled += alarm.id
                return@forEach
            }
            val found = MissedAlarmDetector.missed(
                alarmId = alarm.id,
                hour = alarm.hour,
                minute = alarm.minute,
                weekdays = alarm.weekdays,
                enabled = true,
                armedAt = alarm.scheduledTriggerAt,
                now = now,
                zone = zone,
                sessions = sessions,
                alreadyNotified = notified,
            )
            found.forEach { occurrence ->
                if (occurrence.alarmId == activeAlarmId && occurrence.scheduledAt == activeScheduledAt) {
                    return@forEach
                }
                val inserted = database.alarmDao().insertMiss(
                    AlarmMissEntity(
                        alarmId = occurrence.alarmId,
                        scheduledAt = occurrence.scheduledAt.toEpochMilliseconds(),
                        notifiedAt = now.toEpochMilliseconds(),
                    ),
                )
                if (inserted != -1L) missed += occurrence
            }
            val armedAt = alarm.scheduledTriggerAt
            val firingNow = alarm.id == activeAlarmId && armedAt != null && armedAt == activeScheduledAt
            if (alarm.weekdays == 0 && firingNow) return@forEach
            val oneShotConsumed = alarm.weekdays == 0 && armedAt != null && (
                armedAt <= now ||
                    AlarmSessionStateMachine.sessionId(alarm.id, armedAt) in sessions
                )
            if (oneShotConsumed) {
                database.alarmDao().update(
                    id = alarm.id,
                    label = entity.label,
                    hour = entity.hour,
                    minute = entity.minute,
                    weekdays = entity.weekdays,
                    enabled = false,
                    speechAssetKey = entity.speechAssetKey,
                    createdOrEditedAt = entity.createdOrEditedAt,
                    scheduledTriggerAt = null,
                    dismissChallenge = entity.dismissChallenge,
                )
                cancelled += alarm.id
                return@forEach
            }
            val next = NextTriggerCalculator.nextTrigger(
                alarm.hour,
                alarm.minute,
                alarm.weekdays,
                true,
                now,
                zone,
            )
            database.alarmDao().update(
                id = alarm.id,
                label = entity.label,
                hour = entity.hour,
                minute = entity.minute,
                weekdays = entity.weekdays,
                enabled = true,
                speechAssetKey = entity.speechAssetKey,
                createdOrEditedAt = entity.createdOrEditedAt,
                scheduledTriggerAt = next?.toEpochMilliseconds(),
                dismissChallenge = entity.dismissChallenge,
            )
            if (next == null) {
                cancelled += alarm.id
            } else {
                armed += alarm.copy(scheduledTriggerAt = next)
            }
        }
        val snoozes = mutableListOf<AlarmSession>()
        database.alarmDao().snoozed().forEach { entity ->
            val until = entity.snoozeUntil
            if (until != null && until > now.toEpochMilliseconds()) {
                snoozes += entity.toDomain()
            } else {
                database.alarmDao().upsertSession(
                    entity.copy(phase = AlarmPhase.TIMED_OUT.name, snoozeUntil = null, updatedAt = now.toEpochMilliseconds()),
                )
            }
        }
        RescheduleReport(armed, cancelled.distinct(), missed, snoozes)
    }

    override suspend fun advanceAfterOccurrence(alarmId: String): Alarm? = database.inImmediate {
        val entity = database.alarmDao().find(alarmId) ?: return@inImmediate null
        if (!entity.enabled) return@inImmediate null
        if (entity.weekdays == 0) {
            database.alarmDao().update(
                id = entity.id,
                label = entity.label,
                hour = entity.hour,
                minute = entity.minute,
                weekdays = entity.weekdays,
                enabled = false,
                speechAssetKey = entity.speechAssetKey,
                createdOrEditedAt = entity.createdOrEditedAt,
                scheduledTriggerAt = null,
                dismissChallenge = entity.dismissChallenge,
            )
            return@inImmediate null
        }
        val snapshot = time.snapshot()
        val next = NextTriggerCalculator.nextTrigger(
            hour = entity.hour,
            minute = entity.minute,
            weekdays = entity.weekdays,
            enabled = true,
            now = snapshot.instant,
            zone = snapshot.zone,
        )
        database.alarmDao().update(
            id = entity.id,
            label = entity.label,
            hour = entity.hour,
            minute = entity.minute,
            weekdays = entity.weekdays,
            enabled = true,
            speechAssetKey = entity.speechAssetKey,
            createdOrEditedAt = entity.createdOrEditedAt,
            scheduledTriggerAt = next?.toEpochMilliseconds(),
            dismissChallenge = entity.dismissChallenge,
        )
        entity.toDomain().copy(scheduledTriggerAt = next, enabled = true)
    }

    override suspend fun ringingSessions(): List<AlarmSession> =
        database.alarmDao().ringing().map { it.toDomain() }

    override suspend fun snoozedSessions(): List<AlarmSession> =
        database.alarmDao().snoozed().map { it.toDomain() }

    override suspend fun recordMiss(alarmId: String, scheduledAt: Instant): Boolean = database.inImmediate {
        val inserted = database.alarmDao().insertMiss(
            AlarmMissEntity(
                alarmId = alarmId,
                scheduledAt = scheduledAt.toEpochMilliseconds(),
                notifiedAt = time.snapshot().instant.toEpochMilliseconds(),
            ),
        )
        inserted != -1L
    }

    override suspend fun recordSnooze(sessionId: String, until: Instant, count: Int): AlarmSession? = database.inImmediate {
        val current = database.alarmDao().findSession(sessionId)?.toDomain() ?: return@inImmediate null
        if (current.phase == AlarmPhase.DISMISSED || current.phase == AlarmPhase.TIMED_OUT) return@inImmediate current
        if (current.phase == AlarmPhase.SNOOZED && current.snoozeUntil == until && current.snoozeCount == count) {
            return@inImmediate current
        }
        val updated = current.copy(phase = AlarmPhase.SNOOZED, snoozeUntil = until, snoozeCount = count)
        database.alarmDao().upsertSession(updated.toEntity(time.snapshot().instant.toEpochMilliseconds()))
        updated
    }

    private suspend fun finishOneShot(alarmId: String, scheduledAt: Instant) {
        val alarm = database.alarmDao().find(alarmId) ?: return
        if (alarm.weekdays != 0) return
        if (alarm.scheduledTriggerAt != null && alarm.scheduledTriggerAt != scheduledAt.toEpochMilliseconds()) return
        database.alarmDao().update(
            id = alarm.id,
            label = alarm.label,
            hour = alarm.hour,
            minute = alarm.minute,
            weekdays = alarm.weekdays,
            enabled = false,
            speechAssetKey = alarm.speechAssetKey,
            createdOrEditedAt = alarm.createdOrEditedAt,
            scheduledTriggerAt = null,
            dismissChallenge = alarm.dismissChallenge,
        )
    }

    @OptIn(ExperimentalUuidApi::class)
    private suspend fun ensureWakeAttempt(userId: String, snapshot: TimeSnapshot) {
        val date = snapshot.localDate.toString()
        val existing = database.questDao().findAttemptByKey(userId, AlarmRewardPolicy.WAKE_QUEST_ID, date, 1)
        if (existing != null) return
        database.questDao().insertProgress(
            QuestProgressEntity(
                id = Uuid.random().toString(),
                userId = userId,
                questId = AlarmRewardPolicy.WAKE_QUEST_ID,
                localDate = date,
                attempt = DailyQuestPolicy.ATTEMPT,
                zoneAtStart = snapshot.zone.id,
                status = QuestStatus.AVAILABLE,
                elapsedMillis = 0L,
                runningSinceElapsedMillis = null,
                bootSessionId = null,
                updatedAt = snapshot.instant.toEpochMilliseconds(),
            ),
        )
    }

    @OptIn(ExperimentalUuidApi::class)
    private suspend fun awardWake(userId: String, snapshot: TimeSnapshot): CompleteQuestResult {
        val displayedDate = snapshot.localDate
        val dateText = displayedDate.toString()
        val definition = database.questDao().findDefinition(AlarmRewardPolicy.WAKE_QUEST_ID)
            ?: return CompleteQuestResult.InvalidQuest
        if (!definition.enabled || definition.rewardAmount <= 0L) return CompleteQuestResult.InvalidQuest
        val attempt = database.questDao().findAttemptByKey(userId, definition.id, dateText, DailyQuestPolicy.ATTEMPT)
            ?: return CompleteQuestResult.InvalidAttempt
        val key = DailyQuestPolicy.rewardKey(userId, definition.id, displayedDate, DailyQuestPolicy.ATTEMPT)
        val existing = database.walletDao().findByIdempotencyKey(key)
        if (existing != null) return CompleteQuestResult.AlreadyClaimed(existing.id)
        if (attempt.status == QuestStatus.CLAIMED) return CompleteQuestResult.DailyLimitReached
        if (attempt.status != QuestStatus.AVAILABLE) return CompleteQuestResult.InvalidAttempt
        val balance = database.walletDao().balance(userId)
        if (!balance.canCredit(definition.rewardAmount)) error("Reward would overflow the ledger")
        val transactionId = Uuid.random().toString()
        val now = snapshot.instant.toEpochMilliseconds()
        database.walletDao().insert(
            WalletTransactionEntity(
                id = transactionId,
                userId = userId,
                type = "REWARD",
                amountSigned = definition.rewardAmount,
                sourceType = "QUEST",
                sourceId = attempt.id,
                createdAt = now,
                idempotencyKey = key,
                questId = definition.id,
                localDate = dateText,
                attempt = DailyQuestPolicy.ATTEMPT,
                zoneAtAward = snapshot.zone.id,
            ),
        )
        val updated = database.questDao().markClaimed(attempt.id, now)
        check(updated == 1) { "Claim was not applied" }
        return CompleteQuestResult.Awarded(transactionId, definition.rewardAmount)
    }
}

private fun AlarmEntity.toDomain(): Alarm = Alarm(
    id = id,
    userId = userId,
    label = label,
    hour = hour,
    minute = minute,
    weekdays = weekdays,
    enabled = enabled,
    speechAssetKey = speechAssetKey,
    createdAt = Instant.fromEpochMilliseconds(createdAt),
    createdOrEditedAt = Instant.fromEpochMilliseconds(createdOrEditedAt),
    scheduledTriggerAt = scheduledTriggerAt?.let(Instant::fromEpochMilliseconds),
    dismissChallenge = dismissChallenge,
    asaWakeUp = AsaWakeUp(asaWakeUp, weatherCity),
)

private fun AlarmSessionEntity.toDomain(): AlarmSession = AlarmSession(
    sessionId = sessionId,
    alarmId = alarmId,
    userId = userId,
    scheduledAt = Instant.fromEpochMilliseconds(scheduledAt),
    phase = AlarmPhase.valueOf(phase),
    snoozeCount = snoozeCount,
    ringStartedAt = Instant.fromEpochMilliseconds(ringStartedAt),
    snoozeUntil = snoozeUntil?.let(Instant::fromEpochMilliseconds),
    systemTriggered = systemTriggered,
    createdOrEditedAt = Instant.fromEpochMilliseconds(createdOrEditedAt),
    rewardClaimed = rewardClaimed,
)

private fun AlarmSession.toEntity(updatedAt: Long): AlarmSessionEntity = AlarmSessionEntity(
    sessionId = sessionId,
    alarmId = alarmId,
    userId = userId,
    scheduledAt = scheduledAt.toEpochMilliseconds(),
    phase = phase.name,
    snoozeCount = snoozeCount,
    ringStartedAt = ringStartedAt.toEpochMilliseconds(),
    snoozeUntil = snoozeUntil?.toEpochMilliseconds(),
    systemTriggered = systemTriggered,
    createdOrEditedAt = createdOrEditedAt.toEpochMilliseconds(),
    rewardClaimed = rewardClaimed,
    updatedAt = updatedAt,
)
