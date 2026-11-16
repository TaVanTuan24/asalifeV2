package io.github.tavantuan24.asalife.asahome.data

import io.github.tavantuan24.asalife.domain.model.PurchaseResult
import kotlinx.coroutines.flow.Flow

/** Catalog store; the seeder writes it, everyone else reads. */
interface AsaHomeCatalogRepository {
    suspend fun catalogVersion(): Int

    suspend fun houses(): List<HouseRecord>

    fun observeHouses(): Flow<List<HouseRecord>>

    suspend fun rooms(houseId: String): List<RoomRecord>

    suspend fun furniture(): List<FurnitureRecord>

    fun observeFurniture(): Flow<List<FurnitureRecord>>

    /**
     * Upserts [snapshot] in one transaction when `snapshot.catalogVersion` is newer than the stored
     * version. Houses/furniture missing from the snapshot become `enabled = false` (never deleted,
     * so ownership and placements stay valid). Prices of owned items never affect ownership.
     */
    suspend fun applyCatalog(snapshot: AsaHomeCatalogSnapshot): CatalogApplyResult
}

sealed interface CatalogApplyResult {
    data class Applied(val fromVersion: Int, val toVersion: Int) : CatalogApplyResult
    data class UpToDate(val storedVersion: Int) : CatalogApplyResult
    data class Invalid(val problems: List<String>) : CatalogApplyResult
}

/** Houses, active house/room, Asa position, appearance and projects. */
interface HomeRepository {
    /**
     * I5: grants [starterHouseId] (no wallet row) and creates the state row if missing. Idempotent and
     * safe to call on every AsaHome open. Returns `null` when the house is not in the catalog or the
     * profile does not exist.
     */
    suspend fun ensureStarterHome(userId: String, starterHouseId: String): HomeStateRecord?

    suspend fun state(userId: String): HomeStateRecord?

    fun observeState(userId: String): Flow<HomeStateRecord?>

    suspend fun ownedHouses(userId: String): List<OwnedHouseRecord>

    fun observeOwnedHouses(userId: String): Flow<List<OwnedHouseRecord>>

    /**
     * Snapshot for `scene.load` of the active house, read in one transaction. Rooms are the
     * effective geometry from [geometry] (expansion projects, ADR-013).
     */
    suspend fun loadScene(userId: String, geometry: RoomGeometryProvider = RoomGeometryProvider.Base): HomeSceneRecord?

    /** Switch house/room (must be owned; room must exist and be unlocked). Bumps `layoutRevision`. */
    suspend fun setActive(userId: String, houseId: String, roomId: String? = null): HomeStateRecord?

    /** Non-critical (`event.asa_state`); never bumps the revision. */
    suspend fun saveAsaPosition(userId: String, roomId: String?, x: Int?, y: Int?, facing: String?): Boolean

    suspend fun appearances(userId: String, houseId: String): List<RoomAppearanceRecord>

    /** Style ownership/eligibility is a domain rule; this only checks house ownership and the room. */
    suspend fun setRoomAppearance(
        userId: String,
        houseId: String,
        roomId: String,
        wallStyleId: String,
        floorStyleId: String,
    ): Boolean

    suspend fun projects(userId: String): List<HomeProjectRecord>

    fun observeProjects(userId: String): Flow<List<HomeProjectRecord>>

    /** ACTIVE → COMPLETED. Returns false if it is not ACTIVE. */
    suspend fun completeProject(userId: String, projectId: String): Boolean

    /**
     * True when the room is `unlockedByDefault` or the user has a COMPLETED project with
     * `projectDefId == "unlock_room:<roomId>"` for that house (ASAHOME_DATA_SCHEMA §2.2).
     */
    suspend fun isRoomUnlocked(userId: String, houseId: String, roomId: String): Boolean
}

/** Furniture inventory and placements. */
interface FurnitureRepository {
    suspend fun inventory(userId: String): List<FurnitureInventoryRecord>

    fun observeInventory(userId: String): Flow<List<FurnitureInventoryRecord>>

    suspend fun placements(userId: String, houseId: String): List<PlacementRecord>

    fun observePlacements(userId: String, houseId: String): Flow<List<PlacementRecord>>

    /**
     * Validates and writes one layout change in a single BEGIN IMMEDIATE transaction
     * (ASAHOME_API_CONTRACT §6). Persistence-side checks: canonical `operationId`, replay,
     * `baseRevision`, catalog/room/ownership/unlock, inventory quantity, rotation mask, SURFACE
     * parent; geometry is delegated to [checker] against the effective room from [geometry]
     * (ADR-013). On success `layoutRevision += 1` (I6).
     */
    suspend fun applyLayout(
        userId: String,
        change: LayoutChange,
        checker: LayoutRuleChecker,
        geometry: RoomGeometryProvider = RoomGeometryProvider.Base,
    ): LayoutResult

    /** Contract §6 entry point for bridge `request.place|move|remove`: [applyLayout] with the authoritative [HomeGrid]. */
    suspend fun applyLayoutRequest(
        userId: String,
        change: LayoutChange,
        geometry: RoomGeometryProvider = RoomGeometryProvider.Base,
    ): LayoutResult = applyLayout(userId, change, HomeGrid, geometry)

    /**
     * Corruption guard for `HomeLayoutLoader`: removes the given placements (their copies go back
     * to inventory; inventory quantities are not touched) and bumps the revision once.
     * Returns the ids actually removed.
     */
    suspend fun returnToInventory(userId: String, placementIds: List<String>): List<String>

    /**
     * Free grant (starter furniture, gifts) with no wallet row. Idempotent per [grantId]:
     * returns false and changes nothing if the grant was already applied.
     */
    suspend fun grantFree(userId: String, grantId: String, items: Map<String, Long>, maxStack: Long = DEFAULT_MAX_STACK): Boolean

    companion object {
        const val DEFAULT_MAX_STACK: Long = 10L
    }
}

/**
 * The atomic AsaHome purchase primitive (ADR-002): one `wallet_transactions` debit, the grant and
 * the `asahome_purchases` audit row in one BEGIN IMMEDIATE transaction, idempotent on
 * `asahome:purchase:<userId>:<operationId>`. Never a second currency.
 */
interface HomePurchaseRepository {
    suspend fun purchase(request: HomePurchaseRequest): PurchaseResult

    suspend fun purchases(userId: String): List<HomePurchaseRecord>

    fun observePurchases(userId: String): Flow<List<HomePurchaseRecord>>

    /** APPEARANCE item ids bought by the user. */
    suspend fun ownedAppearanceIds(userId: String): Set<String>

    companion object {
        fun idempotencyKey(userId: String, operationId: String): String = "asahome:purchase:$userId:$operationId"
    }
}

/**
 * - HOUSE / FURNITURE: price comes from the catalog row. [unitPrice], when given, must equal it
 *   (stale-price guard, otherwise `InvalidItem`).
 * - PROJECT / APPEARANCE: [unitPrice] is required (> 0) and comes from the domain rules (Agent 06);
 *   [targetHouseId] is required and must be owned. PROJECT `itemId` = `projectDefId`; the project
 *   row id is the `operationId`.
 *
 * Result mapping (existing `PurchaseResult`): bad/unknown/disabled/gated item or bad price →
 * `InvalidItem`; house/appearance/project already owned or furniture stack cap reached →
 * `AlreadyOwned`; replay of the same operation → `AlreadyPurchased`; replay with different
 * contents, non-canonical id, wrong user → `InvalidOperation`.
 */
data class HomePurchaseRequest(
    val userId: String,
    val operationId: String,
    val kind: HomePurchaseKind,
    val itemId: String,
    val quantity: Long = 1L,
    val unitPrice: Long? = null,
    val targetHouseId: String? = null,
    val maxStack: Long = FurnitureRepository.DEFAULT_MAX_STACK,
)

/** Invariant audit (ASAHOME_DATA_SCHEMA §3), used by tests and Agent 08. */
interface AsaHomeIntegrityChecker {
    /**
     * Checks I1, I2, I4, I5 (when [starterHouseId] is given), I7 and referential sanity. I3 (with the
     * ADR-009 layering and ADR-010 wall rules) is re-checked per placement through [layoutChecker],
     * by default the authoritative [HomeGrid]; pass `null` to skip geometry.
     */
    suspend fun check(
        userId: String,
        starterHouseId: String? = null,
        layoutChecker: LayoutRuleChecker? = HomeGrid,
        geometry: RoomGeometryProvider = RoomGeometryProvider.Base,
    ): List<IntegrityViolation>
}

data class IntegrityViolation(val invariant: String, val detail: String)
