package io.github.tavantuan24.asalife.data.repository

import io.github.tavantuan24.asalife.data.local.AsaLifeDatabase
import io.github.tavantuan24.asalife.data.local.dao.EquipmentRow
import io.github.tavantuan24.asalife.data.local.inImmediate
import io.github.tavantuan24.asalife.domain.model.CompanionEquipment
import io.github.tavantuan24.asalife.domain.model.EquipResult
import io.github.tavantuan24.asalife.domain.model.ItemType
import io.github.tavantuan24.asalife.domain.repository.CompanionRepository
import io.github.tavantuan24.asalife.domain.time.TimeEnvironment
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomCompanionRepository(
    private val database: AsaLifeDatabase,
    private val time: TimeEnvironment,
) : CompanionRepository {
    override fun observeEquipment(userId: String): Flow<CompanionEquipment> =
        database.companionDao().observeEquipment(userId).map { row -> row?.toEquipment() ?: CompanionEquipment() }

    override suspend fun equip(userId: String, itemId: String): EquipResult =
        database.inImmediate { equipLocked(userId, itemId) }

    private suspend fun equipLocked(userId: String, itemId: String): EquipResult {
        val item = database.shopDao().findItem(itemId) ?: return EquipResult.InvalidItem
        if (item.type == ItemType.FOOD || item.type == ItemType.DECORATION) {
            return EquipResult.UnsupportedSlot
        }
        if (item.type !in ItemType.WEARABLE) {
            return EquipResult.InvalidItem
        }
        val owned = database.inventoryDao().quantity(userId, itemId) ?: 0L
        if (owned < 1L) {
            return EquipResult.NotOwned
        }
        val state = database.companionDao().find(userId) ?: error("Missing companion state")
        val now = time.snapshot().instant.toEpochMilliseconds()
        if (item.type == ItemType.OUTFIT) {
            if (state.equippedOutfitId == itemId) {
                return EquipResult.AlreadyEquipped
            }
            val updated = database.companionDao().updateOutfit(userId, itemId, now)
            check(updated == 1) { "Outfit was not equipped" }
        } else {
            if (state.equippedAccessoryId == itemId) {
                return EquipResult.AlreadyEquipped
            }
            val updated = database.companionDao().updateAccessory(userId, itemId, now)
            check(updated == 1) { "Accessory was not equipped" }
        }
        return EquipResult.Equipped
    }

    private fun EquipmentRow.toEquipment(): CompanionEquipment =
        CompanionEquipment(
            outfitId = outfitId,
            outfitName = outfitName,
            outfitAssetKey = outfitAssetKey,
            accessoryId = accessoryId,
            accessoryName = accessoryName,
            accessoryAssetKey = accessoryAssetKey,
            decorationId = decorationId,
        )
}
