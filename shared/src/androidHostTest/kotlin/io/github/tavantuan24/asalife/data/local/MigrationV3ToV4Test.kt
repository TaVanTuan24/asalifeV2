package io.github.tavantuan24.asalife.data.local

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.room.testing.MigrationTestHelper
import androidx.room.useWriterConnection
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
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
import kotlin.test.assertNull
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
class MigrationV3ToV4Test {
    private val fixture = FileDatabaseFixture()

    @After
    fun tearDown() = fixture.close()

    @Test
    fun legacyPurchases_refundOnce_andSlotsStayEmpty() = runBlocking {
        SchemaDatabaseFixture.createPopulatedV2(fixture.databaseFile)
        val database = fixture.open()
        val history = database.walletDao().history(SchemaDatabaseFixture.V2_PROFILE)
        val refunds = history.filter { it.type == LegacyCatalog.REFUND_TYPE }
        assertEquals(1, refunds.size)
        assertEquals(80L, refunds.sumOf { it.amountSigned })
        assertEquals("accessory_bow", refunds.single().sourceId)
        assertEquals(80L, database.walletDao().balance(SchemaDatabaseFixture.V2_PROFILE))
        assertTrue(refunds.all { it.sourceType == LegacyCatalog.SOURCE_TYPE })
        assertEquals(refunds.map { it.idempotencyKey }.toSet().size, refunds.size)
        assertEquals(0, database.decorationSlotDao().countFor(SchemaDatabaseFixture.V2_PROFILE))
        assertNull(database.companionDao().find(SchemaDatabaseFixture.V2_PROFILE)?.equippedEyewearId)
        assertEquals("Asa Kiểm", database.profileDao().findProfile()?.displayName)
        assertEquals("CLAIMED", database.questDao().findAttemptByKey(SchemaDatabaseFixture.V2_PROFILE, "wake", "2026-11-03", 1)?.status)
        database.close()
        val again = fixture.open()
        assertEquals(history.size, again.walletDao().history(SchemaDatabaseFixture.V2_PROFILE).size)
        RefundLegacyItemsUseCase(again).invoke(1L)
        RefundLegacyItemsUseCase(again).invoke(2L)
        assertEquals(history.size, again.walletDao().history(SchemaDatabaseFixture.V2_PROFILE).size)
    }

    @Test
    fun partialFood_refundsRemainingQuantity_andKnownSlotTransfers() = runBlocking {
        SchemaDatabaseFixture.createPopulatedV2(fixture.databaseFile)
        val connection = BundledSQLiteDriver().open(fixture.databaseFile.absolutePath)
        try {
            connection.execSQL("PRAGMA foreign_keys = ON")
            connection.execSQL("UPDATE inventory_entries SET quantity = 1 WHERE itemId = 'food_cookie'")
            connection.execSQL("INSERT INTO shop_items (id, type, name, price, assetKey, isConsumable, enabled) VALUES ('decor_desk_lamp', 'DECORATION', 'Đèn bàn', 150, 'decor.desk_lamp.v1', 0, 1)")
            connection.execSQL("UPDATE companion_states SET equippedDecorationId = 'decor_desk_lamp'")
            connection.execSQL("INSERT INTO inventory_entries (userId, itemId, quantity) VALUES ('profile-v2', 'decor_desk_lamp', 1)")
        } finally {
            connection.close()
        }
        val database = fixture.open()
        val refunds = database.walletDao().history(SchemaDatabaseFixture.V2_PROFILE).filter { it.type == "REFUND" }
        assertEquals(80L, refunds.sumOf { it.amountSigned })
        assertEquals(listOf("accessory_bow"), refunds.map { it.sourceId })
        assertEquals("decor_desk_lamp", database.decorationSlotDao().slotsFor(SchemaDatabaseFixture.V2_PROFILE).single().itemId)
        assertEquals("LAMP", database.decorationSlotDao().slotsFor(SchemaDatabaseFixture.V2_PROFILE).single().slot)
        assertEquals(1L, database.inventoryDao().quantity(SchemaDatabaseFixture.V2_PROFILE, "decor_desk_lamp"))
        database.close()
        val reopened = fixture.open()
        assertEquals(1, reopened.decorationSlotDao().countFor(SchemaDatabaseFixture.V2_PROFILE))
        assertEquals(refunds.size, reopened.walletDao().history(SchemaDatabaseFixture.V2_PROFILE).count { it.type == "REFUND" })
    }

    @Test
    fun v3Fixture_refundsPurchases_transfersOwnedDecor_andMatchesFreshSchema() = runBlocking {
        SchemaDatabaseFixture.createPopulatedV3(fixture.databaseFile)
        val database = fixture.open()
        val legacy = database.companionDao().find(SchemaDatabaseFixture.V3_LEGACY)
        assertEquals(null, legacy?.equippedOutfitId)
        assertEquals(null, legacy?.equippedAccessoryId)
        assertEquals(null, legacy?.equippedDecorationId)
        assertEquals(null, legacy?.equippedEyewearId)
        assertEquals(0, database.decorationSlotDao().countFor(SchemaDatabaseFixture.V3_LEGACY))
        assertEquals(null, database.inventoryDao().quantity(SchemaDatabaseFixture.V3_LEGACY, "outfit_sakura"))
        assertEquals(null, database.inventoryDao().quantity(SchemaDatabaseFixture.V3_LEGACY, "food_cookie"))
        val refunds = database.walletDao().history(SchemaDatabaseFixture.V3_LEGACY).filter { it.type == "REFUND" }
        assertEquals(listOf("accessory_bow"), refunds.map { it.sourceId })
        assertEquals(80L, refunds.single().amountSigned)
        assertTrue(refunds.single().id != refunds.single().idempotencyKey)
        val kept = database.companionDao().find(SchemaDatabaseFixture.V3_KEEP)
        assertEquals("outfit_pajama", kept?.equippedOutfitId)
        assertEquals("accessory_beret", kept?.equippedAccessoryId)
        assertEquals(null, kept?.equippedEyewearId)
        assertEquals("decor_desk_lamp", database.decorationSlotDao().slotsFor(SchemaDatabaseFixture.V3_KEEP).single().itemId)
        assertEquals(0, database.decorationSlotDao().countFor("profile-gap"))
        assertEquals("CLAIMED", database.questDao().findAttemptByKey(SchemaDatabaseFixture.V3_LEGACY, "wake", "2026-11-03", 1)?.status)
        val freshFile = File(fixture.directory, "fresh-v4.db")
        val context = ApplicationProvider.getApplicationContext<Context>()
        val fresh = createAndroidDatabase(context, freshFile, Dispatchers.IO, fixture.time)
        fresh.profileDao().profileCount()
        assertEquals(schemaSignature(fresh), schemaSignature(database))
        fresh.close()
        database.close()
        val again = fixture.open()
        RefundLegacyItemsUseCase(again).invoke(9L)
        RefundLegacyItemsUseCase(again).invoke(10L)
        assertEquals(1, again.walletDao().history(SchemaDatabaseFixture.V3_LEGACY).count { it.type == "REFUND" })
    }

    @Test
    fun interruptedV3ToV4_keepsV3Rows_andRetryRefundsOnce() = runBlocking {
        val file = File(fixture.directory, "fail-v4.db")
        SchemaDatabaseFixture.createPopulatedV3(file)
        val context = ApplicationProvider.getApplicationContext<Context>()
        val failing = object : Migration(3, 4) {
            override fun migrate(connection: SQLiteConnection) {
                connection.execSQL("ALTER TABLE `shop_items` ADD COLUMN `roomSlot` TEXT")
                error("migration failed")
            }
        }
        val broken = Room.databaseBuilder<AsaLifeDatabase>(context, file.absolutePath)
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .addMigrations(Migration1To2, Migration2To3, failing, Migration4To5, Migration5To6, Migration6To7, Migration7To8, Migration8To9, Migration9To10, Migration10To11, Migration11To12, Migration12To13, Migration13To14, io.github.tavantuan24.asalife.data.local.migration.Migration14To15, io.github.tavantuan24.asalife.data.local.migration.Migration15To16, io.github.tavantuan24.asalife.data.local.migration.Migration16To17, io.github.tavantuan24.asalife.data.local.migration.Migration17To18, io.github.tavantuan24.asalife.data.local.migration.Migration18To19, io.github.tavantuan24.asalife.data.local.migration.Migration19To20, io.github.tavantuan24.asalife.data.local.migration.Migration20To21, io.github.tavantuan24.asalife.data.local.migration.Migration22To23, io.github.tavantuan24.asalife.data.local.migration.Migration23To24)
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
        assertEquals(3L, SchemaDatabaseFixture.queryLong(file, "PRAGMA user_version"))
        assertEquals(listOf("outfit_sakura"), SchemaDatabaseFixture.queryTexts(file, "SELECT equippedOutfitId FROM companion_states WHERE userId = 'profile-v3'"))
        val recovered = createAndroidDatabase(context, file, Dispatchers.IO, fixture.time)
        assertEquals(50L, recovered.walletDao().balance(SchemaDatabaseFixture.V3_LEGACY))
        assertEquals(null, recovered.companionDao().find(SchemaDatabaseFixture.V3_LEGACY)?.equippedOutfitId)
        assertEquals(23L, recovered.useWriterConnection { it.longOf("PRAGMA user_version") })
        recovered.close()
    }

    @Test
    fun migrationTestHelper_validatesSchema4_andRefundsPurchasedOnly() {
        val file = File(fixture.directory, "helper-v3.db")
        val helper = MigrationTestHelper(
            InstrumentationRegistry.getInstrumentation(),
            file,
            BundledSQLiteDriver(),
            AsaLifeDatabase::class,
            databaseFactory = { AsaDatabaseConstructor.initialize() },
        )
        val created = helper.createDatabase(3)
        SchemaDatabaseFixture.insertV3Rows(created)
        created.close()
        val migrated = helper.runMigrationsAndValidate(
            4,
            listOf(Migration1To2, Migration2To3, Migration3To4(fixture.time)),
        )
        val refunds = migrated.rows(
            "SELECT sourceId || ':' || amountSigned FROM wallet_transactions WHERE userId = 'profile-v3' AND type = 'REFUND' ORDER BY sourceId",
        )
        assertEquals(listOf("accessory_bow:80"), refunds)
        assertEquals(
            listOf("LAMP"),
            migrated.rows("SELECT slot FROM decoration_slots WHERE userId = 'profile-keep'"),
        )
        assertEquals(
            emptyList<String>(),
            migrated.rows("SELECT slot FROM decoration_slots WHERE userId = 'profile-gap'"),
        )
        assertEquals(
            emptyList<String>(),
            migrated.rows("SELECT itemId FROM inventory_entries WHERE userId = 'profile-v3'"),
        )
        migrated.close()
    }

    @Test
    fun partlyEatenFood_atUpdate_refundsUnconsumedPurchasesOnly() = runBlocking {
        SchemaDatabaseFixture.createVersion(fixture.databaseFile, 3)
        val seed = BundledSQLiteDriver().open(fixture.databaseFile.absolutePath)
        try {
            seed.execSQL("PRAGMA foreign_keys = ON")
            seed.execSQL("INSERT INTO user_profiles (id, displayName, preferredMode, createdAt) VALUES ('eater', 'Asa', 'UNSET', 1700000000000)")
            seed.execSQL("INSERT INTO user_profiles (id, displayName, preferredMode, createdAt) VALUES ('gifted', 'Asa', 'UNSET', 1700000000000)")
            seed.execSQL("INSERT INTO shop_items (id, type, name, price, assetKey, isConsumable, enabled) VALUES ('food_onigiri', 'FOOD', 'Cơm nắm', 45, 'food.onigiri.v1', 1, 1)")
            seed.execSQL("INSERT INTO shop_items (id, type, name, price, assetKey, isConsumable, enabled) VALUES ('food_cookie', 'FOOD', 'Bánh quy', 30, 'food.cookie.v1', 1, 1)")
            seed.execSQL("INSERT INTO inventory_entries (userId, itemId, quantity) VALUES ('eater', 'food_onigiri', 2)")
            seed.execSQL("INSERT INTO inventory_entries (userId, itemId, quantity) VALUES ('gifted', 'food_cookie', 1)")
            seed.execSQL("INSERT INTO wallet_transactions (id, userId, type, amountSigned, sourceType, sourceId, createdAt, idempotencyKey) VALUES ('p1', 'eater', 'PURCHASE', -30, 'SHOP_ITEM', 'food_onigiri', 1700000001000, 'purchase:eater:1')")
            seed.execSQL("INSERT INTO wallet_transactions (id, userId, type, amountSigned, sourceType, sourceId, createdAt, idempotencyKey) VALUES ('p2', 'eater', 'PURCHASE', -45, 'SHOP_ITEM', 'food_onigiri', 1700000002000, 'purchase:eater:2')")
            seed.execSQL("INSERT INTO wallet_transactions (id, userId, type, amountSigned, sourceType, sourceId, createdAt, idempotencyKey) VALUES ('p3', 'eater', 'PURCHASE', -60, 'SHOP_ITEM', 'food_onigiri', 1700000003000, 'purchase:eater:3')")
            seed.execSQL("INSERT INTO wallet_transactions (id, userId, type, amountSigned, sourceType, sourceId, createdAt, idempotencyKey) VALUES ('g1', 'gifted', 'PURCHASE', -30, 'SHOP_ITEM', 'food_cookie', 1700000001000, 'purchase:gifted:1')")
            seed.execSQL("INSERT INTO item_consumptions (userId, operationId, itemId, createdAt) VALUES ('eater', 'eat-1', 'food_onigiri', 1700000004000)")
            seed.execSQL("INSERT INTO item_consumptions (userId, operationId, itemId, createdAt) VALUES ('gifted', 'eat-1', 'food_cookie', 1700000004000)")
        } finally {
            seed.close()
        }
        fixture.epochMillis = 1_800_000_000_000L
        val database = fixture.open()
        val eatenRefunds = database.walletDao().history("eater").filter { it.type == "REFUND" }
        assertEquals(listOf(105L), eatenRefunds.map { it.amountSigned })
        assertEquals(listOf(1_800_000_000_000L), eatenRefunds.map { it.createdAt })
        assertEquals(emptyList(), database.walletDao().history("gifted").filter { it.type == "REFUND" })
        database.close()
    }
}

private fun SQLiteConnection.rows(sql: String): List<String> =
    prepare(sql).use { statement ->
        val values = mutableListOf<String>()
        while (statement.step()) values += statement.getText(0)
        values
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
            foreignKeys += connection.textsOf("SELECT '$table' || '|' || `table` || '|' || `from` FROM pragma_foreign_key_list('$table')")
        }
        master + columns + foreignKeys
    }

private suspend fun androidx.room.PooledConnection.textsOf(sql: String): List<String> =
    usePrepared(sql) { statement ->
        val values = mutableListOf<String>()
        while (statement.step()) values += statement.getText(0)
        values
    }

private suspend fun androidx.room.PooledConnection.longOf(sql: String): Long =
    usePrepared(sql) { statement ->
        check(statement.step())
        statement.getLong(0)
    }
