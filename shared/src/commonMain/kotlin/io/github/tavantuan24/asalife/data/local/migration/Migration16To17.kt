package io.github.tavantuan24.asalife.data.local.migration

import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/** How often Asa's notes may come. Existing users keep the original pace. */
object Migration16To17 : Migration(16, 17) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE `app_settings` ADD COLUMN `nudgeFrequency` TEXT NOT NULL DEFAULT 'RARE'")
    }
}
