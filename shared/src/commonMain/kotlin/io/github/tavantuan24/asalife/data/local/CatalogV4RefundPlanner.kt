package io.github.tavantuan24.asalife.data.local

data class LegacyHolding(
    val userId: String,
    val itemId: String,
    val quantity: Long,
    val consumable: Boolean,
    val catalogPrice: Long,
    val paidUnitPrice: Long?,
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
    fun plan(holding: LegacyHolding): RefundInstruction? {
        if (!LegacyCatalog.isLegacy(holding.itemId)) return null
        if (holding.quantity <= 0L) return null
        val unit = holding.paidUnitPrice?.takeIf { it > 0L } ?: holding.catalogPrice
        if (unit <= 0L) return null
        val amount = if (holding.consumable) {
            if (unit > Long.MAX_VALUE / holding.quantity) return null
            unit * holding.quantity
        } else {
            unit
        }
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
