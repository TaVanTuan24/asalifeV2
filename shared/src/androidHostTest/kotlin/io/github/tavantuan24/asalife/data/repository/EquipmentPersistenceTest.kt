package io.github.tavantuan24.asalife.data.repository

import io.github.tavantuan24.asalife.data.local.FileDatabaseFixture
import io.github.tavantuan24.asalife.data.local.SeedData
import io.github.tavantuan24.asalife.domain.model.CompleteQuestResult
import io.github.tavantuan24.asalife.domain.model.EquipResult
import io.github.tavantuan24.asalife.domain.model.PurchaseResult
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalUuidApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class EquipmentPersistenceTest {
    private val fixture = FileDatabaseFixture()

    @After
    fun tearDown() {
        fixture.close()
    }

    @Test
    fun equipUnownedWrongSlotAndConsumable_rejectedWithoutStateChange() = runBlocking {
        val (database, userId) = fixture.seededDatabase()
        val beforeMoney = database.walletDao().history(userId)
        val before = database.companionDao().find(userId)
        assertEquals(EquipResult.NotOwned, fixture.companion(database).equip(userId, "accessory_beret"))
        assertEquals(EquipResult.NotOwned, fixture.companion(database).equip(userId, "outfit_pajama"))
        assertEquals(EquipResult.UnsupportedSlot, fixture.companion(database).equip(userId, "food_bento"))
        assertEquals(EquipResult.NotOwned, fixture.companion(database).equip(userId, "decor_vase"))
        assertEquals(EquipResult.InvalidItem, fixture.companion(database).equip(userId, "missing"))
        assertEquals(beforeMoney, database.walletDao().history(userId))
        assertEquals(before, database.companionDao().find(userId))
        assertEquals(null, before?.equippedOutfitId)
        assertEquals(null, before?.equippedAccessoryId)
    }

    @Test
    fun equipAndSwitchOutfit_updatesHomeFlowAndSurvivesFileReopen() = runBlocking {
        val (database, userId) = fixture.seededDatabase()
        database.exec("INSERT INTO inventory_entries (userId, itemId, quantity) VALUES ('$userId', 'outfit_pajama', 1)")
        database.exec("INSERT INTO inventory_entries (userId, itemId, quantity) VALUES ('$userId', 'outfit_office', 1)")
        database.exec("INSERT INTO inventory_entries (userId, itemId, quantity) VALUES ('$userId', 'accessory_beret', 1)")
        val seen = mutableListOf<String?>()
        val ready = CompletableDeferred<Unit>()
        val job = launch {
            fixture.repository(database).observeHome().collect { snapshot ->
                seen += snapshot?.equippedOutfitId
                if (snapshot != null && !ready.isCompleted) ready.complete(Unit)
            }
        }
        ready.await()
        assertEquals(EquipResult.Equipped, fixture.companion(database).equip(userId, "accessory_beret"))
        assertEquals(EquipResult.Equipped, fixture.companion(database).equip(userId, "outfit_pajama"))
        val afterSakura = fixture.repository(database).observeHome().first()
        assertNotNull(afterSakura)
        assertEquals("outfit_pajama", afterSakura.equippedOutfitId)
        assertEquals("outfit.pajama.v1", afterSakura.equippedOutfitAssetKey)
        assertEquals("accessory_beret", afterSakura.equippedAccessoryId)
        assertEquals("accessory.beret.v1", afterSakura.equippedAccessoryAssetKey)
        assertEquals(50L, afterSakura.coinBalance)
        assertEquals(EquipResult.Equipped, fixture.companion(database).equip(userId, "outfit_office"))
        val switched = fixture.repository(database).observeHome().first()
        assertNotNull(switched)
        assertEquals("outfit_office", switched.equippedOutfitId)
        assertEquals("accessory_beret", switched.equippedAccessoryId)
        assertTrue(seen.isNotEmpty())
        // Join so the collector has released its connection before close().
        job.cancelAndJoin()
        val balance = database.walletDao().balance(userId)
        database.close()
        val reopened = fixture.open()
        val home = fixture.repository(reopened).observeHome().first()
        assertNotNull(home)
        assertEquals("outfit_office", home.equippedOutfitId)
        assertEquals("accessory_beret", home.equippedAccessoryId)
        assertEquals(1L, reopened.inventoryDao().quantity(userId, "outfit_pajama"))
        assertEquals(1L, reopened.inventoryDao().quantity(userId, "outfit_office"))
        assertEquals(balance, home.coinBalance)
    }

    @Test
    fun decorations_switchSingleSlotAndHomeFlowKeepsOtherLayers() = runBlocking {
        val (database, userId) = fixture.seededDatabase()
        database.exec("INSERT INTO inventory_entries (userId, itemId, quantity) VALUES ('$userId', 'outfit_pajama', 1)")
        database.exec("INSERT INTO inventory_entries (userId, itemId, quantity) VALUES ('$userId', 'accessory_beret', 1)")
        database.exec("INSERT INTO inventory_entries (userId, itemId, quantity) VALUES ('$userId', 'decor_vase', 1)")
        database.exec("INSERT INTO inventory_entries (userId, itemId, quantity) VALUES ('$userId', 'decor_desk_lamp', 1)")
        database.exec("INSERT INTO inventory_entries (userId, itemId, quantity) VALUES ('$userId', 'decor_teddy', 1)")
        assertEquals(EquipResult.Equipped, fixture.companion(database).equip(userId, "outfit_pajama"))
        assertEquals(EquipResult.Equipped, fixture.companion(database).equip(userId, "accessory_beret"))
        assertEquals(EquipResult.Equipped, fixture.companion(database).equip(userId, "decor_vase"))
        val planted = fixture.repository(database).observeHome().first()
        assertEquals(listOf("decor_vase"), planted?.equippedDecorations?.map { it.itemId })
        assertEquals("decor.vase.v1", planted?.equippedDecorations?.single()?.assetKey)
        assertEquals("Bình hoa anh đào", planted?.equippedDecorations?.single()?.name)
        assertEquals("outfit_pajama", planted?.equippedOutfitId)
        assertEquals("accessory_beret", planted?.equippedAccessoryId)
        assertEquals(EquipResult.Equipped, fixture.companion(database).equip(userId, "decor_desk_lamp"))
        assertEquals(EquipResult.Equipped, fixture.companion(database).equip(userId, "decor_teddy"))
        val home = fixture.repository(database).observeHome().first()
        assertEquals(setOf("decor_vase", "decor_desk_lamp", "decor_teddy"), home?.equippedDecorations?.map { it.itemId }?.toSet())
        assertEquals("outfit_pajama", home?.equippedOutfitId)
        assertEquals(50L, home?.coinBalance)
        database.exec("UPDATE shop_items SET enabled = 0 WHERE id = 'decor_teddy'")
        assertEquals("decor_teddy", database.decorationSlotDao().slotsFor(userId).first { it.slot == "TEDDY" }.itemId)
    }

    @Test
    fun allEquipmentAndFoodQuantity_surviveNewDatabaseOwners() = runBlocking {
        val (database, userId) = fixture.seededDatabase()
        assertTrue(fixture.claim(database, userId, "wake") is CompleteQuestResult.Awarded)
        val buy = Uuid.random().toString()
        assertTrue(fixture.shop(database).purchase(userId, "food_bento", buy) is PurchaseResult.Purchased)
        val use = Uuid.random().toString()
        assertTrue(fixture.shop(database).consume(userId, "food_bento", use) is io.github.tavantuan24.asalife.domain.model.ConsumeResult.Consumed)
        database.exec("INSERT INTO inventory_entries (userId, itemId, quantity) VALUES ('$userId', 'outfit_pajama', 1)")
        database.exec("INSERT INTO inventory_entries (userId, itemId, quantity) VALUES ('$userId', 'accessory_beret', 1)")
        database.exec("INSERT INTO inventory_entries (userId, itemId, quantity) VALUES ('$userId', 'decor_vase', 1)")
        assertEquals(EquipResult.Equipped, fixture.companion(database).equip(userId, "outfit_pajama"))
        assertEquals(EquipResult.Equipped, fixture.companion(database).equip(userId, "accessory_beret"))
        assertEquals(EquipResult.Equipped, fixture.companion(database).equip(userId, "decor_vase"))
        val history = database.walletDao().history(userId).map { it.id }
        database.close()
        val reopened = fixture.open()
        assertEquals(0L, reopened.inventoryDao().quantity(userId, "food_bento"))
        assertTrue(fixture.shop(reopened).consume(userId, "food_bento", use) is io.github.tavantuan24.asalife.domain.model.ConsumeResult.AlreadyConsumed)
        val home = fixture.repository(reopened).observeHome().first()
        assertEquals("outfit_pajama", home?.equippedOutfitId)
        assertEquals("accessory_beret", home?.equippedAccessoryId)
        assertEquals("decor_vase", home?.equippedDecorations?.single()?.itemId)
        assertEquals(history.toSet(), reopened.walletDao().history(userId).map { it.id }.toSet())
        assertEquals(1, reopened.itemConsumptionDao().count())
    }

    @Test
    fun completePurchaseEquip_closeReopen_keepsEverythingAndRejectsRewardReplay() = runBlocking {
        val (database, userId) = fixture.seededDatabase()
        val giftId = database.walletDao().history(userId).single().id
        assertTrue(fixture.claim(database, userId, "wake") is CompleteQuestResult.Awarded)
        assertTrue(fixture.claim(database, userId, "start_day") is CompleteQuestResult.Awarded)
        assertTrue(fixture.claim(database, userId, "personal_goal") is CompleteQuestResult.Awarded)
        assertEquals(150L, database.walletDao().balance(userId))
        val operation = Uuid.random().toString()
        val purchase = fixture.shop(database).purchase(userId, "outfit_pajama", operation)
        assertTrue(purchase is PurchaseResult.Purchased)
        assertEquals(EquipResult.Equipped, fixture.companion(database).equip(userId, "outfit_pajama"))
        assertEquals(0L, database.walletDao().balance(userId))
        val history = database.walletDao().history(userId)
        assertEquals(5, history.size)
        val date = fixture.time.snapshot().localDate
        val attempts = listOf("wake", "start_day", "personal_goal").map { questId ->
            questId to fixture.attempt(database, userId, questId, date).attempt.id
        }
        database.close()
        val reopened = fixture.open()
        val home = fixture.repository(reopened).observeHome().first()
        assertNotNull(home)
        assertEquals(0L, home.coinBalance)
        assertEquals("outfit_pajama", home.equippedOutfitId)
        assertEquals("Bộ đồ ngủ", home.equippedOutfitName)
        assertEquals(1L, reopened.inventoryDao().quantity(userId, "outfit_pajama"))
        val reopenedIds = reopened.walletDao().history(userId).map { it.id }
        assertEquals(history.map { it.id }.toSet(), reopenedIds.toSet())
        assertTrue(giftId in reopenedIds)
        attempts.forEach { (questId, attemptId) ->
            val replay = fixture.quests(reopened).complete(userId, questId, date, attemptId)
            assertTrue(replay is CompleteQuestResult.AlreadyClaimed)
        }
        val purchaseReplay = fixture.shop(reopened).purchase(userId, "outfit_pajama", operation)
        assertTrue(purchaseReplay is PurchaseResult.AlreadyPurchased)
        assertEquals(0L, reopened.walletDao().balance(userId))
        assertEquals(5, reopened.walletDao().history(userId).size)
        assertEquals(SeedData.GIFT_AMOUNT, reopened.walletDao().history(userId).single { it.id == giftId }.amountSigned)
    }
}
