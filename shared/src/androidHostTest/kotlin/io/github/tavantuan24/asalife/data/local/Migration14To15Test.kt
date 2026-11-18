package io.github.tavantuan24.asalife.data.local

import androidx.room.migration.Migration
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.platform.app.InstrumentationRegistry
import io.github.tavantuan24.asalife.data.local.migration.Migration14To15
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class Migration14To15Test {
    private val fixture = FileDatabaseFixture()

    @After
    fun tearDown() = fixture.close()

    @Test
    fun addsChatColumnsWithOfflineDefaults_andKeepsRows() {
        val file = File(fixture.directory, "helper15.db")
        SchemaDatabaseFixture.createVersion(file, 14)
        val seed = BundledSQLiteDriver().open(file.absolutePath)
        try {
            seed.execSQL("INSERT INTO user_profiles (id, displayName, preferredMode, createdAt, nameProvided) VALUES ('lan', 'Lan', 'UNSET', 1700000000000, 1)")
            seed.execSQL("INSERT INTO app_settings (userId, onboardingComplete, soundEnabled, themeChoice, installId, chatPrivacyAccepted, ttsAutoRead) VALUES ('lan', 1, 0, 'DARK', 'install-lan', 1, 1)")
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
        val migrated = helper.runMigrationsAndValidate(15, listOf<Migration>(Migration14To15))
        try {
            fun one(sql: String): String = migrated.prepare(sql).use { statement ->
                check(statement.step())
                statement.getText(0)
            }
            assertEquals("0", one("SELECT chatOnline FROM app_settings WHERE userId = 'lan'"))
            assertEquals("0", one("SELECT chatConsentVersion FROM app_settings WHERE userId = 'lan'"))
            assertEquals("0", one("SELECT chatShareProfile FROM app_settings WHERE userId = 'lan'"))
            // The legacy flag stays as it was; it is simply no longer read as consent.
            assertEquals("1", one("SELECT chatPrivacyAccepted FROM app_settings WHERE userId = 'lan'"))
            assertEquals("DARK", one("SELECT themeChoice FROM app_settings WHERE userId = 'lan'"))
            assertEquals("install-lan", one("SELECT installId FROM app_settings WHERE userId = 'lan'"))
            assertEquals("1", one("SELECT ttsAutoRead FROM app_settings WHERE userId = 'lan'"))
            assertTrue(one("SELECT COUNT(*) FROM user_profiles") == "1")
        } finally {
            migrated.close()
        }
    }

    @Test
    fun legacyChatIdentityAndConsent_surviveWithoutNewSendConsent() {
        val file = File(fixture.directory, "legacy15.db")
        SchemaDatabaseFixture.createVersion(file, 14)
        val seed = BundledSQLiteDriver().open(file.absolutePath)
        try {
            seed.execSQL("INSERT INTO user_profiles (id, displayName, preferredMode, createdAt, nameProvided) VALUES ('lan', 'Lan', 'UNSET', 1700000000000, 1)")
            seed.execSQL("INSERT INTO app_settings (userId, onboardingComplete, soundEnabled, themeChoice, installId, chatPrivacyAccepted, ttsAutoRead) VALUES ('lan', 1, 0, 'DARK', 'install-lan', 1, 1)")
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
        val migrated = helper.runMigrationsAndValidate(15, listOf<Migration>(Migration14To15))
        try {
            fun one(sql: String): String = migrated.prepare(sql).use { statement ->
                check(statement.step())
                statement.getText(0)
            }
            assertEquals("install-lan", one("SELECT installId FROM app_settings WHERE userId = 'lan'"))
            assertEquals("1", one("SELECT chatPrivacyAccepted FROM app_settings WHERE userId = 'lan'"))
            assertEquals("0", one("SELECT chatConsentVersion FROM app_settings WHERE userId = 'lan'"))
            assertEquals("0", one("SELECT chatOnline FROM app_settings WHERE userId = 'lan'"))
        } finally {
            migrated.close()
        }
    }
}
