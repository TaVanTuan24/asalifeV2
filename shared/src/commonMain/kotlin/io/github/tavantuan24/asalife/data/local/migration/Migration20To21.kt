package io.github.tavantuan24.asalife.data.local.migration

import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/** Opt-in "schedule now" line on the lock screen; starts off. */
object Migration20To21 : Migration(20, 21) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE `app_settings` ADD COLUMN `scheduleNowOnLock` INTEGER NOT NULL DEFAULT 0")
    }
}
