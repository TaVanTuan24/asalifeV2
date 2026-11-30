package io.github.tavantuan24.asalife.data.local

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import kotlin.test.assertEquals
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class Migration21To22Test {
    private val fixture = FileDatabaseFixture()

    @After
    fun tearDown() = fixture.close()

    @Test
    fun existingAlarmsKeepTheirSettingsAndStartWithAsaOff() {
        val file = File(fixture.directory, "helper22.db")
        SchemaDatabaseFixture.createVersion(file, 21)
        BundledSQLiteDriver().open(file.absolutePath).use { seed ->
            seed.execSQL("INSERT INTO user_profiles (id, displayName, preferredMode, createdAt, nameProvided) VALUES ('lan', 'Lan', 'UNSET', 1, 1)")
            seed.execSQL(
                """
                INSERT INTO alarms (
                    id, userId, label, hour, minute, weekdays, enabled, speechAssetKey,
                    createdAt, createdOrEditedAt, scheduledTriggerAt, dismissChallenge
                ) VALUES ('wake', 'lan', 'Dậy đi học', 6, 30, 31, 1, 'voice', 1, 1, NULL, 1)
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
        helper.runMigrationsAndValidate(22, emptyList()).use { migrated ->
            migrated.prepare("SELECT label, enabled, dismissChallenge, asaWakeUp, weatherCity FROM alarms").use { row ->
                check(row.step())
                assertEquals("Dậy đi học", row.getText(0))
                assertEquals(1L, row.getLong(1))
                assertEquals(1L, row.getLong(2))
                assertEquals(0L, row.getLong(3))
                assertEquals("", row.getText(4))
            }
        }
    }
}
