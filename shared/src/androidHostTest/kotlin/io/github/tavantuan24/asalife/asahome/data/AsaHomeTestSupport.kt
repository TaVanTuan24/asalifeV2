package io.github.tavantuan24.asalife.asahome.data

import io.github.tavantuan24.asalife.asahome.data.room.RoomAsaHomeCatalogRepository
import io.github.tavantuan24.asalife.asahome.data.room.RoomAsaHomeIntegrityChecker
import io.github.tavantuan24.asalife.asahome.data.room.RoomFurnitureRepository
import io.github.tavantuan24.asalife.asahome.data.room.RoomHomePurchaseRepository
import io.github.tavantuan24.asalife.asahome.data.room.RoomHomeRepository
import io.github.tavantuan24.asalife.data.local.AsaLifeDatabase
import io.github.tavantuan24.asalife.data.local.FileDatabaseFixture
import io.github.tavantuan24.asalife.data.local.entity.WalletTransactionEntity
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/** Test-only catalog. Real content/prices belong to Agent 02/06; these values only exercise persistence. */
object TestCatalog {
    const val STARTER = "starter_room"
    const val STUDIO = "cozy_studio"

    fun snapshot(version: Int = 1, dropFurniture: Set<String> = emptySet()) = AsaHomeCatalogSnapshot(
        catalogVersion = version,
        houses = listOf(
            HouseRecord(STARTER, "Phòng khởi đầu", 0L, 0, true, "house.starter", 0),
            HouseRecord(STUDIO, "Studio", 150L, 1, true, "house.studio", 0),
        ),
        rooms = listOf(
            room(STARTER, "main", 8, 8, blocked = listOf(GridCell(0, 0)), doors = listOf(GridCell(7, 7)), unlocked = true),
            room(STUDIO, "main", 10, 10, unlocked = true),
            room(STUDIO, "loft", 6, 6, unlocked = false),
        ),
        furniture = listOf(
            item("bed", 40L, 2, 1, mask = 0b0101, interaction = "SLEEP"),
            item("chair", 10L, 1, 1),
            item("desk", 30L, 2, 1, hasSurface = true),
            item("lamp", 5L, 1, 1, layer = AsaHomeLayers.SURFACE),
            item("rug", 20L, 2, 2, walkable = true),
            item("fancy_sofa", 25L, 2, 1, minTier = 1),
            item("wall_shelf", 15L, 2, 1, mask = 0b0011, layer = AsaHomeLayers.WALL),
        ).filter { it.id !in dropFurniture },
    )

    private fun room(house: String, id: String, w: Int, h: Int, blocked: List<GridCell> = emptyList(), doors: List<GridCell> = emptyList(), unlocked: Boolean) =
        RoomRecord(house, id, id, w, h, blocked, doors, "wall.default", "floor.default", unlocked, 0)

    private fun item(
        id: String,
        price: Long,
        w: Int,
        h: Int,
        mask: Int = 0b1111,
        layer: String = AsaHomeLayers.FLOOR,
        hasSurface: Boolean = false,
        walkable: Boolean = false,
        interaction: String? = null,
        minTier: Int = 0,
    ) = FurnitureRecord(
        id = id, name = id, category = "DECOR", price = price, footprintW = w, footprintH = h,
        allowedRotationsMask = mask, layer = layer, hasSurface = hasSurface, walkable = walkable,
        interaction = interaction,
        interactionSpots = if (interaction != null) listOf(InteractionSpot(0, 1, "N")) else emptyList(),
        spriteKey = "furniture.$id", minHouseTier = minTier, enabled = true, catalogVersion = 0,
    )
}

class AsaHomeRepos(database: AsaLifeDatabase, fixture: FileDatabaseFixture) {
    val catalog = RoomAsaHomeCatalogRepository(database)
    val home = RoomHomeRepository(database, fixture.time)
    val furniture = RoomFurnitureRepository(database, fixture.time)
    val purchases = RoomHomePurchaseRepository(database, fixture.time)
    val integrity = RoomAsaHomeIntegrityChecker(database)
    val seeder = AsaHomeSeeder(catalog, home, furniture)
}

@OptIn(ExperimentalUuidApi::class)
fun op(): String = Uuid.random().toString()

@OptIn(ExperimentalUuidApi::class)
suspend fun AsaLifeDatabase.credit(userId: String, amount: Long) {
    walletDao().insert(
        WalletTransactionEntity(
            id = Uuid.random().toString(),
            userId = userId,
            type = "REWARD",
            amountSigned = amount,
            sourceType = "TEST",
            sourceId = "credit",
            createdAt = 2L,
            idempotencyKey = "test:credit:${Uuid.random()}",
        ),
    )
}

suspend fun AsaHomeRepos.seedHome(userId: String): HomeStateRecord {
    val result = seeder.seed(userId, TestCatalog.snapshot(), TestCatalog.STARTER)
    check(result is SeedResult.Ready) { "seed failed: $result" }
    return result.state
}

fun furnitureRequest(userId: String, itemId: String, quantity: Long = 1L, operationId: String = op()) =
    HomePurchaseRequest(userId, operationId, HomePurchaseKind.FURNITURE, itemId, quantity)
