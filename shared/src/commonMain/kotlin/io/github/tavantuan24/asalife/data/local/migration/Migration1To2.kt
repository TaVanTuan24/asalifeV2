package io.github.tavantuan24.asalife.data.local.migration

import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

object Migration1To2 : Migration(1, 2) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `quest_definitions` (`id` TEXT NOT NULL, `title` TEXT NOT NULL, `kind` TEXT NOT NULL, `rewardAmount` INTEGER NOT NULL, `dailyLimit` INTEGER NOT NULL, `enabled` INTEGER NOT NULL, PRIMARY KEY(`id`))
            """.trimIndent(),
        )
        connection.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `shop_items` (`id` TEXT NOT NULL, `type` TEXT NOT NULL, `name` TEXT NOT NULL, `price` INTEGER NOT NULL, `assetKey` TEXT NOT NULL, `isConsumable` INTEGER NOT NULL, `enabled` INTEGER NOT NULL, PRIMARY KEY(`id`))
            """.trimIndent(),
        )
        connection.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `app_settings` (`userId` TEXT NOT NULL, `onboardingComplete` INTEGER NOT NULL, `soundEnabled` INTEGER NOT NULL, `themeChoice` TEXT NOT NULL, PRIMARY KEY(`userId`), FOREIGN KEY(`userId`) REFERENCES `user_profiles`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION )
            """.trimIndent(),
        )
        connection.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `quest_progress` (`id` TEXT NOT NULL, `userId` TEXT NOT NULL, `questId` TEXT NOT NULL, `localDate` TEXT NOT NULL, `attempt` INTEGER NOT NULL, `zoneAtStart` TEXT NOT NULL, `status` TEXT NOT NULL, `elapsedMillis` INTEGER NOT NULL, `runningSinceElapsedMillis` INTEGER, `bootSessionId` TEXT, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`userId`) REFERENCES `user_profiles`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION , FOREIGN KEY(`questId`) REFERENCES `quest_definitions`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION )
            """.trimIndent(),
        )
        connection.execSQL(
            """
            CREATE UNIQUE INDEX IF NOT EXISTS `index_quest_progress_userId_questId_localDate_attempt` ON `quest_progress` (`userId`, `questId`, `localDate`, `attempt`)
            """.trimIndent(),
        )
        connection.execSQL(
            """
            CREATE INDEX IF NOT EXISTS `index_quest_progress_questId` ON `quest_progress` (`questId`)
            """.trimIndent(),
        )
        connection.execSQL(
            """
            CREATE INDEX IF NOT EXISTS `index_quest_progress_userId_localDate` ON `quest_progress` (`userId`, `localDate`)
            """.trimIndent(),
        )
        connection.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `inventory_entries` (`userId` TEXT NOT NULL, `itemId` TEXT NOT NULL, `quantity` INTEGER NOT NULL, PRIMARY KEY(`userId`, `itemId`), FOREIGN KEY(`userId`) REFERENCES `user_profiles`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION , FOREIGN KEY(`itemId`) REFERENCES `shop_items`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION )
            """.trimIndent(),
        )
        connection.execSQL(
            """
            CREATE INDEX IF NOT EXISTS `index_inventory_entries_itemId` ON `inventory_entries` (`itemId`)
            """.trimIndent(),
        )
        connection.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `companion_states` (`userId` TEXT NOT NULL, `mood` TEXT NOT NULL, `currentPose` TEXT NOT NULL, `equippedOutfitId` TEXT, `equippedAccessoryId` TEXT, `equippedDecorationId` TEXT, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`userId`), FOREIGN KEY(`userId`) REFERENCES `user_profiles`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION , FOREIGN KEY(`equippedOutfitId`) REFERENCES `shop_items`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION , FOREIGN KEY(`equippedAccessoryId`) REFERENCES `shop_items`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION , FOREIGN KEY(`equippedDecorationId`) REFERENCES `shop_items`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION )
            """.trimIndent(),
        )
        connection.execSQL(
            """
            CREATE INDEX IF NOT EXISTS `index_companion_states_equippedOutfitId` ON `companion_states` (`equippedOutfitId`)
            """.trimIndent(),
        )
        connection.execSQL(
            """
            CREATE INDEX IF NOT EXISTS `index_companion_states_equippedAccessoryId` ON `companion_states` (`equippedAccessoryId`)
            """.trimIndent(),
        )
        connection.execSQL(
            """
            CREATE INDEX IF NOT EXISTS `index_companion_states_equippedDecorationId` ON `companion_states` (`equippedDecorationId`)
            """.trimIndent(),
        )
    }
}
