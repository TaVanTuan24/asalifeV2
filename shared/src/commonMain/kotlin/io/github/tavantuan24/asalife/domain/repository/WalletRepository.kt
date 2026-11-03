package io.github.tavantuan24.asalife.domain.repository

import io.github.tavantuan24.asalife.domain.model.WalletTransaction
import kotlinx.coroutines.flow.Flow

interface WalletRepository {
    fun observeBalance(userId: String): Flow<Long>

    fun observeHistory(userId: String): Flow<List<WalletTransaction>>
}
