package io.github.tavantuan24.asalife.asahome.economy

import io.github.tavantuan24.asalife.asahome.catalog.AsaHomeCatalog
import io.github.tavantuan24.asalife.asahome.catalog.toSnapshot
import io.github.tavantuan24.asalife.asahome.data.AsaHomeSeeder
import io.github.tavantuan24.asalife.asahome.data.LayoutChange
import io.github.tavantuan24.asalife.asahome.data.LayoutRejectReason
import io.github.tavantuan24.asalife.asahome.data.SeedResult
import io.github.tavantuan24.asalife.asahome.data.room.RoomAsaHomeCatalogRepository
import io.github.tavantuan24.asalife.asahome.data.room.RoomAsaHomeIntegrityChecker
import io.github.tavantuan24.asalife.asahome.data.room.RoomFurnitureRepository
import io.github.tavantuan24.asalife.asahome.data.room.RoomHomePurchaseRepository
import io.github.tavantuan24.asalife.asahome.data.room.RoomHomeRepository
import io.github.tavantuan24.asalife.asahome.projects.ExpansionRoomGeometry
import io.github.tavantuan24.asalife.asahome.data.HomeGrid
import io.github.tavantuan24.asalife.asahome.projects.UnlockRequirement
import io.github.tavantuan24.asalife.data.local.FileDatabaseFixture
import io.github.tavantuan24.asalife.data.local.entity.WalletTransactionEntity
import io.github.tavantuan24.asalife.data.repository.RoomWalletRepository
import io.github.tavantuan24.asalife.data.repository.claim
import io.github.tavantuan24.asalife.data.repository.seededDatabase
import io.github.tavantuan24.asalife.domain.model.CompleteQuestResult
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

/**
 * End-to-end on a real Room v16 file database: Agent 07's repositories + seeder, the existing wallet
 * and quest flow, and the economy use cases with the bundled catalog.
 */
@OptIn(ExperimentalUuidApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class AsaHomeEconomyRoomIntegrationTest {
    private val fixture = FileDatabaseFixture()
    private val day = 24 * 60 * 60_000L

    @After
    fun tearDown() = fixture.close()

    private fun op() = Uuid.random().toString()

    @Test
    fun bundledCatalog_seedsAndDrivesRealPurchasesProjectsAndRoomUnlocks() = runBlocking<Unit> {
        val (db, userId) = fixture.seededDatabase()
        val catalog = AsaHomeCatalog.default
        val home = RoomHomeRepository(db, fixture.time)
        val furniture = RoomFurnitureRepository(db, fixture.time)
        val purchases = RoomHomePurchaseRepository(db, fixture.time)
        val wallet = RoomWalletRepository(db)
        val loader = HomeEconomyStateLoader(home, furniture, purchases, wallet)
        val rules = HomeEconomyRules(catalog)
        val buyHouse = BuyHouseUseCase(loader, purchases, rules)
        val buyFurniture = BuyFurnitureUseCase(loader, purchases, rules)
        val startProject = StartProjectUseCase(loader, purchases, rules)
        val completeProject = CompleteProjectUseCase(home, catalog) { fixture.epochMillis }
        val selectHouse = SelectActiveHouseUseCase(home, catalog)

        // Seed: the persistence seeder accepts the economy catalog snapshot and grants the Starter Room.
        val seeded = AsaHomeSeeder(RoomAsaHomeCatalogRepository(db), home, furniture)
            .seed(userId, catalog.toSnapshot(), starterHouseId = AsaHomeCatalog.STARTER_ROOM)
        val ready = assertIs<SeedResult.Ready>(seeded, seeded.toString())
        assertEquals("starter_room" to "starter_main", ready.state.activeHouseId to ready.state.activeRoomId)
        assertTrue(EnsureStarterHomeUseCase(home, catalog)(userId) != null)
        assertEquals(50L, db.walletDao().balance(userId)) // existing new-user gift, no AsaHome row

        // Real quest claim (existing flow) counts toward progression.
        assertIs<CompleteQuestResult.Awarded>(fixture.claim(db, userId, "wake"))
        val locked = assertIs<HomePurchaseResult.Locked>(startProject(userId, "wallpaper:starter_room:stripe_mint", op()))
        assertEquals(UnlockRequirement.QuestCompletions("wake", 2), locked.unmet.single().requirement)
        assertEquals(1L, locked.unmet.single().current)

        // Not enough coins: nothing written.
        val before = db.walletDao().history(userId).size
        assertEquals(HomePurchaseResult.InsufficientFunds(AsaHomePrices.COZY_STUDIO, 80), buyHouse(userId, "cozy_studio", op()))
        assertEquals(before, db.walletDao().history(userId).size)

        db.walletDao().insert(
            WalletTransactionEntity(
                id = Uuid.random().toString(), userId = userId, type = "GIFT", amountSigned = 5_000,
                sourceType = "TEST", sourceId = "integration", createdAt = 1L, idempotencyKey = "test:${Uuid.random()}",
            ),
        )
        val houseOp = op()
        val bought = assertIs<HomePurchaseResult.Purchased>(buyHouse(userId, "cozy_studio", houseOp))
        assertEquals(HomePurchaseResult.AlreadyPurchased(bought.transactionId, "cozy_studio"), buyHouse(userId, "cozy_studio", houseOp))
        assertEquals(5_080L - AsaHomePrices.COZY_STUDIO, db.walletDao().balance(userId))
        assertIs<HomePurchaseResult.Purchased>(buyFurniture(userId, "bed_double_lavender", 1, op())) // tier 1 now owned
        assertIs<HomePurchaseResult.Purchased>(buyFurniture(userId, "chair_desk_lavender", 3, op()))
        assertEquals(HomePurchaseResult.NeedsProject(AsaHomeCatalog.UPGRADE_STARTER_BED), buyFurniture(userId, "bed_bunk_sky", 1, op()))

        // Two more consecutive days of real quests: wake x3, streak 3.
        repeat(2) {
            fixture.epochMillis += day
            assertIs<CompleteQuestResult.Awarded>(fixture.claim(db, userId, "wake"))
        }
        val wallpaper = op()
        assertIs<HomePurchaseResult.Purchased>(startProject(userId, "wallpaper:starter_room:stripe_mint", wallpaper))
        assertIs<CompleteProjectResult.Completed>(completeProject(userId, wallpaper))

        // Balcony: StreakDays(3) met; persisted project id must be what RoomHomeRepository recognises.
        assertEquals(SelectHouseResult.RoomLocked, selectHouse(userId, "cozy_studio", "studio_balcony"))
        val balcony = op()
        assertIs<HomePurchaseResult.Purchased>(startProject(userId, "unlock_room:studio_balcony", balcony))
        assertIs<CompleteProjectResult.NotReady>(completeProject(userId, balcony))
        fixture.epochMillis += 120 * 60_000L
        assertIs<CompleteProjectResult.Completed>(completeProject(userId, balcony))
        assertTrue(home.isRoomUnlocked(userId, "cozy_studio", "studio_balcony"))
        val selected = assertIs<SelectHouseResult.Selected>(selectHouse(userId, "cozy_studio", "studio_balcony"))
        assertEquals("studio_balcony", selected.state.activeRoomId)

        // Layout write path: authoritative HomeGrid + economy geometry so completed expansions count.
        val geometry = ExpansionRoomGeometry(catalog)
        val placed = furniture.applyLayout(
            userId,
            LayoutChange.Place(op(), selected.state.layoutRevision, "chair_desk_lavender", "studio_balcony", 2, 1, 0),
            HomeGrid,
            geometry,
        )
        assertTrue(placed.accepted, placed.toString())
        val clash = furniture.applyLayout(
            userId,
            LayoutChange.Place(op(), placed.revision, "chair_desk_lavender", "studio_balcony", 2, 1, 0),
            HomeGrid,
            geometry,
        )
        assertEquals(LayoutRejectReason.COLLISION, clash.rejection?.reason)

        // Expansion: starter_main is 6x6 until "expand_room:starter_main" (ActiveDays(3), met by now) completes.
        val back = assertIs<SelectHouseResult.Selected>(selectHouse(userId, "starter_room", "starter_main"))
        val outside = furniture.applyLayout(
            userId,
            LayoutChange.Place(op(), back.state.layoutRevision, "chair_desk_lavender", "starter_main", 7, 7, 0),
            HomeGrid,
            geometry,
        )
        assertEquals(LayoutRejectReason.OUT_OF_BOUNDS, outside.rejection?.reason)
        assertEquals(6 to 6, home.loadScene(userId, geometry)!!.rooms.single { it.roomId == "starter_main" }.let { it.gridWidth to it.gridHeight })
        val expand = op()
        assertIs<HomePurchaseResult.Purchased>(startProject(userId, "expand_room:starter_main", expand))
        fixture.epochMillis += 60 * 60_000L
        assertIs<CompleteProjectResult.Completed>(completeProject(userId, expand))
        val scene = home.loadScene(userId, geometry)!!
        assertEquals(8 to 8, scene.rooms.single { it.roomId == "starter_main" }.let { it.gridWidth to it.gridHeight })
        assertEquals(6 to 6, home.loadScene(userId)!!.rooms.single { it.roomId == "starter_main" }.let { it.gridWidth to it.gridHeight })
        val inExpanded = furniture.applyLayout(
            userId,
            LayoutChange.Place(op(), scene.state.layoutRevision, "chair_desk_lavender", "starter_main", 7, 7, 0),
            HomeGrid,
            geometry,
        )
        assertTrue(inExpanded.accepted, inExpanded.toString())
        // Without the provider the same tile is still out of bounds (base geometry).
        val baseOnly = furniture.applyLayout(
            userId,
            LayoutChange.Place(op(), inExpanded.revision, "chair_desk_lavender", "starter_main", 6, 7, 0),
            HomeGrid,
        )
        assertEquals(LayoutRejectReason.OUT_OF_BOUNDS, baseOnly.rejection?.reason)

        // Ledger invariants: every AsaHome debit has an audit row and the totals match (I1/I7).
        val history = purchases.purchases(userId)
        // Same-millisecond purchases are ordered by operationId in persistence, so compare as a set.
        assertEquals(
            setOf(
                "cozy_studio", "bed_double_lavender", "chair_desk_lavender", "wallpaper:starter_room:stripe_mint",
                "unlock_room:studio_balcony", "expand_room:starter_main",
            ),
            history.map { it.itemId }.toSet(),
        )
        assertEquals(6, history.size)
        val debits = db.walletDao().history(userId).filter { it.sourceType in AsaHomeLedger.sourceTypes }
        assertEquals(history.sumOf { it.unitPrice * it.quantity }, -debits.sumOf { it.amountSigned })
        assertEquals(emptyList(), RoomAsaHomeIntegrityChecker(db).check(userId, AsaHomeCatalog.STARTER_ROOM, HomeGrid, geometry))
        // Base geometry alone would flag the chair placed in the expanded strip: the provider is required.
        assertTrue(RoomAsaHomeIntegrityChecker(db).check(userId, AsaHomeCatalog.STARTER_ROOM, HomeGrid).isNotEmpty())
    }
}
