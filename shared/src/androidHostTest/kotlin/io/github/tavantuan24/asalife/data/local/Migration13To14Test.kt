package io.github.tavantuan24.asalife.data.local

import androidx.room.Room
import androidx.room.migration.Migration
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.SQLiteConnection
import androidx.room.useWriterConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.platform.app.InstrumentationRegistry
import io.github.tavantuan24.asalife.data.local.migration.Migration13To14
import io.github.tavantuan24.asalife.data.repository.RoomProfileRepository
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class Migration13To14Test {
    private val fixture = FileDatabaseFixture()

    @After
    fun tearDown() = fixture.close()

    @Test
    fun helper_validates14AndAddsOnlyPresentationColumns() {
        val file = File(fixture.directory, "helper.db")
        SchemaDatabaseFixture.createVersion(file, 13)
        raw(file) {
            it.execSQL("INSERT INTO user_profiles (id, displayName, preferredMode, createdAt, nameProvided) VALUES ('lan', 'Lan', 'UNSET', 1700000000000, 1)")
            it.execSQL("INSERT INTO app_settings (userId, onboardingComplete, soundEnabled, themeChoice, installId) VALUES ('lan', 1, 0, 'DARK', 'install-lan')")
        }
        val migrated = helper(file).runMigrationsAndValidate(14, listOf(Migration13To14))
        try {
            assertEquals(listOf("Schedule"), migrated.cell("SELECT plannerSection FROM app_settings WHERE userId = 'lan'"))
            assertEquals(listOf("Day"), migrated.cell("SELECT scheduleView FROM app_settings WHERE userId = 'lan'"))
            assertEquals(listOf("DARK"), migrated.cell("SELECT themeChoice FROM app_settings WHERE userId = 'lan'"))
            assertEquals(listOf("install-lan"), migrated.cell("SELECT installId FROM app_settings WHERE userId = 'lan'"))
            val columns = migrated.cell("SELECT name FROM pragma_table_info('app_settings')")
            assertTrue(columns.contains("plannerSection"))
            assertTrue(columns.contains("scheduleView"))
            assertEquals(emptyList(), migrated.cell("PRAGMA foreign_key_check"))
        } finally {
            migrated.close()
        }
    }

    @Test
    fun room12And13_upgradePreservesEveryProductRowAndPreference() = runBlocking {
        val from12 = File(fixture.directory, "from12.db")
        SchemaDatabaseFixture.createVersion(from12, 12)
        seed(from12)
        val opened = createAndroidDatabase(androidx.test.core.app.ApplicationProvider.getApplicationContext(), from12, Dispatchers.IO, fixture.time)
        assertEquals("DARK", opened.settingsDao().find("lan")?.themeChoice)
        assertEquals("Schedule", opened.settingsDao().find("lan")?.plannerSection)
        assertEquals("Day", opened.settingsDao().find("lan")?.scheduleView)
        assertEquals(50L, opened.walletDao().balance("lan"))
        assertEquals(24L, opened.useWriterConnection { it.longOf("PRAGMA user_version") })
        opened.close()

        val from13 = File(fixture.directory, "from13.db")
        SchemaDatabaseFixture.createVersion(from13, 13)
        seed(from13)
        val again = createAndroidDatabase(androidx.test.core.app.ApplicationProvider.getApplicationContext(), from13, Dispatchers.IO, fixture.time)
        assertEquals("Lan", again.profileDao().findProfile()?.displayName)
        assertEquals(1, again.alarmDao().count("lan"))
        assertEquals("Schedule", again.settingsDao().find("lan")?.plannerSection)
        again.close()
    }

    @Test
    fun freshAndMigrated14_haveMatchingSchemaAndDefaults() = runBlocking {
        val fresh = fixture.open()
        val seeded = RoomProfileRepository(fresh, fixture.time).initialize()
        assertEquals("Schedule", fresh.settingsDao().find(seeded.id)?.plannerSection)
        assertEquals("Day", fresh.settingsDao().find(seeded.id)?.scheduleView)
        val freshColumns = fresh.useWriterConnection { it.lines("SELECT name FROM pragma_table_info('app_settings') ORDER BY cid") }
        fresh.close()

        val migratedFile = File(fixture.directory, "migrated.db")
        SchemaDatabaseFixture.createVersion(migratedFile, 13)
        val migrated = createAndroidDatabase(androidx.test.core.app.ApplicationProvider.getApplicationContext(), migratedFile, Dispatchers.IO, fixture.time)
        val migratedColumns = migrated.useWriterConnection { it.lines("SELECT name FROM pragma_table_info('app_settings') ORDER BY cid") }
        assertEquals(freshColumns, migratedColumns)
        assertEquals(24L, migrated.useWriterConnection { it.longOf("PRAGMA user_version") })
        migrated.close()
    }

    @Test
    fun failedMigration_rollsBackAndRetryKeepsOriginalRows() = runBlocking {
        val file = File(fixture.directory, "rollback.db")
        SchemaDatabaseFixture.createVersion(file, 13)
        seed(file)
        val boom = object : Migration(13, 14) {
            override fun migrate(connection: SQLiteConnection) {
                Migration13To14.migrate(connection)
                error("wp4 test failure")
            }
        }
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val broken = Room.databaseBuilder<AsaLifeDatabase>(context, file.absolutePath)
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .addMigrations(boom, io.github.tavantuan24.asalife.data.local.migration.Migration14To15, io.github.tavantuan24.asalife.data.local.migration.Migration15To16, io.github.tavantuan24.asalife.data.local.migration.Migration16To17, io.github.tavantuan24.asalife.data.local.migration.Migration17To18, io.github.tavantuan24.asalife.data.local.migration.Migration18To19, io.github.tavantuan24.asalife.data.local.migration.Migration19To20, io.github.tavantuan24.asalife.data.local.migration.Migration20To21, io.github.tavantuan24.asalife.data.local.migration.Migration22To23, io.github.tavantuan24.asalife.data.local.migration.Migration23To24)
            .build()
        try {
            broken.profileDao().findProfile()
            kotlin.test.fail("migration should fail")
        } catch (expected: Exception) {
            val detail = generateSequence(expected as Throwable?) { it.cause }.joinToString(" | ") { it.message.orEmpty() }
            assertTrue(detail.contains("wp4 test failure"), detail)
        } finally {
            broken.close()
        }
        assertEquals("13", rawValue(file, "PRAGMA user_version"))
        assertEquals("DARK", rawValue(file, "SELECT themeChoice FROM app_settings WHERE userId = 'lan'"))
        assertEquals("gift-lan", rawValue(file, "SELECT id FROM wallet_transactions WHERE userId = 'lan'"))
        assertEquals("0", rawValue(file, "SELECT COUNT(*) FROM pragma_table_info('app_settings') WHERE name = 'plannerSection'"))
        val recovered = createAndroidDatabase(androidx.test.core.app.ApplicationProvider.getApplicationContext(), file, Dispatchers.IO, fixture.time)
        assertEquals("Schedule", recovered.settingsDao().find("lan")?.plannerSection)
        assertEquals("Day", recovered.settingsDao().find("lan")?.scheduleView)
        assertEquals(50L, recovered.walletDao().balance("lan"))
        assertEquals(24L, recovered.useWriterConnection { it.longOf("PRAGMA user_version") })
        recovered.close()
    }

    private fun helper(file: File) = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        file,
        BundledSQLiteDriver(),
        AsaLifeDatabase::class,
        databaseFactory = { AsaDatabaseConstructor.initialize() },
    )
}

private fun seed(file: File) {
    raw(file) { connection ->
        connection.execSQL("INSERT INTO user_profiles (id, displayName, preferredMode, createdAt, nameProvided) VALUES ('lan', 'Lan', 'UNSET', 1700000000000, 1)")
        connection.execSQL("INSERT INTO app_settings (userId, onboardingComplete, soundEnabled, themeChoice, installId) VALUES ('lan', 1, 0, 'DARK', 'install-lan')")
        connection.execSQL("INSERT INTO wallet_transactions (id, userId, type, amountSigned, sourceType, sourceId, createdAt, idempotencyKey) VALUES ('gift-lan', 'lan', 'GIFT', 50, 'NEW_USER', 'new-user-v1', 1700000000000, 'gift:lan:new-user-v1')")
        connection.execSQL("INSERT INTO alarms (id, userId, label, hour, minute, weekdays, enabled, speechAssetKey, createdAt, createdOrEditedAt) VALUES ('alarm-on', 'lan', 'Dậy', 7, 0, 31, 1, 'voice_wakeup_greeting', 1700000004000, 1700000004000)")
    }
}

private fun raw(file: File, block: (androidx.sqlite.SQLiteConnection) -> Unit) {
    val connection = BundledSQLiteDriver().open(file.absolutePath)
    try {
        connection.execSQL("PRAGMA foreign_keys = ON")
        block(connection)
    } finally {
        connection.close()
    }
}

private fun rawValue(file: File, sql: String): String {
    val connection = BundledSQLiteDriver().open(file.absolutePath)
    try {
        return connection.cell(sql).singleOrNull().orEmpty()
    } finally {
        connection.close()
    }
}

private fun androidx.sqlite.SQLiteConnection.cell(sql: String): List<String?> =
    prepare(sql).use { statement ->
        val values = mutableListOf<String?>()
        while (statement.step()) values += if (statement.isNull(0)) null else statement.getText(0)
        values
    }

private suspend fun androidx.room.PooledConnection.longOf(sql: String): Long =
    usePrepared(sql) { statement ->
        check(statement.step())
        statement.getLong(0)
    }

private suspend fun androidx.room.PooledConnection.lines(sql: String): List<String> =
    usePrepared(sql) { statement ->
        val values = mutableListOf<String>()
        while (statement.step()) values += statement.getText(0)
        values
    }
