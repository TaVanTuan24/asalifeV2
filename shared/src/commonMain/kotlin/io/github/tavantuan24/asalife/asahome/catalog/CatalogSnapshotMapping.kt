package io.github.tavantuan24.asalife.asahome.catalog

import io.github.tavantuan24.asalife.asahome.data.AsaHomeCatalogSnapshot
import io.github.tavantuan24.asalife.asahome.data.FurnitureRecord
import io.github.tavantuan24.asalife.asahome.data.GridCell
import io.github.tavantuan24.asalife.asahome.data.HouseRecord
import io.github.tavantuan24.asalife.asahome.data.InteractionSpot as InteractionSpotRecord
import io.github.tavantuan24.asalife.asahome.data.RoomRecord

/**
 * Maps the bundled economy catalog to the persistence seed snapshot (`AsaHomeSeeder.seed`).
 * Styles, projects, `requiresProjectId` and `maxOwned` have no catalog table in schema v1; they stay
 * in code and are enforced by the economy rules.
 */
fun HomeCatalog.toSnapshot(): AsaHomeCatalogSnapshot = AsaHomeCatalogSnapshot(
    catalogVersion = version,
    houses = houses.map { HouseRecord(it.id, it.name, it.price, it.tier, it.enabled, it.assetKey, version) },
    rooms = rooms.map { it.toRecord() },
    furniture = furniture.map { it.toRecord(version) },
)

fun RoomDef.toRecord(): RoomRecord = RoomRecord(
    houseId = houseId,
    roomId = roomId,
    name = name,
    gridWidth = gridWidth,
    gridHeight = gridHeight,
    blockedTiles = blockedTiles.sortedWith(compareBy({ it.y }, { it.x })).map { GridCell(it.x, it.y) },
    doorTiles = doorTiles.sortedWith(compareBy({ it.y }, { it.x })).map { GridCell(it.x, it.y) },
    defaultWallStyleId = defaultWallStyleId,
    defaultFloorStyleId = defaultFloorStyleId,
    unlockedByDefault = unlockedByDefault,
    sortOrder = sortOrder,
)

fun FurnitureDef.toRecord(catalogVersion: Int): FurnitureRecord = FurnitureRecord(
    id = id,
    name = name,
    category = category.name,
    price = price,
    footprintW = footprint.w,
    footprintH = footprint.h,
    allowedRotationsMask = allowedRotationsMask,
    layer = layer.name,
    hasSurface = hasSurface,
    walkable = walkable,
    interaction = interaction?.name,
    interactionSpots = interactionSpots.map { InteractionSpotRecord(it.dx, it.dy, it.facing.name) },
    spriteKey = spriteKey,
    minHouseTier = minHouseTier,
    enabled = enabled,
    catalogVersion = catalogVersion,
)

/** Inverse for geometry: a persisted furniture row as a [FurnitureDef] (economy-only fields defaulted). */
fun FurnitureRecord.toGeometryDef(): FurnitureDef? {
    val layerValue = PlacementLayer.entries.firstOrNull { it.name == layer } ?: return null
    if (footprintW <= 0 || footprintH <= 0) return null
    return FurnitureDef(
        id = id,
        name = name,
        category = FurnitureCategory.entries.firstOrNull { it.name == category } ?: FurnitureCategory.DECOR,
        price = price,
        footprint = Footprint(footprintW, footprintH),
        allowedRotationsMask = allowedRotationsMask,
        layer = layerValue,
        hasSurface = hasSurface,
        walkable = walkable,
        interaction = interaction?.let { k -> InteractionKind.entries.firstOrNull { it.name == k } },
        interactionSpots = interactionSpots.mapNotNull { s ->
            Facing.entries.firstOrNull { it.name == s.facing }?.let { InteractionSpot(s.dx, s.dy, it) }
        },
        spriteKey = spriteKey,
        minHouseTier = minHouseTier,
        enabled = enabled,
    )
}
