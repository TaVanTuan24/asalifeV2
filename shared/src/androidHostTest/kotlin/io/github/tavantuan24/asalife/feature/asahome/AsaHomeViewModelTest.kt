package io.github.tavantuan24.asalife.feature.asahome

import android.os.Looper
import io.github.tavantuan24.asalife.asahome.AsaHomeFeature
import io.github.tavantuan24.asalife.asahome.data.credit
import io.github.tavantuan24.asalife.asahome.economy.AsaHomePrices
import io.github.tavantuan24.asalife.asahome.economy.OfferStatus
import io.github.tavantuan24.asalife.data.local.FileDatabaseFixture
import io.github.tavantuan24.asalife.data.repository.RoomWalletRepository
import io.github.tavantuan24.asalife.data.repository.seededDatabase
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Hub view model on a real Room v16 database and the existing wallet (one currency). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class AsaHomeViewModelTest {
    private val fixture = FileDatabaseFixture()

    @After
    fun tearDown() = fixture.close()

    private fun AsaHomeViewModel.await(what: String, predicate: (AsaHomeUiState) -> Boolean): AsaHomeUiState {
        repeat(400) {
            shadowOf(Looper.getMainLooper()).idle()
            val s = state.value
            if (predicate(s)) return s
            Thread.sleep(10)
        }
        error("timed out waiting for $what: ${state.value}")
    }

    @Test
    fun seedsShowsOffers_refusesWhenTooPoor_thenBuysWithTheWalletAndFillsInventory() = runBlocking<Unit> {
        val (db, userId) = fixture.seededDatabase()
        val feature = AsaHomeFeature.room(db, fixture.time, RoomWalletRepository(db)) { userId }
        val vm = AsaHomeViewModel(feature, AsaHomeTab.Shop)
        val loaded = vm.await("load") { !it.loading }
        assertEquals(false, loaded.failed)
        assertEquals(50L, loaded.balance) // existing new-user gift
        assertEquals("starter_room", loaded.activeHouseId)
        assertEquals(5, loaded.houses.size)
        assertEquals(OfferStatus.Owned, loaded.houses.first { it.item.id == "starter_room" }.status)
        assertEquals(50, loaded.shop.size)
        val chair = "chair_desk_lavender"
        val price = AsaHomePrices.furniture(chair)
        assertTrue(price > 50L, "test needs an item the new-user gift cannot afford")
        assertIs<OfferStatus.TooExpensive>(loaded.shop.first { it.item.id == chair }.status)

        vm.buyFurniture(chair)
        val poor = vm.await("insufficient") { !it.busy && it.notice != null }
        assertEquals(AsaHomeNotice.Insufficient(price - 50L), poor.notice)
        // ADR-016 starter items are owned and already placed; nothing bought
        assertTrue(poor.inventory.all { it.stored == 0L } && poor.inventory.none { it.def.id == chair }, poor.inventory.toString())

        db.credit(userId, 100L)
        vm.refresh()
        vm.await("credited") { it.balance == 150L }
        vm.buyFurniture(chair)
        val bought = vm.await("bought") { !it.busy && it.notice is AsaHomeNotice.Bought }
        assertEquals(150L - price, bought.balance)
        assertEquals(listOf(chair to 1L), bought.inventory.filter { it.stored > 0L }.map { it.def.id to it.stored })
        assertEquals(1L, bought.shop.first { it.item.id == chair }.owned)
    }

    @Test
    fun stylesTab_listsUnlockedAndLockedStyles_andAppliesAnUnlockedOne() = runBlocking<Unit> {
        val (db, userId) = fixture.seededDatabase()
        val feature = AsaHomeFeature.room(db, fixture.time, RoomWalletRepository(db)) { userId }
        val vm = AsaHomeViewModel(feature, AsaHomeTab.Styles)
        val loaded = vm.await("load") { !it.loading }
        assertTrue(loaded.styles.first { it.style.id == "wall_dots_pink" }.applied)
        assertTrue(!loaded.styles.first { it.style.id == "wall_brick_peach" }.unlocked)
        vm.applyStyle("wall_plain_cream")
        val after = vm.await("applied") { !it.busy && it.notice != null }
        assertEquals(AsaHomeNotice.StyleApplied, after.notice)
        assertTrue(after.styles.first { it.style.id == "wall_plain_cream" }.applied)
    }
}
