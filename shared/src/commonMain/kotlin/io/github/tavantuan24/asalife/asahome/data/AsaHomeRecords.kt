package io.github.tavantuan24.asalife.asahome.data

/**
 * Persistence records for AsaHome (ASAHOME_DATA_SCHEMA v1). These mirror the Room rows with JSON
 * columns decoded. Domain code (catalog content, prices, project rules, grid/collision) lives
 * elsewhere and talks to persistence only through the repository interfaces in this package.
 */
data class GridCell(val x: Int, val y: Int)

data class InteractionSpot(val dx: Int, val dy: Int, val facing: String)

object AsaHomeLayers {
    const val FLOOR = "FLOOR"
    const val WALL = "WALL"
    const val SURFACE = "SURFACE"
    val ALL: Set<String> = setOf(FLOOR, WALL, SURFACE)
}

data class HouseRecord(
    val id: String,
    val name: String,
    val price: Long,
    val tier: Int,
    val enabled: Boolean,
    val assetKey: String,
    val catalogVersion: Int,
)

data class RoomRecord(
    val houseId: String,
    val roomId: String,
    val name: String,
    val gridWidth: Int,
    val gridHeight: Int,
    val blockedTiles: List<GridCell>,
    val doorTiles: List<GridCell>,
    val defaultWallStyleId: String,
    val defaultFloorStyleId: String,
    val unlockedByDefault: Boolean,
    val sortOrder: Int,
)

data class FurnitureRecord(
    val id: String,
    val name: String,
    val category: String,
    val price: Long,
    val footprintW: Int,
    val footprintH: Int,
    val allowedRotationsMask: Int,
    val layer: String,
    val hasSurface: Boolean,
    val walkable: Boolean,
    val interaction: String?,
    val interactionSpots: List<InteractionSpot>,
    val spriteKey: String,
    val minHouseTier: Int,
    val enabled: Boolean,
    val catalogVersion: Int,
) {
    fun allowsRotation(rotation: Int): Boolean =
        rotation in 0..3 && (allowedRotationsMask and (1 shl rotation)) != 0
}

/** Full catalog as produced from the bundled manifest (Agent 02/06). Written by [AsaHomeCatalogRepository.applyCatalog]. */
data class AsaHomeCatalogSnapshot(
    val catalogVersion: Int,
    val houses: List<HouseRecord>,
    val rooms: List<RoomRecord>,
    val furniture: List<FurnitureRecord>,
)

data class OwnedHouseRecord(
    val userId: String,
    val houseId: String,
    val acquiredAt: Long,
    val purchaseTransactionId: String?,
)

data class HomeStateRecord(
    val userId: String,
    val activeHouseId: String,
    val activeRoomId: String,
    val layoutRevision: Long,
    val asaRoomId: String?,
    val asaX: Int?,
    val asaY: Int?,
    val asaFacing: String?,
    val updatedAt: Long,
)

data class FurnitureInventoryRecord(
    val userId: String,
    val furnitureId: String,
    /** Owned copies, placed + stored. */
    val quantity: Long,
    /** Copies currently placed anywhere (derived from `asahome_placements`). */
    val placed: Long,
) {
    val stored: Long get() = (quantity - placed).coerceAtLeast(0L)
}

data class PlacementRecord(
    val id: String,
    val userId: String,
    val houseId: String,
    val roomId: String,
    val furnitureId: String,
    val gridX: Int,
    val gridY: Int,
    val rotation: Int,
    val layer: String,
    val parentPlacementId: String?,
    val placedAt: Long,
    val updatedAt: Long,
)

data class RoomAppearanceRecord(
    val userId: String,
    val houseId: String,
    val roomId: String,
    val wallStyleId: String,
    val floorStyleId: String,
    val updatedAt: Long,
)

enum class HomeProjectStatus { ACTIVE, COMPLETED, CANCELLED }

data class HomeProjectRecord(
    val id: String,
    val userId: String,
    val houseId: String,
    val projectDefId: String,
    val status: HomeProjectStatus,
    val startedAt: Long,
    val completedAt: Long?,
    val purchaseTransactionId: String?,
)

/** `asahome_purchases.kind`; [sourceType] is the matching `wallet_transactions.sourceType`. */
enum class HomePurchaseKind(val sourceType: String) {
    HOUSE("ASAHOME_HOUSE"),
    FURNITURE("ASAHOME_FURNITURE"),
    PROJECT("ASAHOME_PROJECT"),
    APPEARANCE("ASAHOME_APPEARANCE"),
    ;

    companion object {
        fun fromSourceType(sourceType: String): HomePurchaseKind? = entries.firstOrNull { it.sourceType == sourceType }
    }
}

data class HomePurchaseRecord(
    val operationId: String,
    val userId: String,
    val kind: HomePurchaseKind,
    val itemId: String,
    val quantity: Long,
    val unitPrice: Long,
    val transactionId: String,
    val createdAt: Long,
)

/** Consistent read of everything the renderer needs for `scene.load` (one read transaction). */
data class HomeSceneRecord(
    val state: HomeStateRecord,
    val rooms: List<RoomRecord>,
    val appearances: List<RoomAppearanceRecord>,
    val placements: List<PlacementRecord>,
    val furniture: List<FurnitureRecord>,
    val inventory: List<FurnitureInventoryRecord>,
)
