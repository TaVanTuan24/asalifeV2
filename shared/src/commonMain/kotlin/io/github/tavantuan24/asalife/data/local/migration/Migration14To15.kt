package io.github.tavantuan24.asalife.data.local.migration

import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/**
 * Separates offline chat from the online opt-in. Everyone starts offline with no
 * consent recorded; the legacy chatPrivacyAccepted flag is left untouched and is
 * not treated as consent for the new scope.
 */
object Migration14To15 : Migration(14, 15) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE `app_settings` ADD COLUMN `chatOnline` INTEGER NOT NULL DEFAULT 0")
        connection.execSQL("ALTER TABLE `app_settings` ADD COLUMN `chatConsentVersion` INTEGER NOT NULL DEFAULT 0")
        connection.execSQL("ALTER TABLE `app_settings` ADD COLUMN `chatShareProfile` INTEGER NOT NULL DEFAULT 0")
    }
}
