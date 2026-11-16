package io.github.tavantuan24.asalife.asahome.data

/** A layout mutation requested by the renderer (`request.place|move|remove`) or by Compose UI. */
sealed interface LayoutChange {
    val operationId: String
    val baseRevision: Long

    /** Place one stored copy in [roomId] of the active house. */
    data class Place(
        override val operationId: String,
        override val baseRevision: Long,
        val furnitureId: String,
        val roomId: String,
        val x: Int,
        val y: Int,
        val rotation: Int,
        val parentPlacementId: String? = null,
    ) : LayoutChange

    data class Move(
        override val operationId: String,
        override val baseRevision: Long,
        val placementId: String,
        val x: Int,
        val y: Int,
        val rotation: Int,
    ) : LayoutChange

    /** Back to inventory. Items standing on it (SURFACE children) go back to inventory too. */
    data class Remove(
        override val operationId: String,
        override val baseRevision: Long,
        val placementId: String,
    ) : LayoutChange
}

/** `request.result.reason` values from ASAHOME_API_CONTRACT §4 (wire strings in [wire]). */
enum class LayoutRejectReason(val wire: String) {
    STALE_REVISION("stale_revision"),
    COLLISION("collision"),
    OUT_OF_BOUNDS("out_of_bounds"),
    NOT_OWNED("not_owned"),
    QUANTITY_EXCEEDED("quantity_exceeded"),
    ROTATION_UNSUPPORTED("rotation_unsupported"),
    INVALID_OPERATION("invalid_operation"),
    UNKNOWN_FURNITURE("unknown_furniture"),
    UNKNOWN_ROOM("unknown_room"),

    /** ADR-010 (amends contract §4): placement breaks a layer rule, e.g. a WALL item off the back walls (`not_on_wall`). */
    INVALID_PLACEMENT("invalid_placement"),
}

data class LayoutRejection(val reason: LayoutRejectReason, val detail: String? = null)

/**
 * Outcome of one layout change: maps to `request.result` and, when accepted, `scene.patch`
 * (`revision`, `upserts`, `removals`).
 */
data class LayoutResult(
    val operationId: String,
    val accepted: Boolean,
    val revision: Long,
    val rejection: LayoutRejection? = null,
    val upserts: List<PlacementRecord> = emptyList(),
    val removals: List<String> = emptyList(),
    /** Non-blocking findings for accepted changes, e.g. [HomeGrid.WARNING_BLOCKS_PATH] (ADR-007). */
    val warnings: List<String> = emptyList(),
)

/**
 * Geometry check supplied by the home domain (`HomeGrid`): rotated footprint inside bounds, not on
 * blocked/door tiles, no same-layer overlap, SURFACE fits its parent, reachability (warning only,
 * ADR-007). Called inside the write transaction with a consistent view; must be pure and fast.
 * Returns `null` to accept.
 */
fun interface LayoutRuleChecker {
    fun check(context: LayoutCheckContext): LayoutRejection?

    /** Warnings for a change that [check] accepted (never blocks the write). */
    fun warnings(context: LayoutCheckContext): List<String> = emptyList()
}

data class LayoutCheckContext(
    val room: RoomRecord,
    val candidate: PlacementRecord,
    val furniture: FurnitureRecord,
    /** Other placements in the same room (candidate excluded). */
    val others: List<PlacementRecord>,
    /** Catalog rows for [candidate] and every placement in [others]. */
    val catalog: Map<String, FurnitureRecord>,
)
