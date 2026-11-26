package io.github.tavantuan24.asalife.data.local

import androidx.room.migration.Migration
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.platform.app.InstrumentationRegistry
import io.github.tavantuan24.asalife.data.local.migration.Migration20To21
import java.io.File
import kotlin.test.assertEquals
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class Migration20To21Test {
    private val fixture = FileDatabaseFixture()

    @After
    fun tearDown() = fixture.close()

    @Test
    fun addsScheduleNowOnLock_defaultFalse_keepsRows() {
        val file = File(fixture.directory, "helper21.db")
        SchemaDatabaseFixture.createVersion(file, 20)
        val seed = BundledSQLiteDriver().open(file.absolutePath)
        try {
            seed.execSQL("INSERT INTO user_profiles (id, displayName, preferredMode, createdAt, nameProvided) VALUES ('lan', 'Lan', 'UNSET', 1700000000000, 1)")
            seed.execSQL("INSERT INTO app_settings (userId, onboardingComplete, soundEnabled, themeChoice, installId, chatOnline, personalGoal) VALUES ('lan', 1, 0, 'DARK', 'install-lan', 1, 'Đọc 20 trang')")
            seed.execSQL("INSERT INTO alarms (id, userId, label, hour, minute, weekdays, enabled, speechAssetKey, createdAt, createdOrEditedAt, scheduledTriggerAt) VALUES ('wake', 'lan', 'Dậy đi học', 6, 30, 31, 1, 'voice', 1700000000000, 1700000000000, NULL)")
        } finally {
            seed.close()
        }
        val helper = MigrationTestHelper(
            InstrumentationRegistry.getInstrumentation(),
            file,
            BundledSQLiteDriver(),
            AsaLifeDatabase::class,
            databaseFactory = { AsaDatabaseConstructor.initialize() },
        )
        val migrated = helper.runMigrationsAndValidate(21, listOf<Migration>(Migration20To21))
        try {
            fun one(sql: String): String = migrated.prepare(sql).use { statement ->
                check(statement.step())
                statement.getText(0)
            }
            assertEquals("0", one("SELECT scheduleNowOnLock FROM app_settings WHERE userId = 'lan'"))
            assertEquals("0", one("SELECT scheduleReminderMinutes FROM app_settings WHERE userId = 'lan'"))
            assertEquals("Dậy đi học|6|30|31|1", one("SELECT label || '|' || hour || '|' || minute || '|' || weekdays || '|' || enabled FROM alarms WHERE id = 'wake'"))
            assertEquals("Đọc 20 trang", one("SELECT personalGoal FROM app_settings WHERE userId = 'lan'"))
            assertEquals("DARK", one("SELECT themeChoice FROM app_settings WHERE userId = 'lan'"))
            assertEquals("install-lan", one("SELECT installId FROM app_settings WHERE userId = 'lan'"))
            assertEquals("1", one("SELECT chatOnline FROM app_settings WHERE userId = 'lan'"))
        } finally {
            migrated.close()
        }
    }
}
