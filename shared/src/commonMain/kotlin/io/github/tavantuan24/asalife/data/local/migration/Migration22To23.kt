package io.github.tavantuan24.asalife.data.local.migration

import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

object Migration22To23 : Migration(22, 23) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE `app_settings` ADD COLUMN `chatPersonality` TEXT NOT NULL DEFAULT 'CHEERFUL'")
        connection.execSQL("ALTER TABLE `app_settings` ADD COLUMN `chatPersonalityCustom` TEXT NOT NULL DEFAULT ''")
    }
}
