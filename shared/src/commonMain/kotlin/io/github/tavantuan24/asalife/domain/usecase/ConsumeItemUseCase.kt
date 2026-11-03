package io.github.tavantuan24.asalife.domain.usecase

import io.github.tavantuan24.asalife.domain.model.ConsumeResult
import io.github.tavantuan24.asalife.domain.repository.ShopRepository

class ConsumeItemUseCase(
    private val shopRepository: ShopRepository,
) {
    suspend operator fun invoke(userId: String, itemId: String, operationId: String): ConsumeResult =
        shopRepository.consume(userId, itemId, operationId)
}
