package io.github.tavantuan24.asalife.data.local.migration

import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/**
 * Adds alarm storage. Existing rows are not rewritten.
 * The CREATE statements are replaced with Room's exported SQL after schema
 * generation so the migrated file matches schema 5.
 */
object Migration4To5 : Migration(4, 5) {
    override fun migrate(connection: SQLiteConnection) {
        STATEMENTS.forEach { connection.execSQL(it) }
    }

    val STATEMENTS = listOf(
        """
        CREATE TABLE IF NOT EXISTS `alarms` (`id` TEXT NOT NULL, `userId` TEXT NOT NULL, `label` TEXT NOT NULL, `hour` INTEGER NOT NULL, `minute` INTEGER NOT NULL, `weekdays` INTEGER NOT NULL, `enabled` INTEGER NOT NULL, `speechAssetKey` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `createdOrEditedAt` INTEGER NOT NULL, `scheduledTriggerAt` INTEGER, PRIMARY KEY(`id`), FOREIGN KEY(`userId`) REFERENCES `user_profiles`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION )
        """.trimIndent(),
        "CREATE INDEX IF NOT EXISTS `index_alarms_userId` ON `alarms` (`userId`)",
        """
        CREATE TABLE IF NOT EXISTS `alarm_sessions` (`sessionId` TEXT NOT NULL, `alarmId` TEXT NOT NULL, `userId` TEXT NOT NULL, `scheduledAt` INTEGER NOT NULL, `phase` TEXT NOT NULL, `snoozeCount` INTEGER NOT NULL, `ringStartedAt` INTEGER NOT NULL, `snoozeUntil` INTEGER, `systemTriggered` INTEGER NOT NULL, `createdOrEditedAt` INTEGER NOT NULL, `rewardClaimed` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`sessionId`), FOREIGN KEY(`userId`) REFERENCES `user_profiles`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION , FOREIGN KEY(`alarmId`) REFERENCES `alarms`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION )
        """.trimIndent(),
        "CREATE INDEX IF NOT EXISTS `index_alarm_sessions_alarmId` ON `alarm_sessions` (`alarmId`)",
        "CREATE INDEX IF NOT EXISTS `index_alarm_sessions_userId` ON `alarm_sessions` (`userId`)",
        """
        CREATE TABLE IF NOT EXISTS `alarm_misses` (`alarmId` TEXT NOT NULL, `scheduledAt` INTEGER NOT NULL, `notifiedAt` INTEGER NOT NULL, PRIMARY KEY(`alarmId`, `scheduledAt`), FOREIGN KEY(`alarmId`) REFERENCES `alarms`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION )
        """.trimIndent(),
        "CREATE INDEX IF NOT EXISTS `index_alarm_misses_alarmId` ON `alarm_misses` (`alarmId`)",
        """
        CREATE TABLE IF NOT EXISTS `alarm_reward_claims` (`claimKey` TEXT NOT NULL, `userId` TEXT NOT NULL, `localDate` TEXT NOT NULL, `sessionId` TEXT NOT NULL, `transactionId` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`claimKey`), FOREIGN KEY(`userId`) REFERENCES `user_profiles`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION )
        """.trimIndent(),
        "CREATE INDEX IF NOT EXISTS `index_alarm_reward_claims_userId` ON `alarm_reward_claims` (`userId`)",
    )
}
