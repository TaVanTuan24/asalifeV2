package io.github.tavantuan24.asalife.domain.usecase

import io.github.tavantuan24.asalife.domain.model.PurchaseResult
import io.github.tavantuan24.asalife.domain.repository.ShopRepository

class PurchaseItemUseCase(
    private val shopRepository: ShopRepository,
) {
    suspend operator fun invoke(userId: String, itemId: String, operationId: String): PurchaseResult =
        shopRepository.purchase(userId, itemId, operationId)
}
