package io.github.tavantuan24.asalife.data.local.migration

import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/** Minutes before each schedule block to notify; 0 keeps reminders off. */
object Migration19To20 : Migration(19, 20) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE `app_settings` ADD COLUMN `scheduleReminderMinutes` INTEGER NOT NULL DEFAULT 0")
    }
}
