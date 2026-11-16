package io.github.tavantuan24.asalife.asahome.data.room

import io.github.tavantuan24.asalife.asahome.data.FurnitureRecord
import io.github.tavantuan24.asalife.asahome.data.GridCell
import io.github.tavantuan24.asalife.asahome.data.HomeProjectRecord
import io.github.tavantuan24.asalife.asahome.data.HomeProjectStatus
import io.github.tavantuan24.asalife.asahome.data.HomePurchaseKind
import io.github.tavantuan24.asalife.asahome.data.HomePurchaseRecord
import io.github.tavantuan24.asalife.asahome.data.HomeStateRecord
import io.github.tavantuan24.asalife.asahome.data.HouseRecord
import io.github.tavantuan24.asalife.asahome.data.InteractionSpot
import io.github.tavantuan24.asalife.asahome.data.OwnedHouseRecord
import io.github.tavantuan24.asalife.asahome.data.PlacementRecord
import io.github.tavantuan24.asalife.asahome.data.RoomAppearanceRecord
import io.github.tavantuan24.asalife.asahome.data.RoomRecord
import io.github.tavantuan24.asalife.data.local.entity.asahome.FurnitureCatalogEntity
import io.github.tavantuan24.asalife.data.local.entity.asahome.HomeProjectEntity
import io.github.tavantuan24.asalife.data.local.entity.asahome.HomePurchaseEntity
import io.github.tavantuan24.asalife.data.local.entity.asahome.HomeStateEntity
import io.github.tavantuan24.asalife.data.local.entity.asahome.HouseCatalogEntity
import io.github.tavantuan24.asalife.data.local.entity.asahome.OwnedHouseEntity
import io.github.tavantuan24.asalife.data.local.entity.asahome.PlacementEntity
import io.github.tavantuan24.asalife.data.local.entity.asahome.RoomAppearanceEntity
import io.github.tavantuan24.asalife.data.local.entity.asahome.RoomCatalogEntity
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

internal object AsaHomeJson {
    /** `[[x,y],...]` */
    fun encodeCells(cells: List<GridCell>): String =
        buildJsonArray {
            cells.forEach { cell -> add(buildJsonArray { add(JsonPrimitive(cell.x)); add(JsonPrimitive(cell.y)) }) }
        }.toString()

    fun decodeCells(json: String): List<GridCell> =
        Json.parseToJsonElement(json).jsonArray.map { element ->
            val pair = element.jsonArray
            require(pair.size == 2) { "Grid cell must be [x,y]" }
            GridCell(pair[0].jsonPrimitive.int, pair[1].jsonPrimitive.int)
        }

    /** `[{"dx":0,"dy":1,"facing":"N"}]` */
    fun encodeSpots(spots: List<InteractionSpot>): String =
        JsonArray(
            spots.map { spot ->
                buildJsonObject {
                    put("dx", spot.dx)
                    put("dy", spot.dy)
                    put("facing", spot.facing)
                }
            },
        ).toString()

    fun decodeSpots(json: String): List<InteractionSpot> =
        Json.parseToJsonElement(json).jsonArray.map { element ->
            val obj: JsonObject = element.jsonObject
            InteractionSpot(
                dx = obj.getValue("dx").jsonPrimitive.int,
                dy = obj.getValue("dy").jsonPrimitive.int,
                facing = obj.getValue("facing").jsonPrimitive.content,
            )
        }
}

internal fun HouseCatalogEntity.toRecord() = HouseRecord(id, name, price, tier, enabled, assetKey, catalogVersion)

internal fun HouseRecord.toEntity() = HouseCatalogEntity(id, name, price, tier, enabled, assetKey, catalogVersion)

internal fun RoomCatalogEntity.toRecord() = RoomRecord(
    houseId = houseId,
    roomId = roomId,
    name = name,
    gridWidth = gridWidth,
    gridHeight = gridHeight,
    blockedTiles = AsaHomeJson.decodeCells(blockedTilesJson),
    doorTiles = AsaHomeJson.decodeCells(doorTilesJson),
    defaultWallStyleId = defaultWallStyleId,
    defaultFloorStyleId = defaultFloorStyleId,
    unlockedByDefault = unlockedByDefault,
    sortOrder = sortOrder,
)

internal fun RoomRecord.toEntity() = RoomCatalogEntity(
    houseId = houseId,
    roomId = roomId,
    name = name,
    gridWidth = gridWidth,
    gridHeight = gridHeight,
    blockedTilesJson = AsaHomeJson.encodeCells(blockedTiles),
    doorTilesJson = AsaHomeJson.encodeCells(doorTiles),
    defaultWallStyleId = defaultWallStyleId,
    defaultFloorStyleId = defaultFloorStyleId,
    unlockedByDefault = unlockedByDefault,
    sortOrder = sortOrder,
)

internal fun FurnitureCatalogEntity.toRecord() = FurnitureRecord(
    id = id,
    name = name,
    category = category,
    price = price,
    footprintW = footprintW,
    footprintH = footprintH,
    allowedRotationsMask = allowedRotationsMask,
    layer = layer,
    hasSurface = hasSurface,
    walkable = walkable,
    interaction = interaction,
    interactionSpots = AsaHomeJson.decodeSpots(interactionSpotsJson),
    spriteKey = spriteKey,
    minHouseTier = minHouseTier,
    enabled = enabled,
    catalogVersion = catalogVersion,
)

internal fun FurnitureRecord.toEntity() = FurnitureCatalogEntity(
    id = id,
    name = name,
    category = category,
    price = price,
    footprintW = footprintW,
    footprintH = footprintH,
    allowedRotationsMask = allowedRotationsMask,
    layer = layer,
    hasSurface = hasSurface,
    walkable = walkable,
    interaction = interaction,
    interactionSpotsJson = AsaHomeJson.encodeSpots(interactionSpots),
    spriteKey = spriteKey,
    minHouseTier = minHouseTier,
    enabled = enabled,
    catalogVersion = catalogVersion,
)

internal fun OwnedHouseEntity.toRecord() = OwnedHouseRecord(userId, houseId, acquiredAt, purchaseTransactionId)

internal fun HomeStateEntity.toRecord() = HomeStateRecord(
    userId, activeHouseId, activeRoomId, layoutRevision, asaRoomId, asaX, asaY, asaFacing, updatedAt,
)

internal fun PlacementEntity.toRecord() = PlacementRecord(
    id, userId, houseId, roomId, furnitureId, gridX, gridY, rotation, layer, parentPlacementId, placedAt, updatedAt,
)

internal fun PlacementRecord.toEntity() = PlacementEntity(
    id, userId, houseId, roomId, furnitureId, gridX, gridY, rotation, layer, parentPlacementId, placedAt, updatedAt,
)

internal fun RoomAppearanceEntity.toRecord() =
    RoomAppearanceRecord(userId, houseId, roomId, wallStyleId, floorStyleId, updatedAt)

internal fun HomeProjectEntity.toRecord() = HomeProjectRecord(
    id = id,
    userId = userId,
    houseId = houseId,
    projectDefId = projectDefId,
    status = HomeProjectStatus.entries.firstOrNull { it.name == status } ?: HomeProjectStatus.CANCELLED,
    startedAt = startedAt,
    completedAt = completedAt,
    purchaseTransactionId = purchaseTransactionId,
)

internal fun HomePurchaseEntity.toRecordOrNull(): HomePurchaseRecord? {
    val parsed = HomePurchaseKind.entries.firstOrNull { it.name == kind } ?: return null
    return HomePurchaseRecord(operationId, userId, parsed, itemId, quantity, unitPrice, transactionId, createdAt)
}
