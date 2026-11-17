package io.github.tavantuan24.asalife.asahome.catalog

/**
 * AsaHome catalog definitions (content, not user data).
 *
 * Field names and units follow `docs/asahome/ASAHOME_DATA_SCHEMA.md` §2.1 and the bridge
 * `FurnitureDef`/`RoomDef` in `ASAHOME_API_CONTRACT.md` §3 so the Room seeder (persistence)
 * and the renderer can map them 1:1. Prices are coins of the existing wallet ledger.
 */

/** Tile coordinate; origin is the top corner of the room diamond (contract §3 `GridPos`). */
data class GridPos(val x: Int, val y: Int)

/** Footprint in tiles at rotation 0 (contract §3 `Footprint`). */
data class Footprint(val w: Int, val h: Int) {
    init {
        require(w > 0 && h > 0) { "Footprint must be positive: ${w}x$h" }
    }

    /** Rotation 1 and 3 swap width and height. */
    fun rotated(rotation: Int): Footprint = if (rotation % 2 == 1) Footprint(h, w) else this
}

enum class Facing {
    N, E, S, W;

    /** Quarter turns clockwise, same direction as [Rotation]. */
    fun rotate(rotation: Int): Facing = entries[(ordinal + Rotation.normalize(rotation)) % 4]
}

object Rotation {
    const val COUNT = 4
    const val MASK_FIXED = 0b0001
    const val MASK_MIRROR = 0b0011
    const val MASK_ALL = 0b1111

    fun isValid(rotation: Int): Boolean = rotation in 0 until COUNT

    fun normalize(rotation: Int): Int = ((rotation % COUNT) + COUNT) % COUNT

    fun isAllowed(mask: Int, rotation: Int): Boolean = isValid(rotation) && (mask shr rotation) and 1 == 1

    fun allowed(mask: Int): List<Int> = (0 until COUNT).filter { isAllowed(mask, it) }
}

enum class FurnitureCategory { BED, SEATING, TABLE, STORAGE, DECOR, LIGHT, PLANT, RUG, WALL, ELECTRONICS }

/** Contract §3: `"FLOOR" | "WALL" | "SURFACE"`. */
enum class PlacementLayer { FLOOR, WALL, SURFACE }

/** Contract §3 `interaction`. MVP renderer interactions are SLEEP, SIT and READ. */
enum class InteractionKind { SLEEP, SIT, READ }

/** Where Asa stands to use an item, relative to the footprint box at rotation 0. */
data class InteractionSpot(val dx: Int, val dy: Int, val facing: Facing)

data class FurnitureDef(
    val id: String,
    val name: String,
    val category: FurnitureCategory,
    val price: Long,
    val footprint: Footprint,
    val allowedRotationsMask: Int,
    val layer: PlacementLayer,
    val hasSurface: Boolean = false,
    val walkable: Boolean = false,
    val interaction: InteractionKind? = null,
    val interactionSpots: List<InteractionSpot> = emptyList(),
    /** Placeholder manifest key; matched to Agent 02's `manifest.json` sprites later. */
    val spriteKey: String,
    /** Shop gating: highest owned house tier must be at least this. */
    val minHouseTier: Int = 0,
    /** Upgraded variants are sold only after this project is completed (FURNITURE_UPGRADE). */
    val requiresProjectId: String? = null,
    /** Max copies owned (placed + stored). Schema §2.3 default is 10. */
    val maxOwned: Long = DEFAULT_MAX_OWNED,
    val enabled: Boolean = true,
) {
    val allowedRotations: List<Int> get() = Rotation.allowed(allowedRotationsMask)

    companion object {
        const val DEFAULT_MAX_OWNED = 10L
    }
}

data class RoomDef(
    val houseId: String,
    val roomId: String,
    val name: String,
    val gridWidth: Int,
    val gridHeight: Int,
    val blockedTiles: Set<GridPos> = emptySet(),
    val doorTiles: Set<GridPos>,
    val defaultWallStyleId: String,
    val defaultFloorStyleId: String,
    /** false => the room needs a project (EXTRA_ROOM / BALCONY) before it can be used. */
    val unlockedByDefault: Boolean,
    val sortOrder: Int,
) {
    val key: String get() = "$houseId/$roomId"
}

data class HouseDef(
    val id: String,
    val name: String,
    val price: Long,
    val tier: Int,
    val assetKey: String,
    val description: String,
    val enabled: Boolean = true,
) {
    /** The Starter Room is granted, never bought (schema invariant I5). */
    val isFree: Boolean get() = price == 0L
}

enum class StyleSurface { WALL, FLOOR }

/** Wallpaper / floor style. Default styles are free; others are unlocked by projects. */
data class StyleDef(
    val id: String,
    val name: String,
    val surface: StyleSurface,
    val spriteKey: String,
    val unlockedByDefault: Boolean,
)
