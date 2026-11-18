package io.github.tavantuan24.asalife.data.local.migration

import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/** The running or paused focus session. A null start means there is none. */
object Migration17To18 : Migration(17, 18) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE `app_settings` ADD COLUMN `focusStartedAt` INTEGER")
        connection.execSQL("ALTER TABLE `app_settings` ADD COLUMN `focusElapsedMs` INTEGER NOT NULL DEFAULT 0")
        connection.execSQL("ALTER TABLE `app_settings` ADD COLUMN `focusRunning` INTEGER NOT NULL DEFAULT 0")
    }
}
