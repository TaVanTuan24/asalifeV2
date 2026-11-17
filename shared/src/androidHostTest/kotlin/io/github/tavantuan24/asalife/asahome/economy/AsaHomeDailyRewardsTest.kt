package io.github.tavantuan24.asalife.asahome.economy

import io.github.tavantuan24.asalife.asahome.AsaHomeFeature
import io.github.tavantuan24.asalife.asahome.data.credit
import kotlin.test.assertIs
import kotlin.uuid.Uuid
import io.github.tavantuan24.asalife.data.local.FileDatabaseFixture
import io.github.tavantuan24.asalife.data.repository.RoomWalletRepository
import io.github.tavantuan24.asalife.data.repository.seededDatabase
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class AsaHomeDailyRewardsTest {
    private val fixture = FileDatabaseFixture()

    @After
    fun tearDown() = fixture.close()

    @Test
    fun enter_isIdempotent_andTalkPlaceAddOnce() = runBlocking<Unit> {
        val (db, userId) = fixture.seededDatabase()
        val feature = AsaHomeFeature.room(db, fixture.time, RoomWalletRepository(db), starterFurniture = true) { userId }
        feature.ensureReady()
        val rewards = feature.dailyRewards!!
        val before = db.walletDao().balance(userId)
        val first = rewards.onEnter(userId)
        assertTrue(first.gift.justClaimed)
        assertTrue(first.tasks.single { it.id == "visit" }.justCompleted)
        assertEquals(AsaHomePrices.DAILY_GIFT + AsaHomePrices.TASK_VISIT, first.coinsGranted)
        val afterEnter = db.walletDao().balance(userId)
        assertEquals(before + AsaHomePrices.DAILY_GIFT + AsaHomePrices.TASK_VISIT, afterEnter)
        val second = rewards.onEnter(userId)
        assertFalse(second.gift.justClaimed)
        assertTrue(second.gift.claimedToday)
        assertEquals(0L, second.coinsGranted)
        assertEquals(afterEnter, db.walletDao().balance(userId))

        val talk = rewards.onTalk(userId)
        assertTrue(talk.tasks.single { it.id == "talk" }.justCompleted)
        assertEquals(AsaHomePrices.TASK_TALK, talk.coinsGranted)
        assertEquals(0L, rewards.onTalk(userId).coinsGranted)

        val place = rewards.onPlace(userId)
        assertTrue(place.tasks.single { it.id == "place" }.justCompleted)
        assertEquals(AsaHomePrices.TASK_PLACE, place.coinsGranted)
        assertEquals(0L, rewards.onPlace(userId).coinsGranted)

        val rows = db.walletDao().history(userId).filter { it.sourceType == AsaHomeDailyRewards.SOURCE }
        assertTrue(rows.all { it.type == AsaHomeDailyRewards.TYPE })
        assertEquals(AsaHomePrices.HOME_DAILY_TOTAL, rows.sumOf { it.amountSigned })
        assertEquals(afterEnter + AsaHomePrices.TASK_TALK + AsaHomePrices.TASK_PLACE, db.walletDao().balance(userId))
        assertTrue(place.affection.score >= 55)
    }

    @Test
    fun secondHome_unlocksAOneTimeAchievement() = runBlocking<Unit> {
        val (db, userId) = fixture.seededDatabase()
        val feature = AsaHomeFeature.room(db, fixture.time, RoomWalletRepository(db), starterFurniture = false) { userId }
        feature.ensureReady()
        db.credit(userId, 10_000L)
        val rewards = feature.dailyRewards!!
        val before = rewards.snapshot(userId)
        assertFalse(before.achievements.single { it.id == AsaHomeDailyRewards.ACH_SECOND_HOME }.unlocked)
        val bought = feature.buyHouse(userId, "cozy_studio", Uuid.random().toString())
        assertIs<HomePurchaseResult.Purchased>(bought)
        val after = rewards.snapshot(userId)
        val badge = after.achievements.single { it.id == AsaHomeDailyRewards.ACH_SECOND_HOME }
        assertTrue(badge.unlocked)
        val again = rewards.snapshot(userId)
        assertTrue(again.achievements.single { it.id == AsaHomeDailyRewards.ACH_SECOND_HOME }.unlocked)
        assertFalse(again.achievements.single { it.id == AsaHomeDailyRewards.ACH_SECOND_HOME }.justUnlocked)
        val grants = db.walletDao().history(userId).filter { it.idempotencyKey == AsaHomeDailyRewards.Keys.achievement(userId, AsaHomeDailyRewards.ACH_SECOND_HOME) }
        assertEquals(1, grants.size)
        assertEquals(AsaHomePrices.ACH_SECOND_HOME, grants.single().amountSigned)
    }
}
