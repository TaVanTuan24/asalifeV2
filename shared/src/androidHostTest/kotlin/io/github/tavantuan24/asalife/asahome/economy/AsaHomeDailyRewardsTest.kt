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
import io.github.tavantuan24.asalife.asahome.catalog.AsaHomeCatalog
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
        assertFalse(first.gift.justClaimed, "the gift box waits for the user to open it")
        assertTrue(first.tasks.single { it.id == "visit" }.justCompleted)
        assertEquals(AsaHomePrices.TASK_VISIT, first.coinsGranted)
        val afterVisit = db.walletDao().balance(userId)
        assertEquals(before + AsaHomePrices.TASK_VISIT, afterVisit)
        val box = rewards.openGift(userId)
        assertTrue(box.gift.justClaimed)
        assertEquals(box.gift.amount, box.coinsGranted)
        val afterEnter = db.walletDao().balance(userId)
        assertEquals(afterVisit + box.gift.amount, afterEnter)
        assertFalse(rewards.openGift(userId).gift.justClaimed)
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
        val wishCoins = rows.filter { it.idempotencyKey.startsWith("asahome:wish:") }.sumOf { it.amountSigned }
        assertEquals(box.gift.amount + AsaHomePrices.TASK_VISIT + AsaHomePrices.TASK_TALK + AsaHomePrices.TASK_PLACE + wishCoins, rows.sumOf { it.amountSigned })
        assertEquals(afterEnter + AsaHomePrices.TASK_TALK + AsaHomePrices.TASK_PLACE + wishCoins, db.walletDao().balance(userId))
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

    @Test
    fun wish_comesTrueWhenAMatchingItemIsPlacedToday_once() = runBlocking<Unit> {
        val (db, userId) = fixture.seededDatabase()
        val feature = AsaHomeFeature.room(db, fixture.time, RoomWalletRepository(db), starterFurniture = false) { userId }
        feature.ensureReady()
        val rewards = feature.dailyRewards!!
        val first = rewards.onEnter(userId)
        val wish = first.wishes.single()
        assertFalse(wish.done)
        val cat = when (wish.id) {
            "add_plant" -> "plant_small_a"
            "add_light" -> "lamp_round_table"
            "add_seat" -> "chair_cushion_pink"
            "add_decor" -> "teddy_bear"
            "add_rug" -> "rug_doormat"
            "add_storage" -> "bookshelf_low"
            "add_table" -> "table_coffee_wood"
            else -> null
        }
        val after = if (cat != null) {
            fixture.epochMillis += 60_000L // a minute after arriving
            assertTrue(feature.furniture.grantFree(userId, "wish-test", mapOf(cat to 1L)))
            val state = feature.home.state(userId)!!
            val res = feature.furniture.applyLayoutRequest(
                userId,
                io.github.tavantuan24.asalife.asahome.data.LayoutChange.Place(Uuid.random().toString(), state.layoutRevision, cat, state.activeRoomId!!, 2, 2, 0),
                feature.geometry,
            )
            assertTrue(res.accepted, "placed $cat")
            rewards.onPlace(userId)
        } else if (wish.id == "chat") {
            rewards.onTalk(userId)
        } else {
            return@runBlocking // life_step needs a quest row; covered by the pure tests
        }
        val w = after.wishes.single { it.id == wish.id }
        assertTrue(w.done && w.justDone, "wish ${wish.id} fulfilled")
        val rows = db.walletDao().history(userId).filter { it.idempotencyKey == AsaHomeDailyRewards.Keys.wish(userId, after.date, wish.id) }
        assertEquals(1, rows.size)
        assertEquals(AsaHomePrices.WISH_REWARD, rows.single().amountSigned)
        val again = rewards.snapshot(userId).wishes.single { it.id == wish.id }
        assertTrue(again.done && !again.justDone)
        assertTrue(after.diary.first().lines.any { it.vi.startsWith("Điều ước thành sự thật") })
    }

    @Test
    fun starterFurnishing_neverFulfilsAWishByItself() = runBlocking<Unit> {
        val (db, userId) = fixture.seededDatabase()
        val feature = AsaHomeFeature.room(db, fixture.time, RoomWalletRepository(db), starterFurniture = true) { userId }
        feature.ensureReady()
        assertTrue(feature.furniture.placements(userId, AsaHomeCatalog.STARTER_ROOM).isNotEmpty(), "starter room is furnished today")
        val first = feature.dailyRewards!!.onEnter(userId)
        assertTrue(first.wishes.filter { it.id.startsWith("add_") }.none { it.done }, "starter items placed before the visit do not count: ${first.wishes}")
        assertEquals(AsaHomePrices.TASK_VISIT, first.coinsGranted)
    }

    @Test
    fun welcomeBack_afterThreeDaysAway_isAGiftNotAPenalty() = runBlocking<Unit> {
        val (db, userId) = fixture.seededDatabase()
        val feature = AsaHomeFeature.room(db, fixture.time, RoomWalletRepository(db), starterFurniture = false) { userId }
        feature.ensureReady()
        val rewards = feature.dailyRewards!!
        rewards.onEnter(userId)
        val day = 86_400_000L
        fixture.epochMillis += day
        val second = rewards.onEnter(userId)
        assertEquals(2, second.streak!!.days)
        assertFalse(second.streak!!.welcomeBack)
        fixture.epochMillis += 2 * day // one missed day: chain survives
        val third = rewards.onEnter(userId)
        assertEquals(3, third.streak!!.days, "a single missed day does not break the soft streak")
        fixture.epochMillis += 5 * day
        val before = db.walletDao().balance(userId)
        val back = rewards.onEnter(userId)
        assertTrue(back.streak!!.welcomeBack)
        assertEquals(4, back.streak!!.daysAway)
        assertEquals(1, back.streak!!.days, "fresh start, nothing taken away")
        assertTrue(db.walletDao().balance(userId) >= before + AsaHomePrices.WELCOME_BACK + AsaHomePrices.TASK_VISIT)
        assertFalse(rewards.onEnter(userId).streak!!.welcomeBack, "once per return")
        assertTrue(back.diary.first().lines.first().vi.startsWith("Bạn về nhà rồi"))
    }

    @Test
    fun bond_levelsUpFromLedgerPoints_withOneTimeMilestoneGrants() = runBlocking<Unit> {
        val (db, userId) = fixture.seededDatabase()
        val feature = AsaHomeFeature.room(db, fixture.time, RoomWalletRepository(db), starterFurniture = false) { userId }
        feature.ensureReady()
        val rewards = feature.dailyRewards!!
        var last: AsaHomePresence? = null
        var leveled: Int? = null
        repeat(3) {
            rewards.onEnter(userId)
            rewards.onTalk(userId)
            last = rewards.openGift(userId)
            if (last!!.bond?.justLeveled != null) leveled = last!!.bond?.justLeveled
            fixture.epochMillis += 86_400_000L
        }
        val bond = rewards.snapshot(userId).bond!!
        assertTrue(bond.points >= 9, "3 days x (visit + talk + gift) = 9+ points: ${bond.points}")
        assertTrue(bond.level >= 2)
        val grants = db.walletDao().history(userId).filter { it.idempotencyKey == AsaHomeDailyRewards.Keys.bond(userId, 2) }
        assertEquals(1, grants.size, "level 2 milestone granted once")
        assertEquals(AsaHomeCompanion.BOND_LEVELS[1].reward, grants.single().amountSigned)
        assertTrue(leveled == null || leveled!! >= 2)
        assertEquals(AsaHomeCompanion.BOND_LEVELS[2].at, bond.nextAt)
    }
}
