package io.github.tavantuan24.asalife.data.local.migration

import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/**
 * Profile fields and local nudge bookkeeping. Existing rows keep their name,
 * chat privacy choice, and transcript. New flags default off / complete-enough
 * so an upgrade does not invent a "fill the form" notification.
 */
object Migration9To10 : Migration(9, 10) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE `user_profiles` ADD COLUMN `gender` TEXT")
        connection.execSQL("ALTER TABLE `user_profiles` ADD COLUMN `ageYears` INTEGER")
        connection.execSQL("ALTER TABLE `user_profiles` ADD COLUMN `occupation` TEXT")
        connection.execSQL("ALTER TABLE `user_profiles` ADD COLUMN `workSchedule` TEXT")
        connection.execSQL(
            "ALTER TABLE `app_settings` ADD COLUMN `profileIncomplete` INTEGER NOT NULL DEFAULT 0",
        )
        connection.execSQL(
            "ALTER TABLE `app_settings` ADD COLUMN `nudgesEnabled` INTEGER NOT NULL DEFAULT 0",
        )
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `nudge_state` (`userId` TEXT NOT NULL, `lastWaterAt` INTEGER NOT NULL, `lastLunchAt` INTEGER NOT NULL, `lastEodAt` INTEGER NOT NULL, `weekWindowStart` INTEGER NOT NULL, `weekCount` INTEGER NOT NULL, PRIMARY KEY(`userId`), FOREIGN KEY(`userId`) REFERENCES `user_profiles`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION )",
        )
    }
}
