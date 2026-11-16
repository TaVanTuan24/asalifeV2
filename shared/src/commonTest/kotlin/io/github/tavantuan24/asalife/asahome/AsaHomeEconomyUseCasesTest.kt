package io.github.tavantuan24.asalife.asahome

import io.github.tavantuan24.asalife.asahome.FakeAsaHomeEconomyRepository.Companion.USER
import io.github.tavantuan24.asalife.asahome.catalog.AsaHomeCatalog
import io.github.tavantuan24.asalife.asahome.economy.AsaHomeLedger
import io.github.tavantuan24.asalife.asahome.economy.AsaHomePricing
import io.github.tavantuan24.asalife.asahome.economy.BuyFurnitureUseCase
import io.github.tavantuan24.asalife.asahome.economy.BuyHouseUseCase
import io.github.tavantuan24.asalife.asahome.economy.CompleteProjectResult
import io.github.tavantuan24.asalife.asahome.economy.CompleteProjectUseCase
import io.github.tavantuan24.asalife.asahome.economy.EnsureStarterHomeUseCase
import io.github.tavantuan24.asalife.asahome.economy.HomeEconomyRules
import io.github.tavantuan24.asalife.asahome.economy.HomePurchaseKind
import io.github.tavantuan24.asalife.asahome.economy.HomePurchaseResult
import io.github.tavantuan24.asalife.asahome.economy.ObserveHomePurchaseHistoryUseCase
import io.github.tavantuan24.asalife.asahome.economy.OfferStatus
import io.github.tavantuan24.asalife.asahome.economy.OperationIds
import io.github.tavantuan24.asalife.asahome.economy.ProjectStatus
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
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

class AsaHomeEconomyUseCasesTest {
    private val catalog = AsaHomeCatalog.default
    private val rules = HomeEconomyRules(catalog)
    private val repo = FakeAsaHomeEconomyRepository()
    private var now = 1_000_000L
    private val clock = { now }
    private val ensureStarter = EnsureStarterHomeUseCase(repo, catalog, clock)
    private val buyHouse = BuyHouseUseCase(repo, rules, clock)
    private val buyFurniture = BuyFurnitureUseCase(repo, rules, clock)
    private val startProject = StartProjectUseCase(repo, rules, clock)
    private val completeProject = CompleteProjectUseCase(repo, catalog, clock)
    private val selectHouse = SelectActiveHouseUseCase(repo, catalog, clock)
    private var opSeq = 0

    private fun uuidOf(n: Int): String = "00000000-0000-4000-8000-" + n.toString().padStart(12, '0')

    private fun op(): String = uuidOf(++opSeq)

    private suspend fun setup(coins: Long = 0L) {
        ensureStarter(USER)
        if (coins > 0) repo.credit(coins, type = "GIFT", source = "NEW_USER")
    }

    @Test
    fun operationIds_mustBeCanonicalUuids() {
        assertTrue(OperationIds.isValid("123e4567-e89b-42d3-a456-426614174000"))
        assertTrue(!OperationIds.isValid("op-1") && !OperationIds.isValid("") && !OperationIds.isValid("123e4567e89b42d3a456426614174000"))
    }

    @Test
    fun starterHome_isGrantedIdempotentlyWithoutTouchingTheLedger() = runTest {
        ensureStarter(USER)
        ensureStarter(USER)
        assertEquals(setOf("starter_room"), repo.owned.keys)
        assertNull(repo.owned.getValue("starter_room").purchaseTransactionId)
        assertEquals("starter_room" to "main", repo.activeHouseId to repo.activeRoomId)
        assertTrue(repo.ledger.isEmpty())
        // The free house is never sold.
        assertEquals(HomePurchaseResult.AlreadyOwned, buyHouse(USER, "starter_room", op()))
    }

    @Test
    fun buyHouse_debitsTheExistingLedgerOnce_andGrantsOwnership() = runTest {
        setup(2_000)
        val opId = op()
        val result = assertIs<HomePurchaseResult.Purchased>(buyHouse(USER, "cozy_studio", opId))
        assertEquals(500L, repo.balance)
        assertEquals(result.record.transactionId, repo.owned.getValue("cozy_studio").purchaseTransactionId)
        val debit = repo.ledger.last()
        assertEquals("PURCHASE", debit.type)
        assertEquals("ASAHOME_HOUSE", debit.sourceType)
        assertEquals("cozy_studio", debit.sourceId)
        assertEquals(-1_500L, debit.amountSigned)
        assertEquals("asahome:purchase:$USER:$opId", debit.idempotencyKey)
        assertEquals(PurchaseResult.Purchased(debit.id, "cozy_studio"), result.toPurchaseResult())

        // Replay of the same operation: original result, no second charge, rules not re-run.
        val decides = repo.decideCalls
        val replay = assertIs<HomePurchaseResult.AlreadyPurchased>(buyHouse(USER, "cozy_studio", opId))
        assertEquals(result.record, replay.record)
        assertEquals(decides, repo.decideCalls)
        assertEquals(500L, repo.balance)
        // Same operationId for a different item is refused.
        assertEquals(HomePurchaseResult.InvalidOperation, buyHouse(USER, "modern_apartment", opId))
        assertEquals(HomePurchaseResult.InvalidOperation, buyFurniture(USER, "chair_wood_pastel", 1, opId))
        // Second purchase with a new operation id: already owned, nothing charged.
        assertEquals(HomePurchaseResult.AlreadyOwned, buyHouse(USER, "cozy_studio", op()))
        assertEquals(500L, repo.balance)
        assertEquals(1, repo.purchaseRows.size)
    }

    @Test
    fun insufficientBalance_isReportedWithoutAnyWrite() = runTest {
        setup(1_000)
        val ledgerSize = repo.ledger.size
        val result = assertIs<HomePurchaseResult.InsufficientFunds>(buyHouse(USER, "cozy_studio", op()))
        assertEquals(1_500L to 1_000L, result.required to result.available)
        assertEquals(500L, result.missing)
        assertEquals(PurchaseResult.InsufficientFunds(1_500, 1_000), result.toPurchaseResult())
        assertEquals(ledgerSize, repo.ledger.size)
        assertTrue(repo.purchaseRows.isEmpty())
        assertEquals(setOf("starter_room"), repo.owned.keys)
        assertEquals(
            HomePurchaseResult.InsufficientFunds(300L * 4, 1_000),
            buyFurniture(USER, "bed_single_pink", 4, op()),
        )
    }

    @Test
    fun invalidInputs_neverReachTheRepository() = runTest {
        setup(100_000)
        assertEquals(HomePurchaseResult.InvalidOperation, buyHouse(USER, "cozy_studio", "not-a-uuid"))
        assertEquals(HomePurchaseResult.InvalidOperation, buyFurniture(USER, "chair_wood_pastel", 0, op()))
        assertEquals(HomePurchaseResult.InvalidOperation, buyFurniture(USER, "chair_wood_pastel", -2, op()))
        assertEquals(0, repo.commitCalls)
        assertEquals(HomePurchaseResult.InvalidItem, buyHouse(USER, "castle", op()))
        assertEquals(HomePurchaseResult.InvalidItem, buyFurniture(USER, "unicorn", 1, op()))
        assertEquals(HomePurchaseResult.InvalidItem, startProject(USER, "nope", op()))
        assertEquals(100_000L, repo.balance)
        assertNull(AsaHomePricing.total(Long.MAX_VALUE / 2, 3))
        assertNull(AsaHomePricing.total(0, 1))
        assertEquals(300L, AsaHomePricing.total(100, 3))
    }

    @Test
    fun buyFurniture_stacksUpToTheCap_andRespectsTierAndUpgradeGates() = runTest {
        setup(10_000)
        assertIs<HomePurchaseResult.Purchased>(buyFurniture(USER, "chair_wood_pastel", 3, op()))
        assertEquals(3L, repo.inventory["chair_wood_pastel"])
        assertEquals(10_000L - 240L, repo.balance)
        assertEquals(HomePurchaseResult.QuantityCapReached(10, 3), buyFurniture(USER, "chair_wood_pastel", 8, op()))
        assertIs<HomePurchaseResult.Purchased>(buyFurniture(USER, "chair_wood_pastel", 7, op()))
        assertEquals(HomePurchaseResult.QuantityCapReached(10, 10), buyFurniture(USER, "chair_wood_pastel", 1, op()))
        assertEquals(PurchaseResult.AlreadyOwned, HomePurchaseResult.QuantityCapReached(10, 10).toPurchaseResult())

        assertEquals(HomePurchaseResult.TierTooLow(1, 0), buyFurniture(USER, "bed_double_cream", 1, op()))
        assertEquals(HomePurchaseResult.NeedsProject(AsaHomeCatalog.UPGRADE_STARTER_BED), buyFurniture(USER, "bed_single_deluxe", 1, op()))
        assertIs<HomePurchaseResult.Purchased>(buyHouse(USER, "cozy_studio", op()))
        assertIs<HomePurchaseResult.Purchased>(buyFurniture(USER, "bed_double_cream", 1, op()))
        assertEquals(PurchaseResult.InvalidItem, HomePurchaseResult.TierTooLow(1, 0).toPurchaseResult())
    }

    @Test
    fun projects_lockedByRealProgression_thenStartAndCompleteAfterBuildTime() = runTest {
        setup(5_000)
        val locked = assertIs<HomePurchaseResult.Locked>(startProject(USER, "wallpaper:starter_room:sakura", op()))
        assertEquals(listOf(UnlockRequirement.QuestCompletions("wake", 2)), locked.unmet.map { it.requirement })
        assertEquals(0L, locked.unmet.single().current)
        assertEquals(HomePurchaseResult.HouseNotOwned, startProject(USER, "balcony:cozy_studio:balcony", op()))

        repo.credit(30, "wake", "2026-11-14")
        repo.credit(30, "wake", "2026-11-15")
        val startOp = op()
        val started = assertIs<HomePurchaseResult.Purchased>(startProject(USER, "wallpaper:starter_room:sakura", startOp))
        assertEquals(HomePurchaseKind.PROJECT, started.record.kind)
        assertEquals(5_060L - 150L, repo.balance)
        val record = repo.projects.single()
        assertEquals(startOp, record.id)
        assertEquals(ProjectStatus.ACTIVE, record.status)
        assertEquals(started.record.transactionId, record.purchaseTransactionId)
        assertEquals("ASAHOME_PROJECT", repo.ledger.last().sourceType)
        assertEquals(HomePurchaseResult.AlreadyOwned, startProject(USER, "wallpaper:starter_room:sakura", op()))

        // Zero build time: completes immediately; second call is idempotent.
        assertEquals(CompleteProjectResult.Completed(startOp, "wallpaper:starter_room:sakura", now), completeProject(USER, startOp))
        assertEquals(CompleteProjectResult.AlreadyCompleted(startOp), completeProject(USER, startOp))
        assertEquals(CompleteProjectResult.NotFound, completeProject(USER, "missing"))
        val unlocks = HomeUnlocks(catalog, repo.loadState(USER).completedProjectIds)
        assertTrue(unlocks.isStyleUnlocked("starter_room", "wall_sakura"))
    }

    @Test
    fun expansionProject_waitsForItsBuildTime_andGrowsTheRoom() = runTest {
        setup(1_000)
        listOf("2026-11-10", "2026-11-12", "2026-11-14").forEach { repo.credit(20, "start_day", it) }
        val id = op()
        assertIs<HomePurchaseResult.Purchased>(startProject(USER, "expand:starter_room:main", id))
        now += 30 * 60_000L
        val notReady = assertIs<CompleteProjectResult.NotReady>(completeProject(USER, id))
        assertEquals(30 * 60_000L, notReady.remainingMillis)
        now += 30 * 60_000L
        assertIs<CompleteProjectResult.Completed>(completeProject(USER, id))
        val grid = HomeUnlocks(catalog, repo.loadState(USER).completedProjectIds).roomGrid(catalog.room("starter_room", "main")!!)
        assertEquals(8 to 8, grid.width to grid.height)
    }

    @Test
    fun upgradeProject_unlocksUpgradedFurnitureInTheShop() = runTest {
        setup(2_000)
        listOf("2026-11-01", "2026-11-02", "2026-11-03").forEach { repo.credit(50, "personal_goal", it) }
        val id = op()
        assertIs<HomePurchaseResult.Purchased>(startProject(USER, AsaHomeCatalog.UPGRADE_STARTER_BED, id))
        assertEquals(HomePurchaseResult.NeedsProject(AsaHomeCatalog.UPGRADE_STARTER_BED), buyFurniture(USER, "bed_single_deluxe", 1, op()))
        now += 30 * 60_000L
        assertIs<CompleteProjectResult.Completed>(completeProject(USER, id))
        assertIs<HomePurchaseResult.Purchased>(buyFurniture(USER, "bed_single_deluxe", 1, op()))
    }

    @Test
    fun prerequisiteProject_mustBeCompletedFirst() = runTest {
        setup(100_000)
        assertIs<HomePurchaseResult.Purchased>(buyHouse(USER, "townhouse", op()))
        // 60 consecutive days of quests satisfy ActiveDays(60) and StreakDays(14).
        var date = kotlinx.datetime.LocalDate(2026, 9, 1)
        repeat(60) {
            repo.credit(20, "start_day", date.toString())
            date = kotlinx.datetime.LocalDate.fromEpochDays(date.toEpochDays() + 1)
        }
        val garden = assertIs<HomePurchaseResult.Locked>(startProject(USER, "extra_room:townhouse:garden", op()))
        assertEquals(listOf(UnlockRequirement.ProjectCompleted(AsaHomeCatalog.EXPAND_TOWNHOUSE_LIVING)), garden.unmet.map { it.requirement })
        val expand = op()
        assertIs<HomePurchaseResult.Purchased>(startProject(USER, AsaHomeCatalog.EXPAND_TOWNHOUSE_LIVING, expand))
        now += 360 * 60_000L
        assertIs<CompleteProjectResult.Completed>(completeProject(USER, expand))
        assertIs<HomePurchaseResult.Purchased>(startProject(USER, "extra_room:townhouse:garden", op()))
    }

    @Test
    fun selectActiveHouse_validatesOwnershipAndRoomLocks() = runTest {
        setup(10_000)
        assertEquals(SelectHouseResult.HouseNotOwned, selectHouse(USER, "cozy_studio"))
        assertEquals(SelectHouseResult.HouseNotOwned, selectHouse(USER, "castle"))
        assertIs<HomePurchaseResult.Purchased>(buyHouse(USER, "cozy_studio", op()))
        assertEquals(SelectHouseResult.Selected("cozy_studio", "studio"), selectHouse(USER, "cozy_studio"))
        assertEquals("cozy_studio" to "studio", repo.activeHouseId to repo.activeRoomId)
        assertEquals(SelectHouseResult.RoomLocked, selectHouse(USER, "cozy_studio", "balcony"))
        assertEquals(SelectHouseResult.UnknownRoom, selectHouse(USER, "cozy_studio", "attic"))
        listOf("2026-11-01", "2026-11-02", "2026-11-03").forEach { repo.credit(30, "wake", it) }
        val id = op()
        assertIs<HomePurchaseResult.Purchased>(startProject(USER, "balcony:cozy_studio:balcony", id))
        now += 120 * 60_000L
        assertIs<CompleteProjectResult.Completed>(completeProject(USER, id))
        assertEquals(SelectHouseResult.Selected("cozy_studio", "balcony"), selectHouse(USER, "cozy_studio", "balcony"))
        assertEquals(SelectHouseResult.Selected("starter_room", "main"), selectHouse(USER, "starter_room"))
    }

    @Test
    fun purchaseHistory_isNewestFirst() = runTest {
        setup(5_000)
        assertIs<HomePurchaseResult.Purchased>(buyFurniture(USER, "plant_monstera", 2, op()))
        now += 1
        assertIs<HomePurchaseResult.Purchased>(buyHouse(USER, "cozy_studio", op()))
        val history = ObserveHomePurchaseHistoryUseCase(repo)(USER).first()
        assertEquals(listOf("cozy_studio", "plant_monstera"), history.map { it.itemId })
        assertEquals(listOf(1_500L, 280L), history.map { it.total })
    }

    @Test
    fun offers_explainWhyAnItemCannotBeBought() = runTest {
        setup(200)
        val state = repo.loadState(USER)
        val furniture = rules.furnitureOffers(state).associateBy { it.item.id }
        assertEquals(OfferStatus.Available, furniture.getValue("chair_wood_pastel").status)
        assertEquals(OfferStatus.TooExpensive(100), furniture.getValue("bed_single_pink").status)
        assertEquals(OfferStatus.Locked(HomePurchaseResult.TierTooLow(1, 0)), furniture.getValue("tv_retro").status)
        val houses = rules.houseOffers(state)
        assertEquals(OfferStatus.Owned, houses.first().status)
        assertEquals(OfferStatus.TooExpensive(1_300), houses[1].status)
        val projects = rules.projectOffers(state, "starter_room").associateBy { it.item.id }
        assertIs<OfferStatus.Locked>(projects.getValue("expand:starter_room:main").status)
    }

    /** Invariants I1 and I7 over a random purchase sequence. */
    @Test
    fun randomPurchases_neverOverdraw_andLedgerMatchesPurchaseRows() = runTest {
        setup(3_000)
        val random = Random(42)
        val houseIds = catalog.houses.map { it.id }
        val furnitureIds = catalog.furniture.map { it.id }
        repeat(300) { i ->
            if (i % 25 == 0) repo.credit(100, "personal_goal", "2026-10-" + (i / 25 + 1).toString().padStart(2, '0'))
            val opId = if (i > 0 && random.nextInt(10) == 0) uuidOf(opSeq) else op()
            when (random.nextInt(3)) {
                0 -> buyHouse(USER, houseIds.random(random), opId)
                else -> buyFurniture(USER, furnitureIds.random(random), random.nextLong(1, 4), opId)
            }
            assertTrue(repo.balance >= 0, "I1 balance never negative")
        }
        val homeDebits = repo.ledger.filter { it.sourceType in AsaHomeLedger.sourceTypes }
        assertEquals(-homeDebits.sumOf { it.amountSigned }, repo.purchaseRows.sumOf { it.total }, "I1 spent == purchase rows")
        assertEquals(homeDebits.map { it.id }.toSet(), repo.purchaseRows.map { it.transactionId }.toSet(), "I7")
        assertEquals(repo.purchaseRows.size, repo.purchaseRows.map { it.operationId }.toSet().size)
        repo.inventory.forEach { (id, qty) -> assertTrue(qty <= catalog.furniture(id)!!.maxOwned) }
    }
}
