package io.github.tavantuan24.asalife.data.local

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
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
        assertEquals(4, refunds.size)
        assertEquals(390L, refunds.sumOf { it.amountSigned })
        assertEquals(390L, database.walletDao().balance(SchemaDatabaseFixture.V2_PROFILE))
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
        assertEquals(360L, refunds.sumOf { it.amountSigned })
        assertEquals(30L, refunds.first { it.sourceId == "food_cookie" }.amountSigned)
        assertEquals("decor_desk_lamp", database.decorationSlotDao().slotsFor(SchemaDatabaseFixture.V2_PROFILE).single().itemId)
        assertEquals("LAMP", database.decorationSlotDao().slotsFor(SchemaDatabaseFixture.V2_PROFILE).single().slot)
        assertEquals(1L, database.inventoryDao().quantity(SchemaDatabaseFixture.V2_PROFILE, "decor_desk_lamp"))
        database.close()
        val reopened = fixture.open()
        assertEquals(1, reopened.decorationSlotDao().countFor(SchemaDatabaseFixture.V2_PROFILE))
        assertEquals(refunds.size, reopened.walletDao().history(SchemaDatabaseFixture.V2_PROFILE).count { it.type == "REFUND" })
    }
}
