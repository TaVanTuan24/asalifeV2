package io.github.tavantuan24.asalife.domain.alarm

sealed interface ClaimAlarmRewardResult {
    data class Awarded(val transactionId: String, val amount: Long) : ClaimAlarmRewardResult

    data class AlreadyClaimed(val transactionId: String) : ClaimAlarmRewardResult

    data class Denied(val reason: AlarmRewardDenial) : ClaimAlarmRewardResult
}
