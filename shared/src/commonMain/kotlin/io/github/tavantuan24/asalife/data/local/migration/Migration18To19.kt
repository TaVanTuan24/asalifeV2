package io.github.tavantuan24.asalife.data.local.migration

import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/** Per-alarm "tap Asa 3 times to stop". Existing alarms keep a one-tap stop. */
object Migration18To19 : Migration(18, 19) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE `alarms` ADD COLUMN `dismissChallenge` INTEGER NOT NULL DEFAULT 0")
    }
}
