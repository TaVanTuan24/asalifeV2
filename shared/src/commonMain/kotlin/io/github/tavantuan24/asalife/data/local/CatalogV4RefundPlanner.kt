package io.github.tavantuan24.asalife.data.local

data class LegacyHolding(
    val userId: String,
    val itemId: String,
    val quantity: Long,
    val consumable: Boolean,
    val purchaseAmounts: List<Long>,
)

data class RefundInstruction(
    val userId: String,
    val itemId: String,
    val amount: Long,
    val idempotencyKey: String,
)

object LegacyCatalog {
    val ids: Set<String> = setOf(
        "outfit_sakura",
        "outfit_evening",
        "accessory_bow",
        "accessory_star",
        "food_cookie",
        "food_onigiri",
        "food_tea",
        "decor_plant",
        "decor_lamp",
        "decor_wallpaper",
    )

    const val REFUND_TYPE = "REFUND"
    const val SOURCE_TYPE = "CATALOG_V4_MIGRATION"

    fun refundKey(userId: String, itemId: String): String = "refund:catalog_v4:$userId:$itemId"

    fun isLegacy(itemId: String): Boolean = itemId in ids
}

object CatalogV4RefundPlanner {
    /**
     * Refund only items that have a PURCHASE record, at the amount actually paid.
     * Gifted or starter copies are removed later and do not mint coins.
     * A consumable refunds one paid unit per copy still in inventory, and never more
     * units than were purchased.
     */
    fun plan(holding: LegacyHolding): RefundInstruction? {
        if (!LegacyCatalog.isLegacy(holding.itemId)) return null
        if (holding.quantity <= 0L) return null
        val paid = holding.purchaseAmounts.filter { it > 0L }
        if (paid.isEmpty()) return null
        val units = if (holding.consumable) {
            minOf(holding.quantity, paid.size.toLong())
        } else {
            1L
        }
        if (units <= 0L) return null
        val amount = paid.take(units.toInt()).sum()
        if (amount <= 0L) return null
        return RefundInstruction(
            userId = holding.userId,
            itemId = holding.itemId,
            amount = amount,
            idempotencyKey = LegacyCatalog.refundKey(holding.userId, holding.itemId),
        )
    }

    fun planAll(holdings: List<LegacyHolding>): List<RefundInstruction> =
        holdings.mapNotNull(::plan)
}
