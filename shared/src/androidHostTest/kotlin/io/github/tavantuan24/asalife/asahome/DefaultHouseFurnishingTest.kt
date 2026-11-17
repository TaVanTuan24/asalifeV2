package io.github.tavantuan24.asalife.asahome

import io.github.tavantuan24.asalife.asahome.catalog.AsaHomeCatalog
import io.github.tavantuan24.asalife.asahome.data.HomeGrid
import io.github.tavantuan24.asalife.asahome.data.SeedResult
import io.github.tavantuan24.asalife.asahome.data.credit
import io.github.tavantuan24.asalife.asahome.economy.AsaHomePrices
import io.github.tavantuan24.asalife.asahome.economy.HomePurchaseResult
import io.github.tavantuan24.asalife.data.local.FileDatabaseFixture
import io.github.tavantuan24.asalife.data.repository.RoomWalletRepository
import io.github.tavantuan24.asalife.data.repository.seededDatabase
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Paid houses get a free default layout so they are never an empty grid. */
@OptIn(ExperimentalUuidApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class DefaultHouseFurnishingTest {
    private val fixture = FileDatabaseFixture()

    @After
    fun tearDown() = fixture.close()

    private fun op() = Uuid.random().toString()

    @Test
    fun paidHouses_receiveDefaultFurnitureInEveryUnlockedRoom_idempotently() = runBlocking<Unit> {
        val (db, userId) = fixture.seededDatabase()
        val feature = AsaHomeFeature.room(db, fixture.time, RoomWalletRepository(db)) { userId }
        assertIs<SeedResult.Ready>(feature.ensureReady())
        db.credit(userId, 10_000L)
        val paid = listOf(
            AsaHomeCatalog.COZY_STUDIO,
            AsaHomeCatalog.MODERN_APARTMENT,
            AsaHomeCatalog.TOWNHOUSE,
            AsaHomeCatalog.DREAM_VILLA,
        )
        for (houseId in paid) {
            assertIs<HomePurchaseResult.Purchased>(feature.buyHouse(userId, houseId, op()), houseId)
        }
        // ensureReady after a purchase (hub refresh) must furnish even though seed was already cached.
        assertIs<SeedResult.Ready>(feature.ensureReady())
        val catalog = AsaHomeCatalog.default
        for (houseId in paid) {
            val expectedRooms = catalog.rooms(houseId).filter { it.unlockedByDefault }.map { it.roomId }.toSet()
            val placedRooms = feature.furniture.placements(userId, houseId).map { it.roomId }.toSet()
            assertEquals(expectedRooms, placedRooms, "$houseId rooms=$placedRooms")
            assertTrue(feature.furniture.placements(userId, houseId).isNotEmpty(), houseId)
            assertEquals(emptyList(), feature.integrity.check(userId, houseId, HomeGrid, feature.geometry), houseId)
        }
        val again = feature.defaultHouseFurnishing.furnishOwned(userId)
        assertTrue(again.all { it.alreadyGranted && it.placed == 0 }, again.toString())
        // Locked rooms stay empty until the unlock project completes.
        assertTrue(feature.furniture.placements(userId, AsaHomeCatalog.COZY_STUDIO).none { it.roomId == "studio_balcony" })
    }

    @Test
    fun layouts_areAcceptedWithNoRejections() = runBlocking<Unit> {
        val (db, userId) = fixture.seededDatabase()
        val feature = AsaHomeFeature.room(db, fixture.time, RoomWalletRepository(db), starterFurniture = false) { userId }
        assertIs<SeedResult.Ready>(feature.ensureReady())
        db.credit(userId, 10_000L)
        DefaultHouseFurnishing.LAYOUTS.keys.forEach { houseId ->
            assertIs<HomePurchaseResult.Purchased>(feature.buyHouse(userId, houseId, op()), houseId)
        }
        val results = feature.defaultHouseFurnishing.furnishOwned(userId)
        results.forEach { r ->
            assertEquals(emptyList(), r.rejected, r.toString())
            assertEquals(DefaultHouseFurnishing.LAYOUTS.getValue(r.houseId).size, r.placed, r.toString())
        }
        assertTrue(AsaHomePrices.DREAM_VILLA + AsaHomePrices.TOWNHOUSE + AsaHomePrices.MODERN_APARTMENT + AsaHomePrices.COZY_STUDIO < 10_000L)
    }
}
