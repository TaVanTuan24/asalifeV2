package io.github.tavantuan24.asalife.domain.usecase

import io.github.tavantuan24.asalife.domain.alarm.AlarmRewardDenial
import io.github.tavantuan24.asalife.domain.alarm.ClaimAlarmRewardResult
import io.github.tavantuan24.asalife.domain.repository.AlarmRepository
import kotlin.time.Instant
import kotlinx.datetime.LocalDate

/**
 * Wake-quest payout for a ringing alarm. Snooze never pays. The repository
 * writes the dismiss and the ledger row in one transaction, using the same
 * `reward:<userId>:wake:<localDate>:1` key as [CompleteQuestUseCase]. The
 * alarm-specific guard key is `alarm:<localDate>`.
 */
class ClaimAlarmRewardUseCase(
    private val alarms: AlarmRepository,
) {
    suspend fun dismiss(
        sessionId: String,
        claimDate: LocalDate? = null,
        decidedAt: Instant? = null,
    ): ClaimAlarmRewardResult = alarms.dismissAndClaim(sessionId, claimDate, decidedAt)

    suspend fun snooze(sessionId: String, now: Instant): ClaimAlarmRewardResult {
        alarms.snooze(sessionId, now)
        return ClaimAlarmRewardResult.Denied(AlarmRewardDenial.SNOOZE)
    }

    suspend fun timeout(sessionId: String, now: Instant): ClaimAlarmRewardResult =
        alarms.timeout(sessionId, now)
}
