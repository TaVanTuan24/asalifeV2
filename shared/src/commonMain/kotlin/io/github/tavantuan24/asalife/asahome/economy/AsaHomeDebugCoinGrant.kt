package io.github.tavantuan24.asalife.asahome.economy

import io.github.tavantuan24.asalife.data.local.AsaLifeDatabase
import io.github.tavantuan24.asalife.data.local.entity.WalletTransactionEntity
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/**
 * Debug-only coin cheat for AsaHome playtesting. Writes the wallet ledger directly
 * ([io.github.tavantuan24.asalife.domain.repository.WalletRepository] stays read-only).
 * Rows use [AsaHomePrices.DEBUG_TYPE] / [AsaHomePrices.DEBUG_SOURCE] so progression and
 * integrity I7 ignore them. The host must call this only when `appDebug` is true.
 */
@OptIn(ExperimentalUuidApi::class)
class AsaHomeDebugCoinGrant(
    private val database: AsaLifeDatabase,
    private val nowMillis: () -> Long,
) {
    suspend fun grant(userId: String, amount: Long = AsaHomePrices.DEBUG_GRANT): Long {
        require(amount > 0L) { "debug grant must be positive" }
        val id = Uuid.random().toString()
        database.walletDao().insert(
            WalletTransactionEntity(
                id = id,
                userId = userId,
                type = AsaHomePrices.DEBUG_TYPE,
                amountSigned = amount,
                sourceType = AsaHomePrices.DEBUG_SOURCE,
                sourceId = "debug_grant",
                createdAt = nowMillis(),
                idempotencyKey = "asahome:debug:$userId:$id",
            ),
        )
        return database.walletDao().balance(userId)
    }
}
