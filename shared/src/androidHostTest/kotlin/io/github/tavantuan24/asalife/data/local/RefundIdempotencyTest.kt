package io.github.tavantuan24.asalife.data.local

import io.github.tavantuan24.asalife.data.repository.exec
import io.github.tavantuan24.asalife.data.repository.seededDatabase
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class RefundIdempotencyTest {
    private val fixture = FileDatabaseFixture()

    @After
    fun tearDown() = fixture.close()

    @Test
    fun purchasedLegacy_refundsOnce_andGiftedLegacy_addsNoCoins() = runBlocking {
        val (database, userId) = fixture.seededDatabase()
        database.exec("INSERT INTO shop_items (id, type, name, price, assetKey, isConsumable, enabled, roomSlot) VALUES ('accessory_bow', 'ACCESSORY', 'Nơ hồng', 80, 'accessory.bow.v1', 0, 1, NULL)")
        database.exec("INSERT INTO shop_items (id, type, name, price, assetKey, isConsumable, enabled, roomSlot) VALUES ('outfit_sakura', 'OUTFIT', 'Váy hoa anh đào', 150, 'outfit.sakura.v1', 0, 1, NULL)")
        database.exec("INSERT INTO inventory_entries (userId, itemId, quantity) VALUES ('$userId', 'accessory_bow', 1)")
        database.exec("INSERT INTO inventory_entries (userId, itemId, quantity) VALUES ('$userId', 'outfit_sakura', 1)")
        database.exec("INSERT INTO wallet_transactions (id, userId, type, amountSigned, sourceType, sourceId, createdAt, idempotencyKey) VALUES ('buy-bow', '$userId', 'PURCHASE', -80, 'SHOP_ITEM', 'accessory_bow', 5, 'purchase:$userId:bow')")
        val before = database.walletDao().balance(userId)
        val useCase = RefundLegacyItemsUseCase(database)
        assertEquals(1, useCase.invoke(20L))
        assertEquals(0, useCase.invoke(21L))
        assertEquals(0, useCase.invoke(22L))
        val refunds = database.walletDao().history(userId).filter { it.type == "REFUND" }
        assertEquals(1, refunds.size)
        assertEquals(80L, refunds.single().amountSigned)
        assertEquals("accessory_bow", refunds.single().sourceId)
        assertEquals(before + 80L, database.walletDao().balance(userId))
        assertNull(database.inventoryDao().quantity(userId, "accessory_bow"))
        assertNull(database.inventoryDao().quantity(userId, "outfit_sakura"))
    }
}
