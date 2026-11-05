package io.github.tavantuan24.asalife.data.local

import io.github.tavantuan24.asalife.data.local.entity.WalletTransactionEntity
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

class RefundLegacyItemsUseCase(
    private val database: AsaLifeDatabase,
) {
    suspend fun invoke(createdAt: Long): Int = database.inImmediate { apply(createdAt) }

    @OptIn(ExperimentalUuidApi::class)
    suspend fun apply(createdAt: Long): Int {
        val holdings = database.inventoryDao().holdings(LegacyCatalog.ids.toList())
        val legacyIds = LegacyCatalog.ids.toList()
        val consumedByKey = database.itemConsumptionDao().forItems(legacyIds)
            .groupingBy { it.userId to it.itemId }
            .eachCount()
        val planned = holdings.mapNotNull { row ->
            val item = database.shopDao().findItem(row.itemId) ?: return@mapNotNull null
            val paid = database.walletDao().history(row.userId)
                .filter { tx ->
                    tx.type == "PURCHASE" && tx.sourceType == "SHOP_ITEM" && tx.sourceId == row.itemId
                }
                .map { tx -> if (tx.amountSigned < 0L) -tx.amountSigned else tx.amountSigned }
            CatalogV4RefundPlanner.plan(
                LegacyHolding(
                    userId = row.userId,
                    itemId = row.itemId,
                    quantity = row.quantity,
                    consumable = item.isConsumable,
                    purchaseAmounts = paid,
                    consumedCount = consumedByKey[row.userId to row.itemId]?.toLong() ?: 0L,
                ),
            )
        }
        planned.forEach { refund ->
            database.walletDao().insertIgnore(
                WalletTransactionEntity(
                    id = Uuid.random().toString(),
                    userId = refund.userId,
                    type = LegacyCatalog.REFUND_TYPE,
                    amountSigned = refund.amount,
                    sourceType = LegacyCatalog.SOURCE_TYPE,
                    sourceId = refund.itemId,
                    createdAt = createdAt,
                    idempotencyKey = refund.idempotencyKey,
                ),
            )
        }
        val users = holdings.map { it.userId }.toSet()
        holdings.forEach { row ->
            database.inventoryDao().delete(row.userId, row.itemId)
            database.decorationSlotDao().clearItem(row.userId, row.itemId)
        }
        users.forEach { userId ->
            val state = database.companionDao().find(userId) ?: return@forEach
            if (state.equippedOutfitId != null && LegacyCatalog.isLegacy(state.equippedOutfitId)) {
                database.companionDao().updateOutfit(userId, null, createdAt)
            }
            if (state.equippedAccessoryId != null && LegacyCatalog.isLegacy(state.equippedAccessoryId)) {
                database.companionDao().updateAccessory(userId, null, createdAt)
            }
            if (state.equippedEyewearId != null && LegacyCatalog.isLegacy(state.equippedEyewearId)) {
                database.companionDao().updateEyewear(userId, null, createdAt)
            }
            if (state.equippedDecorationId != null && LegacyCatalog.isLegacy(state.equippedDecorationId)) {
                database.companionDao().updateDecoration(userId, null, createdAt)
            }
        }
        LegacyCatalog.ids.forEach { id ->
            database.shopDao().disableItem(id)
        }
        return planned.size
    }
}
