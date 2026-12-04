package io.github.tavantuan24.asalife.data.local

import android.content.Context
import androidx.room.PooledConnection
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.room.useWriterConnection
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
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
import androidx.test.core.app.ApplicationProvider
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
import io.github.tavantuan24.asalife.domain.model.ShopSeeds

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class Migration1To2Test {
    private val fixture = FileDatabaseFixture()

    @After
    fun tearDown() {
        fixture.close()
    }

    @Test
    fun migrateV1_preservesProfileGiftAndBalanceAndAddsV2Tables() = runBlocking {
        SchemaDatabaseFixture.createV1(fixture.databaseFile)
        val database = fixture.open()
        val profile = database.profileDao().findProfile()
        kotlin.test.assertNotNull(profile)
        assertEquals(SchemaDatabaseFixture.PROFILE_ID, profile.id)
        assertEquals(SchemaDatabaseFixture.DISPLAY_NAME, profile.displayName)
        assertEquals(SchemaDatabaseFixture.CREATED_AT, profile.createdAt)
        val gift = database.walletDao().findByIdempotencyKey(SchemaDatabaseFixture.GIFT_KEY)
        kotlin.test.assertNotNull(gift)
        assertEquals(SchemaDatabaseFixture.GIFT_ID, gift.id)
        assertEquals(50L, gift.amountSigned)
        assertEquals(SchemaDatabaseFixture.CREATED_AT, gift.createdAt)
        assertEquals(50L, database.walletDao().balance(profile.id))
        val version = database.useWriterConnection { it.longOf("PRAGMA user_version") }
        assertEquals(24L, version)
        fixture.repository(database).initialize()
        assertEquals(4, database.questDao().definitionCount())
        assertEquals(ShopSeeds.all.size, database.shopDao().itemCount())
        assertEquals(1, database.settingsDao().count())
        assertEquals(1, database.companionDao().count())
        assertEquals(50L, database.walletDao().balance(profile.id))
        assertEquals(SchemaDatabaseFixture.GIFT_ID, database.walletDao().findByIdempotencyKey(SchemaDatabaseFixture.GIFT_KEY)?.id)
        assertEquals(0, database.itemConsumptionDao().count())
    }

    @Test
    fun migratedAndFreshV2_haveSameSchemaAndForeignKeys() = runBlocking {
        SchemaDatabaseFixture.createV1(fixture.databaseFile)
        val migrated = fixture.open()
        migrated.profileDao().profileCount()
        val migratedSignature = schemaSignature(migrated)
                val freshFile = File(fixture.directory, "fresh.db")
        val context = ApplicationProvider.getApplicationContext<Context>()
        val fresh = createAndroidDatabase(context, freshFile, Dispatchers.IO, fixture.time)
        fresh.profileDao().profileCount()
        val freshSignature = schemaSignature(fresh)
        assertEquals(freshSignature, migratedSignature)
        val joined = migratedSignature.joinToString("\n")
        assertFalse(joined.contains("balance"))
        assertTrue(joined.contains("index_wallet_transactions_idempotencyKey"))
        assertTrue(joined.contains("index_quest_progress_userId_questId_localDate_attempt"))
        assertTrue(SchemaDatabaseFixture.readSchema("1.json").contains("\"version\": 1") || SchemaDatabaseFixture.readSchema("1.json").contains("\"version\":1"))
        val v1 = SchemaDatabaseFixture.readSchema("1.json")
        val v2 = SchemaDatabaseFixture.readSchema("2.json")
        assertTrue(v1.contains("\"version\": 1") || v1.contains("\"version\":1"))
        assertTrue(v2.contains("\"version\": 2") || v2.contains("\"version\":2"))
        fresh.close()
    }

    @Test
    fun migrationFailure_keepsV1DataAndRetrySucceeds() = runBlocking {
        val file = File(fixture.directory, "fail-migrate.db")
        SchemaDatabaseFixture.createV1(file)
        val context = ApplicationProvider.getApplicationContext<Context>()
        val failing = object : Migration(1, 2) {
            override fun migrate(connection: SQLiteConnection) {
                connection.execSQL("CREATE TABLE IF NOT EXISTS `boom` (`id` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                error("migration failed")
            }
        }
        val broken = Room.databaseBuilder<AsaLifeDatabase>(context, file.absolutePath)
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .addMigrations(failing, Migration2To3, Migration3To4(fixture.time), Migration4To5, Migration5To6, Migration6To7, Migration7To8, Migration8To9, Migration9To10, Migration10To11, Migration11To12, Migration12To13, Migration13To14, io.github.tavantuan24.asalife.data.local.migration.Migration14To15, io.github.tavantuan24.asalife.data.local.migration.Migration15To16, io.github.tavantuan24.asalife.data.local.migration.Migration16To17, io.github.tavantuan24.asalife.data.local.migration.Migration17To18, io.github.tavantuan24.asalife.data.local.migration.Migration18To19, io.github.tavantuan24.asalife.data.local.migration.Migration19To20, io.github.tavantuan24.asalife.data.local.migration.Migration20To21, io.github.tavantuan24.asalife.data.local.migration.Migration22To23, io.github.tavantuan24.asalife.data.local.migration.Migration23To24)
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
        assertEquals(1L, SchemaDatabaseFixture.queryLong(file, "PRAGMA user_version"))
        assertEquals(listOf(SchemaDatabaseFixture.PROFILE_ID), SchemaDatabaseFixture.queryTexts(file, "SELECT id FROM user_profiles"))
        assertEquals(listOf(SchemaDatabaseFixture.GIFT_ID), SchemaDatabaseFixture.queryTexts(file, "SELECT id FROM wallet_transactions"))
        assertFalse(SchemaDatabaseFixture.queryTexts(file, "SELECT name FROM sqlite_master WHERE name = 'boom'").isNotEmpty())
        val recovered = createAndroidDatabase(context, file, Dispatchers.IO, fixture.time)
        val profile = recovered.profileDao().findProfile()
        kotlin.test.assertNotNull(profile)
        assertEquals(SchemaDatabaseFixture.PROFILE_ID, profile.id)
        assertEquals(50L, recovered.walletDao().balance(profile.id))
        assertEquals(24L, recovered.useWriterConnection { it.longOf("PRAGMA user_version") })
        recovered.close()
    }
}

private suspend fun schemaSignature(database: AsaLifeDatabase): List<String> =
    database.useWriterConnection { connection ->
        val master = connection.textsOf(
            """
            SELECT type || '|' || name || '|' || IFNULL(sql, '')
            FROM sqlite_master
            WHERE name NOT LIKE 'sqlite_%'
              AND name != 'room_master_table'
              AND name NOT LIKE 'android_%'
            ORDER BY type, name
            """.trimIndent(),
        )
        val tables = connection.textsOf(
            """
            SELECT name FROM sqlite_master
            WHERE type = 'table'
              AND name NOT LIKE 'sqlite_%'
              AND name != 'room_master_table'
              AND name NOT LIKE 'android_%'
            ORDER BY name
            """.trimIndent(),
        )
        val columns = mutableListOf<String>()
        val foreignKeys = mutableListOf<String>()
        for (table in tables) {
            columns += connection.textsOf(
                "SELECT '$table' || '|' || name || '|' || type || '|' || [notnull] FROM pragma_table_info('$table')",
            )
            foreignKeys += connection.textsOf(
                "SELECT '$table' || '|' || [table] || '|' || [from] || '|' || [to] FROM pragma_foreign_key_list('$table')",
            )
        }
        master + columns + foreignKeys
    }

private suspend fun PooledConnection.longOf(sql: String): Long =
    usePrepared(sql) { statement ->
        check(statement.step())
        statement.getLong(0)
    }

private suspend fun PooledConnection.textsOf(sql: String): List<String> =
    usePrepared(sql) { statement ->
        val values = mutableListOf<String>()
        while (statement.step()) {
            values += statement.getText(0)
        }
        values
    }
