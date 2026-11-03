package io.github.tavantuan24.asalife.domain.repository

import io.github.tavantuan24.asalife.domain.model.ConsumeResult
import io.github.tavantuan24.asalife.domain.model.PurchaseResult
import io.github.tavantuan24.asalife.domain.model.ShopSnapshot
import kotlinx.coroutines.flow.Flow

interface ShopRepository {
    fun observeShop(userId: String): Flow<ShopSnapshot>

    suspend fun purchase(userId: String, itemId: String, operationId: String): PurchaseResult

    suspend fun consume(userId: String, itemId: String, operationId: String): ConsumeResult
}
