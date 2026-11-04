package io.github.tavantuan24.asalife.data.repository

import io.github.tavantuan24.asalife.art.AssetCatalog
import io.github.tavantuan24.asalife.data.local.AsaLifeDatabase
import io.github.tavantuan24.asalife.data.local.dao.DecorationSlotRow
import io.github.tavantuan24.asalife.data.local.dao.EquipmentRow
import io.github.tavantuan24.asalife.data.local.inImmediate
import io.github.tavantuan24.asalife.domain.model.CompanionEquipment
import io.github.tavantuan24.asalife.domain.model.EquipResult
import io.github.tavantuan24.asalife.domain.model.EquippedDecoration
import io.github.tavantuan24.asalife.domain.model.ItemType
import io.github.tavantuan24.asalife.domain.model.RoomSlot
import io.github.tavantuan24.asalife.domain.repository.CompanionRepository
import io.github.tavantuan24.asalife.domain.time.TimeEnvironment
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

class RoomCompanionRepository(
    private val database: AsaLifeDatabase,
    private val time: TimeEnvironment,
) : CompanionRepository {
    override fun observeEquipment(userId: String): Flow<CompanionEquipment> =
        combine(
            database.companionDao().observeEquipment(userId),
            database.decorationSlotDao().observeFor(userId),
        ) { row, slots ->
            row?.toEquipment(slots.toDecorations()) ?: CompanionEquipment()
        }

    override suspend fun equip(userId: String, itemId: String): EquipResult =
        database.inImmediate { equipLocked(userId, itemId) }

    override suspend fun unequip(userId: String, itemId: String): EquipResult =
        database.inImmediate { unequipLocked(userId, itemId) }

    private suspend fun equipLocked(userId: String, itemId: String): EquipResult {
        val item = database.shopDao().findItem(itemId) ?: return EquipResult.InvalidItem
        if (item.type == ItemType.FOOD) {
            return EquipResult.UnsupportedSlot
        }
        if (item.type !in ItemType.EQUIPPABLE) {
            return EquipResult.InvalidItem
        }
        val owned = database.inventoryDao().quantity(userId, itemId) ?: 0L
        if (owned < 1L) {
            return EquipResult.NotOwned
        }
        val state = database.companionDao().find(userId) ?: error("Missing companion state")
        val now = time.snapshot().instant.toEpochMilliseconds()
        when (item.type) {
            ItemType.OUTFIT -> {
                if (state.equippedOutfitId == itemId) return EquipResult.AlreadyEquipped
                val updated = database.companionDao().updateOutfit(userId, itemId, now)
                check(updated == 1) { "Outfit was not equipped" }
            }
            ItemType.ACCESSORY -> when (wearSlot(item.assetKey)) {
                WearSlot.HEADWEAR -> {
                    if (state.equippedAccessoryId == itemId) return EquipResult.AlreadyEquipped
                    val updated = database.companionDao().updateAccessory(userId, itemId, now)
                    check(updated == 1) { "Headwear was not equipped" }
                }
                WearSlot.EYEWEAR -> {
                    if (state.equippedEyewearId == itemId) return EquipResult.AlreadyEquipped
                    val updated = database.companionDao().updateEyewear(userId, itemId, now)
                    check(updated == 1) { "Eyewear was not equipped" }
                }
                null -> return EquipResult.InvalidItem
            }
            ItemType.DECORATION -> {
                val slot = item.roomSlot?.let(RoomSlot::fromStored) ?: return EquipResult.InvalidItem
                val current = database.decorationSlotDao().slotsFor(userId).firstOrNull { it.slot == slot.name }
                if (current?.itemId == itemId) return EquipResult.AlreadyEquipped
                database.decorationSlotDao().upsert(userId, slot.name, itemId, now)
            }
            else -> return EquipResult.InvalidItem
        }
        return EquipResult.Equipped
    }

    private suspend fun unequipLocked(userId: String, itemId: String): EquipResult {
        val item = database.shopDao().findItem(itemId) ?: return EquipResult.InvalidItem
        val state = database.companionDao().find(userId) ?: return EquipResult.InvalidItem
        val now = time.snapshot().instant.toEpochMilliseconds()
        var changed = false
        when (item.type) {
            ItemType.OUTFIT -> if (state.equippedOutfitId == itemId) {
                database.companionDao().updateOutfit(userId, null, now)
                changed = true
            }
            ItemType.ACCESSORY -> when (wearSlot(item.assetKey)) {
                WearSlot.HEADWEAR -> if (state.equippedAccessoryId == itemId) {
                    database.companionDao().updateAccessory(userId, null, now)
                    changed = true
                }
                WearSlot.EYEWEAR -> if (state.equippedEyewearId == itemId) {
                    database.companionDao().updateEyewear(userId, null, now)
                    changed = true
                }
                null -> return EquipResult.InvalidItem
            }
            ItemType.DECORATION -> {
                changed = database.decorationSlotDao().clearItem(userId, itemId) > 0
            }
            else -> return EquipResult.UnsupportedSlot
        }
        return if (changed) EquipResult.Removed else EquipResult.AlreadyEquipped
    }

    private fun EquipmentRow.toEquipment(decorations: List<EquippedDecoration>): CompanionEquipment =
        CompanionEquipment(
            outfitId = outfitId,
            outfitName = outfitName,
            outfitAssetKey = outfitAssetKey,
            accessoryId = accessoryId,
            accessoryName = accessoryName,
            accessoryAssetKey = accessoryAssetKey,
            eyewearId = eyewearId,
            eyewearName = eyewearName,
            eyewearAssetKey = eyewearAssetKey,
            decorations = decorations,
        )
}

private enum class WearSlot { HEADWEAR, EYEWEAR }

private fun wearSlot(assetKey: String): WearSlot? = when (assetKey) {
    AssetCatalog.BERET_ACCESSORY -> WearSlot.HEADWEAR
    AssetCatalog.GLASSES_ACCESSORY -> WearSlot.EYEWEAR
    else -> null
}

internal fun List<DecorationSlotRow>.toDecorations(): List<EquippedDecoration> =
    mapNotNull { row ->
            val slot = RoomSlot.fromStored(row.slot) ?: return@mapNotNull null
            EquippedDecoration(
                slot = slot,
                itemId = row.itemId,
                name = row.name ?: row.itemId,
                assetKey = row.assetKey.orEmpty(),
            )
        }
        .sortedWith(compareBy({ it.slot.canvasY }, { it.slot.canvasX }))
