package io.github.tavantuan24.asalife.data.local.migration

import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL
import io.github.tavantuan24.asalife.data.local.CatalogV4RefundPlanner
import io.github.tavantuan24.asalife.data.local.LegacyCatalog
import io.github.tavantuan24.asalife.data.local.LegacyHolding
import io.github.tavantuan24.asalife.domain.model.ShopSeeds
import io.github.tavantuan24.asalife.domain.time.TimeEnvironment
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

class Migration3To4(
    private val time: TimeEnvironment,
) : Migration(3, 4) {
    @OptIn(ExperimentalUuidApi::class)
    override fun migrate(connection: SQLiteConnection) {
        val createdAt = time.snapshot().instant.toEpochMilliseconds()
        rebuildCompanion(connection)
        connection.execSQL("ALTER TABLE `shop_items` ADD COLUMN `roomSlot` TEXT")
        connection.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `decoration_slots` (`userId` TEXT NOT NULL, `slot` TEXT NOT NULL, `itemId` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`userId`, `slot`), FOREIGN KEY(`userId`) REFERENCES `user_profiles`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION , FOREIGN KEY(`itemId`) REFERENCES `shop_items`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION )
            """.trimIndent(),
        )
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_decoration_slots_itemId` ON `decoration_slots` (`itemId`)",
        )
        insertCurrentCatalog(connection)
        transferDecorationSlots(connection)
        refundLegacyInventory(connection, createdAt)
        clearLegacyInventory(connection)
        unequipLegacy(connection)
        disableLegacy(connection)
    }

    private fun rebuildCompanion(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE companion_states RENAME TO companion_states_old")
        connection.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `companion_states` (`userId` TEXT NOT NULL, `mood` TEXT NOT NULL, `currentPose` TEXT NOT NULL, `equippedOutfitId` TEXT, `equippedAccessoryId` TEXT, `equippedDecorationId` TEXT, `updatedAt` INTEGER NOT NULL, `equippedEyewearId` TEXT, PRIMARY KEY(`userId`), FOREIGN KEY(`userId`) REFERENCES `user_profiles`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION , FOREIGN KEY(`equippedOutfitId`) REFERENCES `shop_items`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION , FOREIGN KEY(`equippedAccessoryId`) REFERENCES `shop_items`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION , FOREIGN KEY(`equippedDecorationId`) REFERENCES `shop_items`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION , FOREIGN KEY(`equippedEyewearId`) REFERENCES `shop_items`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION )
            """.trimIndent(),
        )
        connection.execSQL(
            """
            INSERT INTO companion_states (userId, mood, currentPose, equippedOutfitId, equippedAccessoryId, equippedDecorationId, updatedAt, equippedEyewearId)
            SELECT userId, mood, currentPose, equippedOutfitId, equippedAccessoryId, equippedDecorationId, updatedAt, NULL FROM companion_states_old
            """.trimIndent(),
        )
        connection.execSQL("DROP TABLE companion_states_old")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_companion_states_equippedOutfitId` ON `companion_states` (`equippedOutfitId`)")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_companion_states_equippedAccessoryId` ON `companion_states` (`equippedAccessoryId`)")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_companion_states_equippedDecorationId` ON `companion_states` (`equippedDecorationId`)")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_companion_states_equippedEyewearId` ON `companion_states` (`equippedEyewearId`)")
    }

    private fun transferDecorationSlots(connection: SQLiteConnection) {
        ShopSeeds.all.forEach { seed ->
            val slot = seed.roomSlot ?: return@forEach
            if (LegacyCatalog.isLegacy(seed.id)) return@forEach
            connection.prepare(
                """
                INSERT OR IGNORE INTO decoration_slots (userId, slot, itemId, updatedAt)
                SELECT c.userId, ?, c.equippedDecorationId, c.updatedAt
                FROM companion_states AS c
                WHERE c.equippedDecorationId = ?
                AND EXISTS (
                    SELECT 1 FROM inventory_entries AS i
                    WHERE i.userId = c.userId AND i.itemId = c.equippedDecorationId AND i.quantity > 0
                )
                """.trimIndent(),
            ).use { statement ->
                statement.bindText(1, slot.name)
                statement.bindText(2, seed.id)
                statement.step()
            }
        }
    }

    @OptIn(ExperimentalUuidApi::class)
    private fun refundLegacyInventory(connection: SQLiteConnection, createdAt: Long) {
        val placeholders = LegacyCatalog.ids.joinToString(",") { "?" }
        val purchases = mutableMapOf<Pair<String, String>, MutableList<Long>>()
        val consumed = mutableMapOf<Pair<String, String>, Long>()
        connection.prepare(
            """
            SELECT userId, itemId, COUNT(*)
            FROM item_consumptions
            WHERE itemId IN ($placeholders)
            GROUP BY userId, itemId
            """.trimIndent(),
        ).use { statement ->
            LegacyCatalog.ids.forEachIndexed { index, id -> statement.bindText(index + 1, id) }
            while (statement.step()) {
                consumed[statement.getText(0) to statement.getText(1)] = statement.getLong(2)
            }
        }
        connection.prepare(
            """
            SELECT userId, sourceId, amountSigned
            FROM wallet_transactions
            WHERE type = 'PURCHASE' AND sourceType = 'SHOP_ITEM' AND sourceId IN ($placeholders)
            ORDER BY createdAt ASC, id ASC
            """.trimIndent(),
        ).use { statement ->
            LegacyCatalog.ids.forEachIndexed { index, id -> statement.bindText(index + 1, id) }
            while (statement.step()) {
                val amount = statement.getLong(2)
                val paid = if (amount < 0L) -amount else amount
                purchases.getOrPut(statement.getText(0) to statement.getText(1)) { mutableListOf() }.add(paid)
            }
        }
        val holdings = mutableListOf<LegacyHolding>()
        connection.prepare(
            """
            SELECT i.userId, i.itemId, i.quantity, s.isConsumable
            FROM inventory_entries AS i
            JOIN shop_items AS s ON s.id = i.itemId
            WHERE i.itemId IN ($placeholders)
            """.trimIndent(),
        ).use { statement ->
            LegacyCatalog.ids.forEachIndexed { index, id -> statement.bindText(index + 1, id) }
            while (statement.step()) {
                val userId = statement.getText(0)
                val itemId = statement.getText(1)
                holdings += LegacyHolding(
                    userId = userId,
                    itemId = itemId,
                    quantity = statement.getLong(2),
                    consumable = statement.getLong(3) != 0L,
                    purchaseAmounts = purchases[userId to itemId].orEmpty(),
                    consumedCount = consumed[userId to itemId] ?: 0L,
                )
            }
        }
        // planAll clamps a refund total to Long.MAX_VALUE. This migration must not
        // throw, or Room would leave the file unopenable.
        CatalogV4RefundPlanner.planAll(holdings).forEach { refund ->
            connection.prepare(
                """
                INSERT OR IGNORE INTO wallet_transactions
                    (id, userId, type, amountSigned, sourceType, sourceId, createdAt, idempotencyKey)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """.trimIndent(),
            ).use { statement ->
                statement.bindText(1, Uuid.random().toString())
                statement.bindText(2, refund.userId)
                statement.bindText(3, LegacyCatalog.REFUND_TYPE)
                statement.bindLong(4, refund.amount)
                statement.bindText(5, LegacyCatalog.SOURCE_TYPE)
                statement.bindText(6, refund.itemId)
                statement.bindLong(7, createdAt)
                statement.bindText(8, refund.idempotencyKey)
                statement.step()
            }
        }
    }

    private fun clearLegacyInventory(connection: SQLiteConnection) {
        connection.prepare(
            "DELETE FROM inventory_entries WHERE itemId IN (${LegacyCatalog.ids.joinToString(",") { "?" }})",
        ).use { statement ->
            LegacyCatalog.ids.forEachIndexed { index, id -> statement.bindText(index + 1, id) }
            statement.step()
        }
    }

    private fun unequipLegacy(connection: SQLiteConnection) {
        val placeholders = LegacyCatalog.ids.joinToString(",") { "?" }
        listOf("equippedOutfitId", "equippedAccessoryId", "equippedDecorationId", "equippedEyewearId").forEach { column ->
            connection.prepare(
                "UPDATE companion_states SET $column = NULL WHERE $column IN ($placeholders)",
            ).use { statement ->
                LegacyCatalog.ids.forEachIndexed { index, id -> statement.bindText(index + 1, id) }
                statement.step()
            }
        }
    }

    private fun disableLegacy(connection: SQLiteConnection) {
        connection.prepare(
            "UPDATE shop_items SET enabled = 0 WHERE id IN (${LegacyCatalog.ids.joinToString(",") { "?" }})",
        ).use { statement ->
            LegacyCatalog.ids.forEachIndexed { index, id -> statement.bindText(index + 1, id) }
            statement.step()
        }
    }

    private fun insertCurrentCatalog(connection: SQLiteConnection) {
        ShopSeeds.all.forEach { seed ->
            connection.prepare(
                """
                INSERT OR IGNORE INTO shop_items
                    (id, type, name, price, assetKey, isConsumable, enabled, roomSlot)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """.trimIndent(),
            ).use { statement ->
                statement.bindText(1, seed.id)
                statement.bindText(2, seed.type)
                statement.bindText(3, seed.name)
                statement.bindLong(4, seed.price)
                statement.bindText(5, seed.assetKey)
                statement.bindLong(6, if (seed.isConsumable) 1L else 0L)
                statement.bindLong(7, if (seed.enabled) 1L else 0L)
                if (seed.roomSlot == null) statement.bindNull(8) else statement.bindText(8, seed.roomSlot.name)
                statement.step()
            }
            if (seed.roomSlot != null) {
                connection.prepare("UPDATE shop_items SET roomSlot = ? WHERE id = ?").use { statement ->
                    statement.bindText(1, seed.roomSlot.name)
                    statement.bindText(2, seed.id)
                    statement.step()
                }
            }
        }
    }
}
