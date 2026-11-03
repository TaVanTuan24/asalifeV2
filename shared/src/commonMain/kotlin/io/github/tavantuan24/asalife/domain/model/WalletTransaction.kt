package io.github.tavantuan24.asalife.domain.model

data class WalletTransaction(
    val id: String,
    val userId: String,
    val type: String,
    val amountSigned: Long,
    val sourceType: String,
    val sourceId: String,
    val createdAt: Long,
    val idempotencyKey: String,
    val questId: String?,
    val localDate: String?,
    val attempt: Int?,
    val zoneAtAward: String?,
)
