package io.github.tavantuan24.asalife.domain.usecase

import io.github.tavantuan24.asalife.domain.model.EquipResult
import io.github.tavantuan24.asalife.domain.repository.CompanionRepository

class EquipItemUseCase(
    private val companionRepository: CompanionRepository,
) {
    suspend operator fun invoke(userId: String, itemId: String): EquipResult =
        companionRepository.equip(userId, itemId)
}
