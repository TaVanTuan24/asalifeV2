package io.github.tavantuan24.asalife.asahome.economy

import io.github.tavantuan24.asalife.asahome.catalog.FurnitureDef
import io.github.tavantuan24.asalife.asahome.data.HomeProjectRecord
import io.github.tavantuan24.asalife.asahome.data.HomeProjectStatus
import io.github.tavantuan24.asalife.asahome.data.HomePurchaseKind
import io.github.tavantuan24.asalife.asahome.catalog.HomeCatalog
import io.github.tavantuan24.asalife.asahome.catalog.HouseDef
import io.github.tavantuan24.asalife.asahome.projects.ProjectDef
import io.github.tavantuan24.asalife.asahome.projects.UnlockRules

object AsaHomePricing {
    /** `unitPrice * quantity`, or null on overflow / non-positive input. */
    fun total(unitPrice: Long, quantity: Long): Long? {
        if (unitPrice <= 0L || quantity <= 0L) return null
        if (unitPrice > Long.MAX_VALUE / quantity) return null
        return unitPrice * quantity
    }
}

/** Contract §6 step 1: canonical lowercase/uppercase UUID text. */
object OperationIds {
    private val UUID = Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$")

    fun isValid(operationId: String): Boolean = UUID.matches(operationId)
}

/**
 * Pure business rules (prices, ownership, tiers, progression locks, project prerequisites).
 * The use cases run them on a fresh [HomeEconomyState] and then call the atomic persistence primitive,
 * which re-checks balance, ownership, stack cap, tier and project uniqueness inside its transaction.
 * Progression locks and upgrade gates are monotonic (rewards and completed projects are never removed),
 * so checking them just before the transaction cannot let a purchase through that should be locked.
 */
class HomeEconomyRules(val catalog: HomeCatalog) {

    fun highestOwnedTier(state: HomeEconomyState): Int =
        state.ownedHouses.keys.mapNotNull { catalog.house(it)?.tier }.maxOrNull() ?: 0

    fun decideHouse(state: HomeEconomyState, houseId: String): PurchaseDecision {
        val house = catalog.house(houseId)?.takeIf { it.enabled } ?: return reject(HomePurchaseResult.InvalidItem)
        if (houseId in state.ownedHouses) return reject(HomePurchaseResult.AlreadyOwned)
        if (house.isFree) return reject(HomePurchaseResult.InvalidItem) // granted by ensureStarterHome, never sold
        return commitIfAffordable(state, PurchasePlan(HomePurchaseKind.HOUSE, house.id, 1, house.price))
    }

    fun decideFurniture(state: HomeEconomyState, furnitureId: String, quantity: Long): PurchaseDecision {
        if (quantity <= 0L) return reject(HomePurchaseResult.InvalidOperation)
        val def = catalog.furniture(furnitureId)?.takeIf { it.enabled && it.price > 0L }
            ?: return reject(HomePurchaseResult.InvalidItem)
        furnitureLock(state, def)?.let { return reject(it) }
        val owned = state.owned(def.id)
        if (owned >= def.maxOwned || quantity > def.maxOwned - owned) {
            return reject(HomePurchaseResult.QuantityCapReached(def.maxOwned, owned))
        }
        AsaHomePricing.total(def.price, quantity) ?: return reject(HomePurchaseResult.InvalidOperation)
        return commitIfAffordable(
            state,
            PurchasePlan(HomePurchaseKind.FURNITURE, def.id, quantity, def.price, maxStack = def.maxOwned),
        )
    }

    /** The persistence primitive creates the ACTIVE project row with `id = operationId`. */
    fun decideProjectStart(state: HomeEconomyState, projectId: String): PurchaseDecision {
        val project = catalog.project(projectId)?.takeIf { it.enabled && it.cost > 0L }
            ?: return reject(HomePurchaseResult.InvalidItem)
        projectLock(state, project)?.let { return reject(it) }
        return commitIfAffordable(
            state,
            PurchasePlan(HomePurchaseKind.PROJECT, project.id, 1, project.cost, targetHouseId = project.houseId),
        )
    }

    /** Null when the furniture can be bought (money aside). */
    fun furnitureLock(state: HomeEconomyState, def: FurnitureDef): HomePurchaseResult? {
        val tier = highestOwnedTier(state)
        if (tier < def.minHouseTier) return HomePurchaseResult.TierTooLow(def.minHouseTier, tier)
        val project = def.requiresProjectId
        if (project != null && project !in state.completedProjectIds) return HomePurchaseResult.NeedsProject(project)
        return null
    }

    /** Null when the project can be started (money aside). */
    fun projectLock(state: HomeEconomyState, project: ProjectDef): HomePurchaseResult? {
        if (project.houseId !in state.ownedHouses) return HomePurchaseResult.HouseNotOwned
        // Schema: unique (userId, projectDefId) -> a project row exists at most once, whatever its status.
        if (state.projects.any { it.projectDefId == project.id }) {
            return HomePurchaseResult.AlreadyOwned
        }
        val unmet = UnlockRules.unmet(project.requirements, state.progression())
        if (unmet.isNotEmpty()) return HomePurchaseResult.Locked(unmet)
        return null
    }

    // ---- shop listings for the UI --------------------------------------------------------

    fun houseOffers(state: HomeEconomyState): List<Offer<HouseDef>> = catalog.houses.filter { it.enabled }.sortedBy { it.tier }.map { h ->
        val status = when {
            h.id in state.ownedHouses -> OfferStatus.Owned
            h.isFree -> OfferStatus.Owned // granted on first open
            else -> affordability(state, h.price)
        }
        Offer(h, h.price, status)
    }

    fun furnitureOffers(state: HomeEconomyState): List<Offer<FurnitureDef>> = catalog.furniture.filter { it.enabled }.map { def ->
        val lock = furnitureLock(state, def)
        val status = when {
            lock != null -> OfferStatus.Locked(lock)
            state.owned(def.id) >= def.maxOwned -> OfferStatus.Locked(HomePurchaseResult.QuantityCapReached(def.maxOwned, state.owned(def.id)))
            else -> affordability(state, def.price)
        }
        Offer(def, def.price, status, owned = state.owned(def.id))
    }

    fun projectOffers(state: HomeEconomyState, houseId: String): List<Offer<ProjectDef>> =
        catalog.projects(houseId).filter { it.enabled }.map { p ->
            val record = state.projects.firstOrNull { it.projectDefId == p.id && it.status != HomeProjectStatus.CANCELLED }
            val status = when {
                record?.status == HomeProjectStatus.COMPLETED -> OfferStatus.Owned
                record?.status == HomeProjectStatus.ACTIVE -> OfferStatus.InProgress(record)
                else -> projectLock(state, p)?.let { OfferStatus.Locked(it) } ?: affordability(state, p.cost)
            }
            Offer(p, p.cost, status)
        }

    private fun affordability(state: HomeEconomyState, price: Long): OfferStatus =
        if (state.balance >= price) OfferStatus.Available else OfferStatus.TooExpensive(price - state.balance)

    private fun commitIfAffordable(state: HomeEconomyState, plan: PurchasePlan): PurchaseDecision {
        val total = AsaHomePricing.total(plan.unitPrice, plan.quantity) ?: return reject(HomePurchaseResult.InvalidOperation)
        if (state.balance < total) return reject(HomePurchaseResult.InsufficientFunds(total, state.balance))
        return PurchaseDecision.Commit(plan)
    }

    private fun reject(result: HomePurchaseResult) = PurchaseDecision.Reject(result)
}

data class Offer<T>(val item: T, val price: Long, val status: OfferStatus, val owned: Long = 0L)

sealed interface OfferStatus {
    data object Available : OfferStatus
    data class TooExpensive(val missing: Long) : OfferStatus
    data class Locked(val reason: HomePurchaseResult) : OfferStatus
    data class InProgress(val record: HomeProjectRecord) : OfferStatus
    data object Owned : OfferStatus
}
