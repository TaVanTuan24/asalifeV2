package io.github.tavantuan24.asalife.data.local

data class LegacyHolding(
    val userId: String,
    val itemId: String,
    val quantity: Long,
    val consumable: Boolean,
    val purchaseAmounts: List<Long>,
    val consumedCount: Long = 0L,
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
     * Refund only coins the user paid for units that are still on hand.
     *
     * Eaten units are treated as purchased units first. Consumptions are applied
     * to the oldest purchases before any later gift is considered, so a gift that
     * replaced an eaten purchase is not refunded.
     *
     * Consumable refundable units =
     * `min(remaining quantity, max(0, purchasedCount - consumedCount))`.
     * Buy 1, eat it, receive 1 as a gift → 0.
     * A durable with a purchase refunds that first purchase once. A durable with
     * no purchase (gift or starter) refunds nothing.
     *
     * The selected amounts are added with [saturatingAddLong]. A total that would
     * exceed [Long.MAX_VALUE] is clamped to [Long.MAX_VALUE]. [Migration3To4] uses
     * this result, so an overflowing purchase history cannot throw and leave the
     * database unopenable.
     */
    fun plan(holding: LegacyHolding): RefundInstruction? {
        if (!LegacyCatalog.isLegacy(holding.itemId)) return null
        if (holding.quantity <= 0L) return null
        val paid = holding.purchaseAmounts.filter { it > 0L }
        if (paid.isEmpty()) return null
        val amount = if (holding.consumable) {
            val consumed = holding.consumedCount.coerceAtLeast(0L)
            val unconsumed = (paid.size.toLong() - consumed).coerceAtLeast(0L)
            val units = minOf(holding.quantity, unconsumed)
            if (units <= 0L) return null
            val start = consumed.coerceAtMost(paid.size.toLong()).toInt()
            paid.drop(start).take(units.toInt()).fold(0L, ::saturatingAddLong)
        } else {
            paid.first()
        }
        if (amount <= 0L) return null
        return RefundInstruction(
            userId = holding.userId,
            itemId = holding.itemId,
            amount = amount.coerceAtMost(Long.MAX_VALUE),
            idempotencyKey = LegacyCatalog.refundKey(holding.userId, holding.itemId),
        )
    }

    fun planAll(holdings: List<LegacyHolding>): List<RefundInstruction> =
        holdings.mapNotNull(::plan)
}

/**
 * Adds two non-negative refund amounts. A sum that would overflow a signed
 * 64-bit integer is clamped to [Long.MAX_VALUE] instead of throwing.
 */
internal fun saturatingAddLong(left: Long, right: Long): Long {
    if (left < 0L || right < 0L) return 0L
    val sum = left + right
    if (((left xor sum) and (right xor sum)) < 0L) {
        return Long.MAX_VALUE
    }
    return sum
}
