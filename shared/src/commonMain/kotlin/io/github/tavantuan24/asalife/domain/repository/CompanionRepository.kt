package io.github.tavantuan24.asalife.domain.repository

import io.github.tavantuan24.asalife.domain.model.CompanionEquipment
import io.github.tavantuan24.asalife.domain.model.EquipResult
import kotlinx.coroutines.flow.Flow

interface CompanionRepository {
    fun observeEquipment(userId: String): Flow<CompanionEquipment>

    suspend fun equip(userId: String, itemId: String): EquipResult

    suspend fun unequip(userId: String, itemId: String): EquipResult = EquipResult.InvalidItem
}
