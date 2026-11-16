package io.github.tavantuan24.asalife.asahome.data.room

import io.github.tavantuan24.asalife.asahome.data.AsaHomeIntegrityChecker
import io.github.tavantuan24.asalife.asahome.data.HomePurchaseKind
import io.github.tavantuan24.asalife.asahome.data.IntegrityViolation
import io.github.tavantuan24.asalife.asahome.data.LayoutCheckContext
import io.github.tavantuan24.asalife.asahome.data.LayoutRuleChecker
import io.github.tavantuan24.asalife.asahome.data.RoomGeometryProvider
import io.github.tavantuan24.asalife.data.local.AsaLifeDatabase

class RoomAsaHomeIntegrityChecker(
    private val database: AsaLifeDatabase,
) : AsaHomeIntegrityChecker {
    override suspend fun check(
        userId: String,
        starterHouseId: String?,
        layoutChecker: LayoutRuleChecker?,
        geometry: RoomGeometryProvider,
    ): List<IntegrityViolation> = database.inRead {
        val violations = mutableListOf<IntegrityViolation>()
        fun fail(invariant: String, detail: String) {
            violations += IntegrityViolation(invariant, detail)
        }
        val wallet = database.walletDao()
        val catalog = database.asaHomeCatalogDao()
        val stateDao = database.asaHomeStateDao()
        val furnitureDao = database.asaHomeFurnitureDao()
        val purchaseDao = database.asaHomePurchaseDao()

        // I1
        val balance = wallet.balance(userId)
        if (balance < 0L) fail("I1", "balance $balance < 0")
        val history = wallet.history(userId)
        val homeRows = history.filter { HomePurchaseKind.fromSourceType(it.sourceType) != null }
        val purchases = purchaseDao.purchases(userId)
        val ledgerSpent = -homeRows.sumOf { it.amountSigned }
        val auditSpent = purchases.sumOf { it.unitPrice * it.quantity }
        if (ledgerSpent != auditSpent) fail("I1", "ledger spent $ledgerSpent != audit spent $auditSpent")

        // I7
        val byId = history.associateBy { it.id }
        purchases.forEach { audit ->
            val tx = byId[audit.transactionId]
            val kind = HomePurchaseKind.entries.firstOrNull { it.name == audit.kind }
            when {
                kind == null -> fail("I7", "purchase ${audit.operationId}: unknown kind ${audit.kind}")
                tx == null -> fail("I7", "purchase ${audit.operationId}: missing wallet row")
                tx.amountSigned != -(audit.unitPrice * audit.quantity) ->
                    fail("I7", "purchase ${audit.operationId}: amount ${tx.amountSigned} != -${audit.unitPrice}x${audit.quantity}")
                tx.sourceType != kind.sourceType || tx.sourceId != audit.itemId ->
                    fail("I7", "purchase ${audit.operationId}: wallet source mismatch")
            }
        }
        val audited = purchases.map { it.transactionId }.toSet()
        homeRows.filter { it.id !in audited }.forEach { fail("I7", "wallet row ${it.id} has no asahome_purchases row") }

        // I2 + quantities
        val inventory = furnitureDao.inventory(userId).associateBy { it.furnitureId }
        val placements = furnitureDao.allPlacements(userId)
        inventory.values.filter { it.quantity < 0L }.forEach { fail("I2", "${it.furnitureId}: quantity ${it.quantity} < 0") }
        placements.groupingBy { it.furnitureId }.eachCount().forEach { (furnitureId, count) ->
            val owned = inventory[furnitureId]?.quantity ?: 0L
            if (count > owned) fail("I2", "$furnitureId: placed $count > owned $owned")
        }

        // I4 + references
        val defs = catalog.furniture().associate { it.id to it.toRecord() }
        val owned = stateDao.ownedHouses(userId).map { it.houseId }.toSet()
        val placementIds = placements.map { it.id }.toSet()
        placements.forEach { row ->
            val def = defs[row.furnitureId]
            if (def == null) {
                fail("REF", "placement ${row.id}: unknown furniture ${row.furnitureId}")
            } else if (!def.allowsRotation(row.rotation)) {
                fail("I4", "placement ${row.id}: rotation ${row.rotation} not in mask ${def.allowedRotationsMask}")
            }
            if (row.houseId !in owned) fail("REF", "placement ${row.id}: house ${row.houseId} not owned")
            if (catalog.room(row.houseId, row.roomId) == null) fail("REF", "placement ${row.id}: unknown room ${row.roomId}")
            if (row.parentPlacementId != null && row.parentPlacementId !in placementIds) {
                fail("REF", "placement ${row.id}: missing parent ${row.parentPlacementId}")
            }
        }

        // I3 + ADR-009/010 (same checker as the write path; HomeGrid by default)
        if (layoutChecker != null) {
            placements.groupBy { it.houseId to it.roomId }.forEach { (key, rows) ->
                val base = catalog.room(key.first, key.second)?.toRecord() ?: return@forEach
                val room = RoomGeometryProvider.resolve(geometry, base, RoomHomeRepository.completedProjectDefIds(database, userId, key.first))
                val records = rows.map { it.toRecord() }
                records.forEach { candidate ->
                    val def = defs[candidate.furnitureId] ?: return@forEach
                    val others = records.filter { it.id != candidate.id }
                    val rejection = layoutChecker.check(LayoutCheckContext(room, candidate, def, others, defs))
                    if (rejection != null) fail("I3", "placement ${candidate.id}: ${rejection.reason.wire} ${rejection.detail.orEmpty()}".trim())
                }
            }
        }

        // I5 + state
        if (starterHouseId != null && starterHouseId !in owned) fail("I5", "starter house $starterHouseId not owned")
        val state = stateDao.state(userId)
        if (state != null) {
            if (state.layoutRevision < 0L) fail("I6", "layoutRevision ${state.layoutRevision} < 0")
            if (state.activeHouseId !in owned) fail("REF", "active house ${state.activeHouseId} not owned")
        }
        violations
    }
}
