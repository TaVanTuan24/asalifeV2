package io.github.tavantuan24.asalife.data.local

import androidx.room.migration.Migration
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.platform.app.InstrumentationRegistry
import io.github.tavantuan24.asalife.data.local.migration.Migration17To18
import java.io.File
import kotlin.test.assertEquals
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class Migration17To18Test {
    private val fixture = FileDatabaseFixture()

    @After
    fun tearDown() = fixture.close()

    @Test
    fun noFocusSession_andSettingsKept() {
        val file = File(fixture.directory, "helper18.db")
        SchemaDatabaseFixture.createVersion(file, 17)
        val seed = BundledSQLiteDriver().open(file.absolutePath)
        try {
            seed.execSQL("INSERT INTO user_profiles (id, displayName, preferredMode, createdAt, nameProvided) VALUES ('lan', 'Lan', 'UNSET', 1700000000000, 1)")
            seed.execSQL("INSERT INTO app_settings (userId, onboardingComplete, soundEnabled, themeChoice, installId, chatOnline, personalGoal) VALUES ('lan', 1, 0, 'DARK', 'install-lan', 1, 'Đọc 20 trang')")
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
        val migrated = helper.runMigrationsAndValidate(18, listOf<Migration>(Migration17To18))
        try {
            fun one(sql: String): String = migrated.prepare(sql).use { statement ->
                check(statement.step())
                statement.getText(0)
            }
            assertEquals("NULL|0|0", one("SELECT IFNULL(focusStartedAt, 'NULL') || '|' || focusElapsedMs || '|' || focusRunning FROM app_settings WHERE userId = 'lan'"))
            assertEquals("Đọc 20 trang", one("SELECT personalGoal FROM app_settings WHERE userId = 'lan'"))
            assertEquals("DARK", one("SELECT themeChoice FROM app_settings WHERE userId = 'lan'"))
            assertEquals("install-lan", one("SELECT installId FROM app_settings WHERE userId = 'lan'"))
            assertEquals("1", one("SELECT chatOnline FROM app_settings WHERE userId = 'lan'"))
        } finally {
            migrated.close()
        }
    }
}
