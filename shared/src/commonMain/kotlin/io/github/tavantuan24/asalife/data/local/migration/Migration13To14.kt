package io.github.tavantuan24.asalife.data.local.migration

import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/**
 * Remembers which planner section and schedule view the user last chose.
 * Existing product rows, rewards, masks, exceptions and privacy flags stay put.
 */
object Migration13To14 : Migration(13, 14) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "ALTER TABLE `app_settings` ADD COLUMN `plannerSection` TEXT NOT NULL DEFAULT 'Schedule'",
        )
        connection.execSQL(
            "ALTER TABLE `app_settings` ADD COLUMN `scheduleView` TEXT NOT NULL DEFAULT 'Day'",
        )
    }
}
