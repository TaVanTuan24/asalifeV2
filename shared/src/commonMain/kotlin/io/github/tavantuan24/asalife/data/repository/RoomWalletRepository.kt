package io.github.tavantuan24.asalife.data.repository

import io.github.tavantuan24.asalife.data.local.AsaLifeDatabase
import io.github.tavantuan24.asalife.data.local.entity.WalletTransactionEntity
import io.github.tavantuan24.asalife.domain.model.WalletTransaction
import io.github.tavantuan24.asalife.domain.repository.WalletRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomWalletRepository(
    database: AsaLifeDatabase,
) : WalletRepository {
    private val walletDao = database.walletDao()

    override fun observeBalance(userId: String): Flow<Long> = walletDao.observeBalance(userId)

    override fun observeHistory(userId: String): Flow<List<WalletTransaction>> =
        walletDao.observeHistory(userId).map { rows -> rows.map { it.toDomain() } }
}

internal fun WalletTransactionEntity.toDomain(): WalletTransaction =
    WalletTransaction(
        id = id,
        userId = userId,
        type = type,
        amountSigned = amountSigned,
        sourceType = sourceType,
        sourceId = sourceId,
        createdAt = createdAt,
        idempotencyKey = idempotencyKey,
        questId = questId,
        localDate = localDate,
        attempt = attempt,
        zoneAtAward = zoneAtAward,
    )
