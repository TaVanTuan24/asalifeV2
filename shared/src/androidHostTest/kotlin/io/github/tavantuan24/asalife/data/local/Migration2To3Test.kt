package io.github.tavantuan24.asalife.data.local

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.room.useWriterConnection
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.core.app.ApplicationProvider
import io.github.tavantuan24.asalife.data.local.migration.Migration1To2
import io.github.tavantuan24.asalife.data.local.migration.Migration2To3
import io.github.tavantuan24.asalife.data.local.migration.Migration3To4
import io.github.tavantuan24.asalife.data.local.migration.Migration4To5
import io.github.tavantuan24.asalife.data.local.migration.Migration5To6
import io.github.tavantuan24.asalife.data.local.migration.Migration6To7
import io.github.tavantuan24.asalife.data.local.migration.Migration7To8
import io.github.tavantuan24.asalife.data.local.migration.Migration8To9
import io.github.tavantuan24.asalife.data.local.migration.Migration10To11
import io.github.tavantuan24.asalife.data.local.migration.Migration11To12
import io.github.tavantuan24.asalife.data.local.migration.Migration12To13
import io.github.tavantuan24.asalife.data.local.migration.Migration13To14
import io.github.tavantuan24.asalife.data.local.migration.Migration9To10
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.fail
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class Migration2To3Test {
    private val fixture = FileDatabaseFixture()

    @After
    fun tearDown() {
        fixture.close()
    }

    @Test
    fun v2ToV3_preservesAllGameRowsAndAddsEmptyConsumptionReceipts() = runBlocking {
        SchemaDatabaseFixture.createPopulatedV2(fixture.databaseFile)
        val database = fixture.open()
        assertEquals("Asa Kiểm", database.profileDao().findProfile()?.displayName)
        assertEquals(null, database.inventoryDao().quantity(SchemaDatabaseFixture.V2_PROFILE, "accessory_bow"))
        assertEquals(null, database.inventoryDao().quantity(SchemaDatabaseFixture.V2_PROFILE, "food_cookie"))
        assertEquals(null, database.companionDao().find(SchemaDatabaseFixture.V2_PROFILE)?.equippedDecorationId)
        assertEquals(null, database.companionDao().find(SchemaDatabaseFixture.V2_PROFILE)?.equippedOutfitId)
        assertEquals(null, database.companionDao().find(SchemaDatabaseFixture.V2_PROFILE)?.equippedAccessoryId)
        assertEquals(80L, database.walletDao().balance(SchemaDatabaseFixture.V2_PROFILE))
        assertEquals(4, database.walletDao().history(SchemaDatabaseFixture.V2_PROFILE).size)
        assertEquals(0, database.itemConsumptionDao().count())
        assertEquals(24L, database.useWriterConnection { it.longOf("PRAGMA user_version") })
        database.close()
        val reopened = fixture.open()
        assertEquals(80L, reopened.walletDao().balance(SchemaDatabaseFixture.V2_PROFILE))
        assertEquals(4, reopened.walletDao().history(SchemaDatabaseFixture.V2_PROFILE).size)
        assertEquals(0, reopened.itemConsumptionDao().count())
    }

    @Test
    fun v1ToV3_chainPreservesGiftAndCreatesCurrentSchema() = runBlocking {
        SchemaDatabaseFixture.createV1(fixture.databaseFile)
        val database = fixture.open()
        val profile = fixture.repository(database).initialize()
        assertEquals(SchemaDatabaseFixture.PROFILE_ID, profile.id)
        assertEquals(SchemaDatabaseFixture.CREATED_AT, profile.createdAt)
        assertEquals(1, database.walletDao().count())
        assertEquals(50L, database.walletDao().balance(profile.id))
        assertEquals(24L, database.useWriterConnection { it.longOf("PRAGMA user_version") })
    }

    @Test
    fun freshAndMigratedV3_matchColumnsIndicesAndForeignKeys() = runBlocking {
        SchemaDatabaseFixture.createPopulatedV2(fixture.databaseFile)
        val migrated = fixture.open()
        migrated.profileDao().profileCount()
        val freshFile = File(fixture.directory, "fresh-v3.db")
        val context = ApplicationProvider.getApplicationContext<Context>()
        val fresh = createAndroidDatabase(context, freshFile, Dispatchers.IO, fixture.time)
        fresh.profileDao().profileCount()
        assertEquals(schemaSignature(fresh), schemaSignature(migrated))
        val joined = schemaSignature(migrated).joinToString("\n")
        assertFalse(joined.contains("balance"))
        assertTrue(joined.contains("item_consumptions"))
        assertTrue(joined.contains("index_item_consumptions_itemId"))
        assertEquals(emptyList<String>(), SchemaDatabaseFixture.queryTexts(fixture.databaseFile, "PRAGMA foreign_key_check"))
        val tables = SchemaDatabaseFixture.queryTexts(
            fixture.databaseFile,
            "SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%' AND name != 'room_master_table' AND name NOT LIKE 'android_%' ORDER BY name",
        )
        assertEquals(19, tables.size)
        assertTrue(tables.contains("chat_memories"))
        assertTrue(tables.contains("chat_summary"))
        assertTrue(tables.contains("chat_messages"))
        assertTrue(tables.contains("nudge_state"))
        assertTrue(tables.contains("schedule_rules"))
        assertTrue(SchemaDatabaseFixture.readSchema("1.json").contains("\"version\": 1") || SchemaDatabaseFixture.readSchema("1.json").contains("\"version\":1"))
        assertTrue(SchemaDatabaseFixture.readSchema("2.json").contains("\"version\": 2") || SchemaDatabaseFixture.readSchema("2.json").contains("\"version\":2"))
        fresh.close()
    }

    @Test
    fun failedV2ToV3_keepsV2DataAndProductionRetrySucceeds() = runBlocking {
        val file = File(fixture.directory, "fail-v3.db")
        SchemaDatabaseFixture.createPopulatedV2(file)
        val context = ApplicationProvider.getApplicationContext<Context>()
        val failing = object : Migration(2, 3) {
            override fun migrate(connection: SQLiteConnection) {
                connection.execSQL("CREATE TABLE IF NOT EXISTS `item_consumptions` (`userId` TEXT NOT NULL, `operationId` TEXT NOT NULL, `itemId` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`userId`, `operationId`))")
                error("migration failed")
            }
        }
        val broken = Room.databaseBuilder<AsaLifeDatabase>(context, file.absolutePath)
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .addMigrations(Migration1To2, failing, Migration3To4(fixture.time), Migration4To5, Migration5To6, Migration6To7, Migration7To8, Migration8To9, Migration9To10, Migration10To11, Migration11To12, Migration12To13, Migration13To14, io.github.tavantuan24.asalife.data.local.migration.Migration14To15, io.github.tavantuan24.asalife.data.local.migration.Migration15To16, io.github.tavantuan24.asalife.data.local.migration.Migration16To17, io.github.tavantuan24.asalife.data.local.migration.Migration17To18, io.github.tavantuan24.asalife.data.local.migration.Migration18To19, io.github.tavantuan24.asalife.data.local.migration.Migration19To20, io.github.tavantuan24.asalife.data.local.migration.Migration20To21, io.github.tavantuan24.asalife.data.local.migration.Migration22To23, io.github.tavantuan24.asalife.data.local.migration.Migration23To24)
            .build()
        try {
            broken.profileDao().profileCount()
            fail("migration should fail")
        } catch (expected: Exception) {
            val detail = generateSequence(expected as Throwable?) { it.cause }.joinToString(" | ") { it.message.orEmpty() }
            assertTrue(detail.contains("migration failed"), detail)
        } finally {
            broken.close()
        }
        assertEquals(2L, SchemaDatabaseFixture.queryLong(file, "PRAGMA user_version"))
        assertEquals(listOf("profile-v2"), SchemaDatabaseFixture.queryTexts(file, "SELECT id FROM user_profiles"))
        assertTrue(SchemaDatabaseFixture.queryTexts(file, "SELECT name FROM sqlite_master WHERE name = 'item_consumptions'").isEmpty())
        val recovered = createAndroidDatabase(context, file, Dispatchers.IO, fixture.time)
        assertEquals(80L, recovered.walletDao().balance("profile-v2"))
        assertEquals(null, recovered.inventoryDao().quantity("profile-v2", "food_cookie"))
        assertEquals(80L, recovered.walletDao().balance("profile-v2"))
        assertEquals(24L, recovered.useWriterConnection { it.longOf("PRAGMA user_version") })
        recovered.close()
    }
}

private suspend fun schemaSignature(database: AsaLifeDatabase): List<String> =
    database.useWriterConnection { connection ->
        val tables = connection.textsOf(
            """
            SELECT name FROM sqlite_master
            WHERE type = 'table' AND name NOT LIKE 'sqlite_%' AND name != 'room_master_table' AND name NOT LIKE 'android_%'
            ORDER BY name
            """.trimIndent(),
        )
        val columns = mutableListOf<String>()
        val foreignKeys = mutableListOf<String>()
        val master = connection.textsOf(
            """
            SELECT type || '|' || name || '|' || IFNULL(sql, '')
            FROM sqlite_master
            WHERE name NOT LIKE 'sqlite_%' AND name != 'room_master_table' AND name NOT LIKE 'android_%'
            ORDER BY type, name
            """.trimIndent(),
        )
        for (table in tables) {
            columns += connection.textsOf("SELECT '$table' || '|' || name || '|' || type FROM pragma_table_info('$table')")
            foreignKeys += connection.textsOf("SELECT '$table' || '|' || [table] || '|' || [from] FROM pragma_foreign_key_list('$table')")
        }
        master + columns + foreignKeys
    }

private suspend fun androidx.room.PooledConnection.longOf(sql: String): Long =
    usePrepared(sql) { statement ->
        check(statement.step())
        statement.getLong(0)
    }

private suspend fun androidx.room.PooledConnection.textsOf(sql: String): List<String> =
    usePrepared(sql) { statement ->
        val values = mutableListOf<String>()
        while (statement.step()) values += statement.getText(0)
        values
    }
