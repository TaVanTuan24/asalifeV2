package io.github.tavantuan24.asalife.data.local.migration

import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/**
 * AsaHome (ASAHOME_DATA_SCHEMA §4, ADR-006): additive only. Creates the 11 `asahome_*` tables and
 * their indices with SQL copied verbatim from the generated `16.json`. No existing table is altered
 * and no data is written; catalog rows and the Starter Room are seeded after open by
 * `AsaHomeSeeder`, so fresh installs and upgrades share one code path.
 */
object Migration15To16 : Migration(15, 16) {
    internal val STATEMENTS: List<String> =
        listOf(
            "CREATE TABLE IF NOT EXISTS `asahome_house_catalog` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `price` INTEGER NOT NULL, `tier` INTEGER NOT NULL, `enabled` INTEGER NOT NULL, `assetKey` TEXT NOT NULL, `catalogVersion` INTEGER NOT NULL, PRIMARY KEY(`id`))",
            "CREATE TABLE IF NOT EXISTS `asahome_room_catalog` (`houseId` TEXT NOT NULL, `roomId` TEXT NOT NULL, `name` TEXT NOT NULL, `gridWidth` INTEGER NOT NULL, `gridHeight` INTEGER NOT NULL, `blockedTilesJson` TEXT NOT NULL, `doorTilesJson` TEXT NOT NULL, `defaultWallStyleId` TEXT NOT NULL, `defaultFloorStyleId` TEXT NOT NULL, `unlockedByDefault` INTEGER NOT NULL, `sortOrder` INTEGER NOT NULL, PRIMARY KEY(`houseId`, `roomId`), FOREIGN KEY(`houseId`) REFERENCES `asahome_house_catalog`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION )",
            "CREATE INDEX IF NOT EXISTS `index_asahome_room_catalog_houseId` ON `asahome_room_catalog` (`houseId`)",
            "CREATE TABLE IF NOT EXISTS `asahome_furniture_catalog` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `category` TEXT NOT NULL, `price` INTEGER NOT NULL, `footprintW` INTEGER NOT NULL, `footprintH` INTEGER NOT NULL, `allowedRotationsMask` INTEGER NOT NULL, `layer` TEXT NOT NULL, `hasSurface` INTEGER NOT NULL, `walkable` INTEGER NOT NULL, `interaction` TEXT, `interactionSpotsJson` TEXT NOT NULL, `spriteKey` TEXT NOT NULL, `minHouseTier` INTEGER NOT NULL, `enabled` INTEGER NOT NULL, `catalogVersion` INTEGER NOT NULL, PRIMARY KEY(`id`))",
            "CREATE TABLE IF NOT EXISTS `asahome_owned_houses` (`userId` TEXT NOT NULL, `houseId` TEXT NOT NULL, `acquiredAt` INTEGER NOT NULL, `purchaseTransactionId` TEXT, PRIMARY KEY(`userId`, `houseId`), FOREIGN KEY(`userId`) REFERENCES `user_profiles`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION , FOREIGN KEY(`houseId`) REFERENCES `asahome_house_catalog`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION )",
            "CREATE INDEX IF NOT EXISTS `index_asahome_owned_houses_houseId` ON `asahome_owned_houses` (`houseId`)",
            "CREATE TABLE IF NOT EXISTS `asahome_state` (`userId` TEXT NOT NULL, `activeHouseId` TEXT NOT NULL, `activeRoomId` TEXT NOT NULL, `layoutRevision` INTEGER NOT NULL, `asaRoomId` TEXT, `asaX` INTEGER, `asaY` INTEGER, `asaFacing` TEXT, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`userId`), FOREIGN KEY(`userId`) REFERENCES `user_profiles`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION )",
            "CREATE TABLE IF NOT EXISTS `asahome_furniture_inventory` (`userId` TEXT NOT NULL, `furnitureId` TEXT NOT NULL, `quantity` INTEGER NOT NULL, PRIMARY KEY(`userId`, `furnitureId`), FOREIGN KEY(`userId`) REFERENCES `user_profiles`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION , FOREIGN KEY(`furnitureId`) REFERENCES `asahome_furniture_catalog`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION )",
            "CREATE INDEX IF NOT EXISTS `index_asahome_furniture_inventory_furnitureId` ON `asahome_furniture_inventory` (`furnitureId`)",
            "CREATE TABLE IF NOT EXISTS `asahome_placements` (`id` TEXT NOT NULL, `userId` TEXT NOT NULL, `houseId` TEXT NOT NULL, `roomId` TEXT NOT NULL, `furnitureId` TEXT NOT NULL, `gridX` INTEGER NOT NULL, `gridY` INTEGER NOT NULL, `rotation` INTEGER NOT NULL, `layer` TEXT NOT NULL, `parentPlacementId` TEXT, `placedAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`userId`) REFERENCES `user_profiles`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION , FOREIGN KEY(`furnitureId`) REFERENCES `asahome_furniture_catalog`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION )",
            "CREATE INDEX IF NOT EXISTS `index_asahome_placements_userId_houseId_roomId` ON `asahome_placements` (`userId`, `houseId`, `roomId`)",
            "CREATE INDEX IF NOT EXISTS `index_asahome_placements_furnitureId` ON `asahome_placements` (`furnitureId`)",
            "CREATE INDEX IF NOT EXISTS `index_asahome_placements_parentPlacementId` ON `asahome_placements` (`parentPlacementId`)",
            "CREATE TABLE IF NOT EXISTS `asahome_room_appearance` (`userId` TEXT NOT NULL, `houseId` TEXT NOT NULL, `roomId` TEXT NOT NULL, `wallStyleId` TEXT NOT NULL, `floorStyleId` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`userId`, `houseId`, `roomId`), FOREIGN KEY(`userId`) REFERENCES `user_profiles`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION )",
            "CREATE TABLE IF NOT EXISTS `asahome_projects` (`id` TEXT NOT NULL, `userId` TEXT NOT NULL, `houseId` TEXT NOT NULL, `projectDefId` TEXT NOT NULL, `status` TEXT NOT NULL, `startedAt` INTEGER NOT NULL, `completedAt` INTEGER, `purchaseTransactionId` TEXT, PRIMARY KEY(`id`), FOREIGN KEY(`userId`) REFERENCES `user_profiles`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION )",
            "CREATE INDEX IF NOT EXISTS `index_asahome_projects_userId_houseId` ON `asahome_projects` (`userId`, `houseId`)",
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_asahome_projects_userId_projectDefId` ON `asahome_projects` (`userId`, `projectDefId`)",
            "CREATE TABLE IF NOT EXISTS `asahome_purchases` (`operationId` TEXT NOT NULL, `userId` TEXT NOT NULL, `kind` TEXT NOT NULL, `itemId` TEXT NOT NULL, `quantity` INTEGER NOT NULL, `unitPrice` INTEGER NOT NULL, `transactionId` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`operationId`), FOREIGN KEY(`userId`) REFERENCES `user_profiles`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION , FOREIGN KEY(`transactionId`) REFERENCES `wallet_transactions`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION )",
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_asahome_purchases_transactionId` ON `asahome_purchases` (`transactionId`)",
            "CREATE INDEX IF NOT EXISTS `index_asahome_purchases_userId_createdAt` ON `asahome_purchases` (`userId`, `createdAt`)",
            "CREATE TABLE IF NOT EXISTS `asahome_meta` (`key` TEXT NOT NULL, `value` TEXT NOT NULL, PRIMARY KEY(`key`))",
        )

    override fun migrate(connection: SQLiteConnection) {
        STATEMENTS.forEach { connection.execSQL(it) }
    }
}
