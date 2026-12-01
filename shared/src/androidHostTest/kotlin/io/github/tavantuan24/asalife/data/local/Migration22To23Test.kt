package io.github.tavantuan24.asalife.data.local

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.platform.app.InstrumentationRegistry
import io.github.tavantuan24.asalife.data.local.migration.Migration22To23
import java.io.File
import kotlin.test.assertEquals
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class Migration22To23Test {
    private val fixture = FileDatabaseFixture()

    @After
    fun tearDown() = fixture.close()

    @Test
    fun existingSettingsKeepTheirValuesAndStartWithDefaultPersonality() {
        val file = File(fixture.directory, "helper23.db")
        SchemaDatabaseFixture.createVersion(file, 22)
        BundledSQLiteDriver().open(file.absolutePath).use { seed ->
            seed.execSQL("INSERT INTO user_profiles (id, displayName, preferredMode, createdAt, nameProvided) VALUES ('lan', 'Lan', 'UNSET', 1, 1)")
            seed.execSQL(
                """
                INSERT INTO app_settings (userId, onboardingComplete, soundEnabled, themeChoice, chatOnline)
                VALUES ('lan', 1, 0, 'DARK', 1)
                """.trimIndent(),
            )
        }
        val helper = MigrationTestHelper(
            InstrumentationRegistry.getInstrumentation(),
            file,
            BundledSQLiteDriver(),
            AsaLifeDatabase::class,
            databaseFactory = { AsaDatabaseConstructor.initialize() },
        )
        helper.runMigrationsAndValidate(23, listOf(Migration22To23)).use { migrated ->
            migrated.prepare(
                "SELECT themeChoice, chatOnline, chatPersonality, chatPersonalityCustom FROM app_settings WHERE userId = 'lan'",
            ).use { row ->
                check(row.step())
                assertEquals("DARK", row.getText(0))
                assertEquals(1L, row.getLong(1))
                assertEquals("CHEERFUL", row.getText(2))
                assertEquals("", row.getText(3))
            }
        }
    }
}
