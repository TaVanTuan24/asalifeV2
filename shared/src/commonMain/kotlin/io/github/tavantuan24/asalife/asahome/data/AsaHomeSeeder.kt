package io.github.tavantuan24.asalife.asahome.data

import kotlin.coroutines.cancellation.CancellationException

/**
 * Seeder hook (ASAHOME_DATA_SCHEMA §2.1/§4): runs after the database opens, never inside a
 * migration, so fresh installs and upgrades share one path. Catalog content comes from the caller
 * (manifest → [AsaHomeCatalogSnapshot], owned by Agent 02/06). A failure leaves the app usable and
 * is returned, not thrown.
 */
class AsaHomeSeeder(
    private val catalog: AsaHomeCatalogRepository,
    private val home: HomeRepository,
    private val furniture: FurnitureRepository,
) {
    suspend fun seed(
        userId: String,
        snapshot: AsaHomeCatalogSnapshot,
        starterHouseId: String,
        starterGrant: StarterGrant? = null,
    ): SeedResult = try {
        when (val applied = catalog.applyCatalog(snapshot)) {
            is CatalogApplyResult.Invalid -> SeedResult.Failed("invalid catalog: ${applied.problems.joinToString("; ")}")
            else -> {
                val state = home.ensureStarterHome(userId, starterHouseId)
                if (state == null) {
                    SeedResult.Failed("starter home unavailable")
                } else {
                    if (starterGrant != null) furniture.grantFree(userId, starterGrant.grantId, starterGrant.items)
                    SeedResult.Ready(state, catalogChanged = applied is CatalogApplyResult.Applied)
                }
            }
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        SeedResult.Failed(error.message ?: error::class.simpleName.orEmpty())
    }
}

data class StarterGrant(val grantId: String, val items: Map<String, Long>)

sealed interface SeedResult {
    data class Ready(val state: HomeStateRecord, val catalogChanged: Boolean) : SeedResult
    data class Failed(val reason: String) : SeedResult
}
