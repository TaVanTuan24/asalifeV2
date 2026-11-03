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
        assertEquals(EquipResult.NotOwned, fixture.companion(database).equip(userId, "accessory_bow"))
        assertEquals(EquipResult.NotOwned, fixture.companion(database).equip(userId, "outfit_sakura"))
        assertEquals(EquipResult.UnsupportedSlot, fixture.companion(database).equip(userId, "food_cookie"))
        assertEquals(EquipResult.UnsupportedSlot, fixture.companion(database).equip(userId, "decor_plant"))
        assertEquals(EquipResult.InvalidItem, fixture.companion(database).equip(userId, "missing"))
        assertEquals(beforeMoney, database.walletDao().history(userId))
        assertEquals(before, database.companionDao().find(userId))
        assertEquals(null, before?.equippedOutfitId)
        assertEquals(null, before?.equippedAccessoryId)
    }

    @Test
    fun equipAndSwitchOutfit_updatesHomeFlowAndSurvivesFileReopen() = runBlocking {
        val (database, userId) = fixture.seededDatabase()
        database.exec("INSERT INTO inventory_entries (userId, itemId, quantity) VALUES ('$userId', 'outfit_sakura', 1)")
        database.exec("INSERT INTO inventory_entries (userId, itemId, quantity) VALUES ('$userId', 'outfit_evening', 1)")
        database.exec("INSERT INTO inventory_entries (userId, itemId, quantity) VALUES ('$userId', 'accessory_bow', 1)")
        val seen = mutableListOf<String?>()
        val ready = CompletableDeferred<Unit>()
        val job = launch {
            fixture.repository(database).observeHome().collect { snapshot ->
                seen += snapshot?.equippedOutfitId
                if (snapshot != null && !ready.isCompleted) ready.complete(Unit)
            }
        }
        ready.await()
        assertEquals(EquipResult.Equipped, fixture.companion(database).equip(userId, "accessory_bow"))
        assertEquals(EquipResult.Equipped, fixture.companion(database).equip(userId, "outfit_sakura"))
        val afterSakura = fixture.repository(database).observeHome().first()
        assertNotNull(afterSakura)
        assertEquals("outfit_sakura", afterSakura.equippedOutfitId)
        assertEquals("outfit.sakura.v1", afterSakura.equippedOutfitAssetKey)
        assertEquals("accessory_bow", afterSakura.equippedAccessoryId)
        assertEquals("accessory.bow.v1", afterSakura.equippedAccessoryAssetKey)
        assertEquals(50L, afterSakura.coinBalance)
        assertEquals(EquipResult.Equipped, fixture.companion(database).equip(userId, "outfit_evening"))
        val switched = fixture.repository(database).observeHome().first()
        assertNotNull(switched)
        assertEquals("outfit_evening", switched.equippedOutfitId)
        assertEquals("accessory_bow", switched.equippedAccessoryId)
        assertTrue(seen.isNotEmpty())
        job.cancel()
        val balance = database.walletDao().balance(userId)
        database.close()
        val reopened = fixture.open()
        val home = fixture.repository(reopened).observeHome().first()
        assertNotNull(home)
        assertEquals("outfit_evening", home.equippedOutfitId)
        assertEquals("accessory_bow", home.equippedAccessoryId)
        assertEquals(1L, reopened.inventoryDao().quantity(userId, "outfit_sakura"))
        assertEquals(1L, reopened.inventoryDao().quantity(userId, "outfit_evening"))
        assertEquals(balance, home.coinBalance)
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
        val purchase = fixture.shop(database).purchase(userId, "outfit_sakura", operation)
        assertTrue(purchase is PurchaseResult.Purchased)
        assertEquals(EquipResult.Equipped, fixture.companion(database).equip(userId, "outfit_sakura"))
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
        assertEquals("outfit_sakura", home.equippedOutfitId)
        assertEquals("Váy hoa anh đào", home.equippedOutfitName)
        assertEquals(1L, reopened.inventoryDao().quantity(userId, "outfit_sakura"))
        val reopenedIds = reopened.walletDao().history(userId).map { it.id }
        assertEquals(history.map { it.id }.toSet(), reopenedIds.toSet())
        assertTrue(giftId in reopenedIds)
        attempts.forEach { (questId, attemptId) ->
            val replay = fixture.quests(reopened).complete(userId, questId, date, attemptId)
            assertTrue(replay is CompleteQuestResult.AlreadyClaimed)
        }
        val purchaseReplay = fixture.shop(reopened).purchase(userId, "outfit_sakura", operation)
        assertTrue(purchaseReplay is PurchaseResult.AlreadyPurchased)
        assertEquals(0L, reopened.walletDao().balance(userId))
        assertEquals(5, reopened.walletDao().history(userId).size)
        assertEquals(SeedData.GIFT_AMOUNT, reopened.walletDao().history(userId).single { it.id == giftId }.amountSigned)
    }
}
