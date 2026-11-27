package io.github.tavantuan24.asalife.asahome

import io.github.tavantuan24.asalife.asahome.bridge.AsaHomeHostSession
import io.github.tavantuan24.asalife.asahome.bridge.AsaHomeOutfit
import io.github.tavantuan24.asalife.asahome.catalog.AsaHomeCatalog
import io.github.tavantuan24.asalife.asahome.catalog.HomeCatalog
import io.github.tavantuan24.asalife.asahome.catalog.StyleSurface
import io.github.tavantuan24.asalife.asahome.catalog.toSnapshot
import io.github.tavantuan24.asalife.asahome.data.AsaHomeCatalogRepository
import io.github.tavantuan24.asalife.asahome.data.AsaHomeIntegrityChecker
import io.github.tavantuan24.asalife.asahome.data.AsaHomeSeeder
import io.github.tavantuan24.asalife.asahome.data.FurnitureRepository
import io.github.tavantuan24.asalife.asahome.data.HomeGrid
import io.github.tavantuan24.asalife.asahome.data.HomeProjectStatus
import io.github.tavantuan24.asalife.asahome.data.HomePurchaseRepository
import io.github.tavantuan24.asalife.asahome.data.HomeRepository
import io.github.tavantuan24.asalife.asahome.data.IntegrityViolation
import io.github.tavantuan24.asalife.asahome.data.RoomGeometryProvider
import io.github.tavantuan24.asalife.asahome.data.SeedResult
import io.github.tavantuan24.asalife.asahome.data.room.RoomAsaHomeCatalogRepository
import io.github.tavantuan24.asalife.asahome.data.room.RoomAsaHomeIntegrityChecker
import io.github.tavantuan24.asalife.asahome.data.room.RoomFurnitureRepository
import io.github.tavantuan24.asalife.asahome.data.room.RoomHomePurchaseRepository
import io.github.tavantuan24.asalife.asahome.data.room.RoomHomeRepository
import io.github.tavantuan24.asalife.asahome.economy.AsaHomeDailyRewards
import io.github.tavantuan24.asalife.asahome.economy.AsaHomeDebugCoinGrant
import io.github.tavantuan24.asalife.asahome.economy.BuyFurnitureUseCase
import io.github.tavantuan24.asalife.asahome.economy.BuyHouseUseCase
import io.github.tavantuan24.asalife.asahome.economy.CompleteProjectUseCase
import io.github.tavantuan24.asalife.asahome.economy.HomeEconomyRules
import io.github.tavantuan24.asalife.asahome.economy.HomeEconomyStateLoader
import io.github.tavantuan24.asalife.asahome.economy.SelectActiveHouseUseCase
import io.github.tavantuan24.asalife.asahome.economy.SelectHouseResult
import io.github.tavantuan24.asalife.asahome.economy.StartProjectUseCase
import io.github.tavantuan24.asalife.asahome.projects.ExpansionRoomGeometry
import io.github.tavantuan24.asalife.asahome.projects.HomeUnlocks
import io.github.tavantuan24.asalife.data.local.AsaLifeDatabase
import io.github.tavantuan24.asalife.domain.repository.WalletRepository
import io.github.tavantuan24.asalife.domain.time.TimeEnvironment
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * AsaHome dependency bundle (Wave 3 integration). Built once per app container on the shared Room
 * database and the existing wallet (one currency, ADR-002). The same [geometry] (completed expansion
 * projects, ADR-013) is used by `loadScene`, `applyLayoutRequest` and the integrity checker.
 */
class AsaHomeFeature(
    val catalogRepository: AsaHomeCatalogRepository,
    val home: HomeRepository,
    val furniture: FurnitureRepository,
    val purchases: HomePurchaseRepository,
    val integrity: AsaHomeIntegrityChecker,
    private val wallet: WalletRepository,
    val userId: suspend () -> String,
    val catalog: HomeCatalog = AsaHomeCatalog.default,
    /** ADR-016 starter furnishing on seed; off only in tests that need an empty Starter Room. */
    private val starterFurniture: Boolean = true,
    /** Debug-only "+coins" cheat. Null in tests that construct the feature without a database. */
    private val debugCoinGrant: AsaHomeDebugCoinGrant? = null,
    /** Daily gift / tasks / achievements. Null only when a test builds the feature without a database. */
    val dailyRewards: AsaHomeDailyRewards? = null,
    /** Wave 1 single time source for the engine (null in tests without a clock). */
    val clock: (() -> io.github.tavantuan24.asalife.domain.time.TimeSnapshot)? = null,
) {
    val geometry: RoomGeometryProvider = ExpansionRoomGeometry(catalog)
    val rules = HomeEconomyRules(catalog)
    val stateLoader = HomeEconomyStateLoader(home, furniture, purchases, wallet)
    val buyHouse = BuyHouseUseCase(stateLoader, purchases, rules)
    val buyFurniture = BuyFurnitureUseCase(stateLoader, purchases, rules)
    val startProject = StartProjectUseCase(stateLoader, purchases, rules)
    val completeProject = CompleteProjectUseCase(home, catalog)
    val selectHouse = SelectActiveHouseUseCase(home, catalog)
    val applyStyle = ApplyRoomStyleUseCase(home, catalog)
    private val seeder = AsaHomeSeeder(catalogRepository, home, furniture)
    private val seedLock = Mutex()
    private var seeded: SeedResult.Ready? = null
    val starterFurnishing = StarterFurnishing(home, furniture, geometry)
    val defaultHouseFurnishing = DefaultHouseFurnishing(home, furniture, geometry)

    /** Applies the bundled catalog and grants the Starter Room (idempotent; retried after a failure). */
    suspend fun ensureReady(): SeedResult = seedLock.withLock {
        val result = seeded ?: seeder.seed(userId(), catalog.toSnapshot(), starterHouseId = AsaHomeCatalog.STARTER_ROOM).also {
            if (it is SeedResult.Ready) seeded = it
        }
        // Idempotent: re-run after a later house purchase so paid houses are never left empty.
        if (result is SeedResult.Ready && starterFurniture) {
            furnishStarter()
            furnishOwnedHouses()
        }
        result
    }

    private suspend fun furnishStarter() {
        try {
            starterFurnishing.furnish(userId())
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // Starter items are a convenience; a failure must not block AsaHome.
        }
    }

    private suspend fun furnishOwnedHouses() {
        try {
            defaultHouseFurnishing.furnishOwned(userId())
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // Default house furniture is a convenience; a failure must not block AsaHome.
        }
    }

    /** Wave 3: read-only summary for the widget and invites (main process; never writes, never starts the engine). */
    suspend fun glance(): io.github.tavantuan24.asalife.asahome.life.LifeGlance? =
        dailyRewards?.life?.glance(userId())

    /** Wave 3: read-only coin balance for the widget. */
    suspend fun coinBalance(): Long? = runCatching { wallet.observeBalance(userId()).first() }.getOrNull()

    suspend fun integrityCheck(): List<IntegrityViolation> =
        integrity.check(userId(), AsaHomeCatalog.STARTER_ROOM, HomeGrid, geometry)

    fun hostSession(
        reducedMotion: suspend () -> Boolean = { false },
        outfit: suspend () -> String = { AsaHomeOutfit.DEFAULT },
        scheduleSlot: suspend () -> String = { "" },
        scheduleMinutesLeft: suspend () -> Int? = { null },
        clockHour: suspend () -> Int? = { null },
        appDebug: suspend () -> Boolean = { false },
        soundEnabled: suspend () -> Boolean = { true },
        takePendingFurnitureId: () -> String? = { null },
        onUiAction: (String, String?) -> Unit = { _, _ -> },
        photoExport: suspend (String, String) -> String? = { _, _ -> "unsupported" },
        onInvites: (Boolean) -> Unit = {},
        onLifeChanged: () -> Unit = {},
        notifyAllowed: () -> Boolean = { true },
        log: (String) -> Unit = {},
    ) = AsaHomeHostSession(
        userId = userId,
        home = home,
        furniture = furniture,
        geometry = geometry,
        prepare = { ensureReady() },
        coins = { wallet.observeBalance(userId()).first() },
        reducedMotion = reducedMotion,
        outfit = outfit,
        scheduleSlot = scheduleSlot,
        scheduleMinutesLeft = scheduleMinutesLeft,
        clockHour = clockHour,
        appDebug = appDebug,
        soundEnabled = soundEnabled,
        takePendingFurnitureId = takePendingFurnitureId,
        onUiAction = onUiAction,
        photoExport = photoExport,
        onInvites = onInvites,
        onLifeChanged = onLifeChanged,
        notifyAllowed = notifyAllowed,
        grantDebugCoins = { debugCoinGrant?.grant(userId()) },
        selectRoom = { roomId ->
            val state = home.state(userId())
            state != null && selectHouse(userId(), state.activeHouseId, roomId) is SelectHouseResult.Selected
        },
        applyRoomStyle = { styleId ->
            val state = home.state(userId())
            val room = state?.activeRoomId
            state != null && room != null && applyStyle(userId(), state.activeHouseId, room, styleId) is ApplyStyleResult.Applied
        },
        buyFurniture = { furnitureId, quantity, operationId ->
            buyFurniture(userId(), furnitureId, quantity, operationId)
        },
        shopCatalog = { AsaHomeHostSession.shopPayload(rules.furnitureOffers(stateLoader.load(userId())), furniture.inventory(userId())) },
        catalog = catalog,
        dailyRewards = dailyRewards,
        now = clock,
        log = log,
    )

    companion object {
        fun room(
            database: AsaLifeDatabase,
            time: TimeEnvironment,
            wallet: WalletRepository,
            starterFurniture: Boolean = true,
            /** Wave 2 life state file (main process). Null keeps the pre-wave-2 behaviour (tests). */
            lifeStore: io.github.tavantuan24.asalife.asahome.life.AsaHomeLifeStore? = null,
            userId: suspend () -> String,
        ): AsaHomeFeature {
            val catalogRepository = RoomAsaHomeCatalogRepository(database)
            val home = RoomHomeRepository(database, time)
            val furniture = RoomFurnitureRepository(database, time)
            val rewards = AsaHomeDailyRewards(database, time, home, furniture)
            if (lifeStore != null) {
                rewards.life = io.github.tavantuan24.asalife.asahome.life.AsaHomeLife(
                    store = lifeStore,
                    time = time,
                    grant = { uid, key, amount, source -> rewards.grantOnce(uid, key, amount, source) },
                    granted = { key -> rewards.isGranted(key) },
                    bondLevel = { uid, care -> rewards.bondLevelWith(uid, care) },
                    bondPoints = { uid, care -> rewards.bondPointsWith(uid, care) },
                    // review round I G5: the weekly set piece goes into the inventory (once per week)
                    grantFurniture = { uid, grantId, fid -> furniture.grantFree(uid, grantId, mapOf(fid to 1L)) },
                )
            }
            return AsaHomeFeature(
                catalogRepository = catalogRepository,
                home = home,
                furniture = furniture,
                purchases = RoomHomePurchaseRepository(database, time),
                integrity = RoomAsaHomeIntegrityChecker(database),
                wallet = wallet,
                userId = userId,
                starterFurniture = starterFurniture,
                debugCoinGrant = AsaHomeDebugCoinGrant(database) {
                    time.snapshot().instant.toEpochMilliseconds()
                },
                dailyRewards = rewards,
                clock = { time.snapshot() },
            )
        }
    }
}

sealed interface ApplyStyleResult {
    data object Applied : ApplyStyleResult
    data object HouseNotOwned : ApplyStyleResult
    data object UnknownRoom : ApplyStyleResult
    data object UnknownStyle : ApplyStyleResult
    data object StyleLocked : ApplyStyleResult
    data object Rejected : ApplyStyleResult
}

/**
 * Applies an unlocked wall/floor style to one room (free: styles are unlocked by projects, never sold
 * separately in the MVP). Keeps the other surface as it is.
 */
class ApplyRoomStyleUseCase(
    private val home: HomeRepository,
    private val catalog: HomeCatalog = AsaHomeCatalog.default,
) {
    suspend operator fun invoke(userId: String, houseId: String, roomId: String, styleId: String): ApplyStyleResult {
        if (home.ownedHouses(userId).none { it.houseId == houseId }) return ApplyStyleResult.HouseNotOwned
        val room = catalog.room(houseId, roomId) ?: return ApplyStyleResult.UnknownRoom
        val style = catalog.style(styleId) ?: return ApplyStyleResult.UnknownStyle
        val completed = home.projects(userId).filter { it.status == HomeProjectStatus.COMPLETED }.map { it.projectDefId }.toSet()
        if (!HomeUnlocks(catalog, completed).isStyleUnlocked(houseId, styleId)) return ApplyStyleResult.StyleLocked
        val current = home.appearances(userId, houseId).firstOrNull { it.roomId == roomId }
        val wall = if (style.surface == StyleSurface.WALL) styleId else current?.wallStyleId ?: room.defaultWallStyleId
        val floor = if (style.surface == StyleSurface.FLOOR) styleId else current?.floorStyleId ?: room.defaultFloorStyleId
        return if (home.setRoomAppearance(userId, houseId, roomId, wall, floor)) ApplyStyleResult.Applied else ApplyStyleResult.Rejected
    }
}
