package io.github.tavantuan24.asalife.asahome

import io.github.tavantuan24.asalife.asahome.FakeAsaHomeBackend.Companion.USER
import io.github.tavantuan24.asalife.asahome.catalog.AsaHomeCatalog
import io.github.tavantuan24.asalife.asahome.economy.AsaHomePrices
import io.github.tavantuan24.asalife.asahome.data.HomeProjectStatus
import io.github.tavantuan24.asalife.asahome.data.HomePurchaseKind
import io.github.tavantuan24.asalife.asahome.economy.AsaHomeLedger
import io.github.tavantuan24.asalife.asahome.economy.AsaHomePricing
import io.github.tavantuan24.asalife.asahome.economy.BuyFurnitureUseCase
import io.github.tavantuan24.asalife.asahome.economy.BuyHouseUseCase
import io.github.tavantuan24.asalife.asahome.economy.CompleteProjectResult
import io.github.tavantuan24.asalife.asahome.economy.CompleteProjectUseCase
import io.github.tavantuan24.asalife.asahome.economy.EnsureStarterHomeUseCase
import io.github.tavantuan24.asalife.asahome.economy.HomeEconomyRules
import io.github.tavantuan24.asalife.asahome.economy.HomePurchaseResult
import io.github.tavantuan24.asalife.asahome.economy.ObserveHomePurchaseHistoryUseCase
import io.github.tavantuan24.asalife.asahome.economy.OfferStatus
import io.github.tavantuan24.asalife.asahome.economy.OperationIds
import io.github.tavantuan24.asalife.asahome.economy.SelectActiveHouseUseCase
import io.github.tavantuan24.asalife.asahome.economy.SelectHouseResult
import io.github.tavantuan24.asalife.asahome.economy.StartProjectUseCase
import io.github.tavantuan24.asalife.asahome.economy.toPurchaseResult
import io.github.tavantuan24.asalife.asahome.projects.HomeUnlocks
import io.github.tavantuan24.asalife.asahome.projects.UnlockRequirement
import io.github.tavantuan24.asalife.domain.model.PurchaseResult
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

class AsaHomeEconomyUseCasesTest {
    private val catalog = AsaHomeCatalog.default
    private val rules = HomeEconomyRules(catalog)
    private val be = FakeAsaHomeBackend()
    private val clock = { be.now }
    private val ensureStarter = EnsureStarterHomeUseCase(be.home, catalog)
    private val buyHouse = BuyHouseUseCase(be.loader, be.purchases, rules)
    private val buyFurniture = BuyFurnitureUseCase(be.loader, be.purchases, rules)
    private val startProject = StartProjectUseCase(be.loader, be.purchases, rules)
    private val completeProject = CompleteProjectUseCase(be.home, catalog, clock)
    private val selectHouse = SelectActiveHouseUseCase(be.home, catalog)
    private var opSeq = 0

    private fun uuidOf(n: Int): String = "00000000-0000-4000-8000-" + n.toString().padStart(12, '0')

    private fun op(): String = uuidOf(++opSeq)

    private suspend fun setup(coins: Long = 0L) {
        assertNotNull(ensureStarter(USER))
        if (coins > 0) be.credit(coins, type = "GIFT", source = "NEW_USER")
    }

    private fun questDays(questId: String, amount: Long, vararg dates: String) = dates.forEach { be.credit(amount, questId, it) }

    @Test
    fun operationIds_mustBeCanonicalUuids() {
        assertTrue(OperationIds.isValid("123e4567-e89b-42d3-a456-426614174000"))
        assertTrue(!OperationIds.isValid("op-1") && !OperationIds.isValid("") && !OperationIds.isValid("123e4567e89b42d3a456426614174000"))
    }

    @Test
    fun starterHome_isGrantedIdempotentlyWithoutTouchingTheLedger() = runTest {
        ensureStarter(USER)
        val state = assertNotNull(ensureStarter(USER))
        assertEquals("starter_room" to "starter_main", state.activeHouseId to state.activeRoomId)
        assertEquals(setOf("starter_room"), be.owned.keys)
        assertNull(be.owned.getValue("starter_room").purchaseTransactionId)
        assertTrue(be.ledger.isEmpty())
        assertEquals(HomePurchaseResult.AlreadyOwned, buyHouse(USER, "starter_room", op()))
        assertEquals(0, be.primitiveCalls, "rules refuse before the transaction")
    }

    @Test
    fun buyHouse_debitsTheExistingLedgerOnce_andGrantsOwnership() = runTest {
        setup(2_000)
        val opId = op()
        val result = assertIs<HomePurchaseResult.Purchased>(buyHouse(USER, "cozy_studio", opId))
        assertEquals(2_000L - AsaHomePrices.COZY_STUDIO, be.balance)
        assertEquals(result.transactionId, be.owned.getValue("cozy_studio").purchaseTransactionId)
        val debit = be.ledger.last()
        assertEquals("PURCHASE", debit.type)
        assertEquals("ASAHOME_HOUSE", debit.sourceType)
        assertEquals(-AsaHomePrices.COZY_STUDIO, debit.amountSigned)
        assertEquals("asahome:purchase:$USER:$opId", debit.idempotencyKey)
        assertEquals(AsaHomeLedger.idempotencyKey(USER, opId), debit.idempotencyKey)
        assertEquals(PurchaseResult.Purchased(debit.id, "cozy_studio"), result.toPurchaseResult())

        // Replay of the same operation reaches the primitive (not the "already owned" rule): original result.
        assertEquals(HomePurchaseResult.AlreadyPurchased(result.transactionId, "cozy_studio"), buyHouse(USER, "cozy_studio", opId))
        assertEquals(2_000L - AsaHomePrices.COZY_STUDIO, be.balance)
        // Same operationId for a different request is refused.
        assertEquals(HomePurchaseResult.InvalidOperation, buyHouse(USER, "modern_apartment", opId))
        assertEquals(HomePurchaseResult.InvalidOperation, buyFurniture(USER, "chair_desk_lavender", 1, opId))
        // New operation id: already owned, nothing charged.
        assertEquals(HomePurchaseResult.AlreadyOwned, buyHouse(USER, "cozy_studio", op()))
        assertEquals(2_000L - AsaHomePrices.COZY_STUDIO, be.balance)
        assertEquals(1, be.purchaseRows.size)
    }

    @Test
    fun insufficientBalance_isReportedWithoutAnyWrite() = runTest {
        setup(200)
        val ledgerSize = be.ledger.size
        val result = assertIs<HomePurchaseResult.InsufficientFunds>(buyHouse(USER, "cozy_studio", op()))
        assertEquals(AsaHomePrices.COZY_STUDIO to 200L, result.required to result.available)
        assertEquals(AsaHomePrices.COZY_STUDIO - 200L, result.missing)
        assertEquals(PurchaseResult.InsufficientFunds(AsaHomePrices.COZY_STUDIO, 200), result.toPurchaseResult())
        assertEquals(HomePurchaseResult.InsufficientFunds(AsaHomePrices.furniture("bed_single_pink") * 4, 200), buyFurniture(USER, "bed_single_pink", 4, op()))
        assertEquals(ledgerSize, be.ledger.size)
        assertTrue(be.purchaseRows.isEmpty())
        assertEquals(setOf("starter_room"), be.owned.keys)
    }

    @Test
    fun invalidInputs_neverReachTheTransaction() = runTest {
        setup(100_000)
        assertEquals(HomePurchaseResult.InvalidOperation, buyHouse(USER, "cozy_studio", "not-a-uuid"))
        assertEquals(HomePurchaseResult.InvalidOperation, buyFurniture(USER, "chair_desk_lavender", 0, op()))
        assertEquals(HomePurchaseResult.InvalidOperation, buyFurniture(USER, "chair_desk_lavender", -2, op()))
        assertEquals(HomePurchaseResult.InvalidItem, buyHouse(USER, "castle", op()))
        assertEquals(HomePurchaseResult.InvalidItem, buyFurniture(USER, "unicorn", 1, op()))
        assertEquals(HomePurchaseResult.InvalidItem, startProject(USER, "nope", op()))
        assertEquals(0, be.primitiveCalls)
        assertEquals(100_000L, be.balance)
        assertNull(AsaHomePricing.total(Long.MAX_VALUE / 2, 3))
        assertNull(AsaHomePricing.total(0, 1))
        assertEquals(300L, AsaHomePricing.total(100, 3))
    }

    @Test
    fun buyFurniture_stacksUpToTheCap_andRespectsTierAndUpgradeGates() = runTest {
        setup(10_000)
        assertIs<HomePurchaseResult.Purchased>(buyFurniture(USER, "chair_desk_lavender", 3, op()))
        assertEquals(3L, be.inventoryMap["chair_desk_lavender"])
        assertEquals(10_000L - AsaHomePrices.furniture("chair_desk_lavender") * 3, be.balance)
        assertEquals(HomePurchaseResult.QuantityCapReached(10, 3), buyFurniture(USER, "chair_desk_lavender", 8, op()))
        assertIs<HomePurchaseResult.Purchased>(buyFurniture(USER, "chair_desk_lavender", 7, op()))
        assertEquals(HomePurchaseResult.QuantityCapReached(10, 10), buyFurniture(USER, "chair_desk_lavender", 1, op()))
        assertEquals(PurchaseResult.AlreadyOwned, HomePurchaseResult.QuantityCapReached(10, 10).toPurchaseResult())

        assertEquals(HomePurchaseResult.TierTooLow(1, 0), buyFurniture(USER, "bed_double_lavender", 1, op()))
        assertEquals(HomePurchaseResult.NeedsProject(AsaHomeCatalog.UPGRADE_STARTER_BED), buyFurniture(USER, "bed_bunk_sky", 1, op()))
        assertIs<HomePurchaseResult.Purchased>(buyHouse(USER, "cozy_studio", op()))
        assertIs<HomePurchaseResult.Purchased>(buyFurniture(USER, "bed_double_lavender", 1, op()))
        assertEquals(PurchaseResult.InvalidItem, HomePurchaseResult.TierTooLow(1, 0).toPurchaseResult())
    }

    @Test
    fun projects_lockedByRealProgression_thenStartAndComplete() = runTest {
        setup(5_000)
        val locked = assertIs<HomePurchaseResult.Locked>(startProject(USER, "wallpaper:starter_room:stripe_mint", op()))
        assertEquals(listOf(UnlockRequirement.QuestCompletions("wake", 2)), locked.unmet.map { it.requirement })
        assertEquals(0L, locked.unmet.single().current)
        assertEquals(HomePurchaseResult.HouseNotOwned, startProject(USER, "unlock_room:studio_balcony", op()))

        questDays("wake", 30, "2026-11-14", "2026-11-15")
        val startOp = op()
        assertIs<HomePurchaseResult.Purchased>(startProject(USER, "wallpaper:starter_room:stripe_mint", startOp))
        assertEquals(5_060L - AsaHomePrices.project("wallpaper:starter_room:stripe_mint"), be.balance)
        val record = be.projectRows.single()
        assertEquals(startOp, record.id)
        assertEquals("starter_room", record.houseId)
        assertEquals(HomeProjectStatus.ACTIVE, record.status)
        assertEquals("ASAHOME_PROJECT", be.ledger.last().sourceType)
        assertEquals(HomePurchaseKind.PROJECT, be.purchaseRows.single().kind)
        assertEquals(HomePurchaseResult.AlreadyOwned, startProject(USER, "wallpaper:starter_room:stripe_mint", op()))
        // Replay of the start operation is idempotent.
        assertIs<HomePurchaseResult.AlreadyPurchased>(startProject(USER, "wallpaper:starter_room:stripe_mint", startOp))

        assertEquals(CompleteProjectResult.Completed(startOp, "wallpaper:starter_room:stripe_mint"), completeProject(USER, startOp))
        assertEquals(CompleteProjectResult.AlreadyCompleted(startOp), completeProject(USER, startOp))
        assertEquals(CompleteProjectResult.NotFound, completeProject(USER, "missing"))
        assertTrue(HomeUnlocks(catalog, be.loader.load(USER).completedProjectIds).isStyleUnlocked("starter_room", "wall_stripe_mint"))
    }

    @Test
    fun expansionProject_waitsForItsBuildTime_andGrowsTheRoom() = runTest {
        setup(1_000)
        questDays("start_day", 20, "2026-11-10", "2026-11-12", "2026-11-14")
        val id = op()
        assertIs<HomePurchaseResult.Purchased>(startProject(USER, "expand_room:starter_main", id))
        be.now += 30 * 60_000L
        val notReady = assertIs<CompleteProjectResult.NotReady>(completeProject(USER, id))
        assertEquals(30 * 60_000L, notReady.remainingMillis)
        be.now += 30 * 60_000L
        assertIs<CompleteProjectResult.Completed>(completeProject(USER, id))
        val grid = HomeUnlocks(catalog, be.loader.load(USER).completedProjectIds).roomGrid(catalog.room("starter_room", "starter_main")!!)
        assertEquals(8 to 8, grid.width to grid.height)
    }

    @Test
    fun upgradeProject_unlocksUpgradedFurnitureInTheShop() = runTest {
        setup(2_000)
        questDays("personal_goal", 50, "2026-11-01", "2026-11-02", "2026-11-03")
        val id = op()
        assertIs<HomePurchaseResult.Purchased>(startProject(USER, AsaHomeCatalog.UPGRADE_STARTER_BED, id))
        assertEquals(HomePurchaseResult.NeedsProject(AsaHomeCatalog.UPGRADE_STARTER_BED), buyFurniture(USER, "bed_bunk_sky", 1, op()))
        be.now += 30 * 60_000L
        assertIs<CompleteProjectResult.Completed>(completeProject(USER, id))
        assertIs<HomePurchaseResult.Purchased>(buyFurniture(USER, "bed_bunk_sky", 1, op()))
    }

    @Test
    fun prerequisiteProject_mustBeCompletedFirst() = runTest {
        setup(100_000)
        assertIs<HomePurchaseResult.Purchased>(buyHouse(USER, "townhouse", op()))
        var date = LocalDate(2026, 9, 1)
        repeat(60) {
            be.credit(20, "start_day", date.toString())
            date = date.plus(1, DateTimeUnit.DAY)
        }
        val garden = assertIs<HomePurchaseResult.Locked>(startProject(USER, "unlock_room:town_garden", op()))
        assertEquals(listOf(UnlockRequirement.ProjectCompleted(AsaHomeCatalog.EXPAND_TOWNHOUSE_LIVING)), garden.unmet.map { it.requirement })
        val expand = op()
        assertIs<HomePurchaseResult.Purchased>(startProject(USER, AsaHomeCatalog.EXPAND_TOWNHOUSE_LIVING, expand))
        be.now += 360 * 60_000L
        assertIs<CompleteProjectResult.Completed>(completeProject(USER, expand))
        assertIs<HomePurchaseResult.Purchased>(startProject(USER, "unlock_room:town_garden", op()))
    }

    @Test
    fun selectActiveHouse_validatesOwnershipAndRoomLocks_consistentWithPersistence() = runTest {
        setup(10_000)
        assertEquals(SelectHouseResult.HouseNotOwned, selectHouse(USER, "cozy_studio"))
        assertEquals(SelectHouseResult.HouseNotOwned, selectHouse(USER, "castle"))
        assertIs<HomePurchaseResult.Purchased>(buyHouse(USER, "cozy_studio", op()))
        val selected = assertIs<SelectHouseResult.Selected>(selectHouse(USER, "cozy_studio"))
        assertEquals("cozy_studio" to "studio_main", selected.state.activeHouseId to selected.state.activeRoomId)
        assertEquals(SelectHouseResult.RoomLocked, selectHouse(USER, "cozy_studio", "studio_balcony"))
        assertEquals(SelectHouseResult.UnknownRoom, selectHouse(USER, "cozy_studio", "attic"))
        questDays("wake", 30, "2026-11-01", "2026-11-02", "2026-11-03")
        val id = op()
        assertIs<HomePurchaseResult.Purchased>(startProject(USER, "unlock_room:studio_balcony", id))
        be.now += 120 * 60_000L
        assertIs<CompleteProjectResult.Completed>(completeProject(USER, id))
        // The fake applies RoomHomeRepository's "unlock_room:<roomId>" rule, so this proves the ids line up.
        val balcony = assertIs<SelectHouseResult.Selected>(selectHouse(USER, "cozy_studio", "studio_balcony"))
        assertEquals("studio_balcony", balcony.state.activeRoomId)
        assertEquals("starter_main", assertIs<SelectHouseResult.Selected>(selectHouse(USER, "starter_room")).state.activeRoomId)
    }

    @Test
    fun purchaseHistory_isNewestFirst() = runTest {
        setup(5_000)
        assertIs<HomePurchaseResult.Purchased>(buyFurniture(USER, "plant_potted", 2, op()))
        be.now += 1
        assertIs<HomePurchaseResult.Purchased>(buyHouse(USER, "cozy_studio", op()))
        val history = ObserveHomePurchaseHistoryUseCase(be.purchases)(USER).first()
        assertEquals(listOf("cozy_studio", "plant_potted"), history.map { it.itemId })
        assertEquals(listOf(AsaHomePrices.COZY_STUDIO, AsaHomePrices.furniture("plant_potted")), history.map { it.unitPrice })
        assertEquals(listOf(1L, 2L), history.map { it.quantity })
    }

    @Test
    fun offers_explainWhyAnItemCannotBeBought() = runTest {
        setup(100)
        val state = be.loader.load(USER)
        val furniture = rules.furnitureOffers(state).associateBy { it.item.id }
        assertEquals(OfferStatus.Available, furniture.getValue("chair_desk_lavender").status)
        assertEquals(OfferStatus.TooExpensive(AsaHomePrices.furniture("bed_single_pink") - 100), furniture.getValue("bed_single_pink").status)
        assertEquals(OfferStatus.Locked(HomePurchaseResult.TierTooLow(1, 0)), furniture.getValue("cabinet_tv").status)
        val houses = rules.houseOffers(state)
        assertEquals(OfferStatus.Owned, houses.first().status)
        assertEquals(OfferStatus.TooExpensive(AsaHomePrices.COZY_STUDIO - 100), houses[1].status)
        val projects = rules.projectOffers(state, "starter_room").associateBy { it.item.id }
        assertIs<OfferStatus.Locked>(projects.getValue("expand_room:starter_main").status)
    }

    /** Invariants I1 and I7 over a random purchase sequence (with replays of earlier operation ids). */
    @Test
    fun randomPurchases_neverOverdraw_andLedgerMatchesPurchaseRows() = runTest {
        setup(3_000)
        val random = Random(42)
        val houseIds = catalog.houses.map { it.id }
        val furnitureIds = catalog.furniture.map { it.id }
        repeat(300) { i ->
            if (i % 25 == 0) be.credit(100, "personal_goal", "2026-10-" + (i / 25 + 1).toString().padStart(2, '0'))
            val opId = if (i > 0 && random.nextInt(10) == 0) uuidOf(random.nextInt(1, opSeq + 1)) else op()
            when (random.nextInt(3)) {
                0 -> buyHouse(USER, houseIds.random(random), opId)
                else -> buyFurniture(USER, furnitureIds.random(random), random.nextLong(1, 4), opId)
            }
            assertTrue(be.balance >= 0, "I1 balance never negative")
        }
        val homeDebits = be.ledger.filter { it.sourceType in AsaHomeLedger.sourceTypes }
        assertTrue(homeDebits.size > 10, "the sequence actually bought things: ${homeDebits.size}")
        assertEquals(-homeDebits.sumOf { it.amountSigned }, be.purchaseRows.sumOf { it.unitPrice * it.quantity }, "I1 spent == purchase rows")
        assertEquals(homeDebits.map { it.id }.toSet(), be.purchaseRows.map { it.transactionId }.toSet(), "I7")
        assertEquals(be.purchaseRows.size, be.purchaseRows.map { it.operationId }.toSet().size)
        be.inventoryMap.forEach { (id, qty) -> assertTrue(qty <= catalog.furniture(id)!!.maxOwned) }
    }
}
