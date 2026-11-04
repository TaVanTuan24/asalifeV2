package io.github.tavantuan24.asalife.data.local

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class CatalogV4RefundPlannerTest {
    @Test
    fun consumableQuantity_zeroOneAndMany_andMissingPurchase() {
        assertNull(plan("food_cookie", quantity = 0, consumable = true, purchases = listOf(30L)))
        assertNull(plan("food_cookie", 1, true, emptyList()))
        assertEquals(30L, plan("food_cookie", 1, true, listOf(30L))?.amount)
        assertEquals(45L, plan("food_onigiri", 3, true, listOf(45L))?.amount)
        assertEquals(90L, plan("food_tea", 2, true, listOf(40L, 50L))?.amount)
        assertEquals(40L, plan("food_tea", 1, true, listOf(40L, 50L))?.amount)
    }

    @Test
    fun durableItem_refundsPaidPriceOnlyWhenPurchased() {
        val paid = plan("accessory_bow", 1, false, listOf(80L))
        assertEquals(80L, paid?.amount)
        assertEquals("refund:catalog_v4:user:accessory_bow", paid?.idempotencyKey)
        assertNull(plan("outfit_sakura", 1, false, emptyList()))
        assertNull(plan("decor_plant", 2, false, emptyList()))
        assertEquals(80L, plan("accessory_bow", 2, false, listOf(80L, 80L))?.amount)
        assertNull(plan("decor_desk_lamp", 1, false, listOf(150L)))
    }

    @Test
    fun eatenPurchaseThenGift_refundsNothing() {
        // Buy 1, eat it, then receive 1 as a gift. The gift was never purchased.
        assertNull(plan("food_cookie", quantity = 1, consumable = true, purchases = listOf(30L), consumed = 1))
    }

    @Test
    fun partlyEatenFood_refundsOnlyUnconsumedPurchases() {
        // Buy 3, eat the earliest, two copies remain. Refund the two uneaten purchases.
        val refund = plan("food_onigiri", 2, true, listOf(30L, 45L, 60L), consumed = 1)
        assertEquals(105L, refund?.amount)
    }

    @Test
    fun refundAmount_rejectsLongOverflow() {
        assertFailsWith<ArithmeticException> {
            plan("food_cookie", 2, true, listOf(Long.MAX_VALUE, 1L), consumed = 0)
        }
    }

    private fun plan(
        itemId: String,
        quantity: Long,
        consumable: Boolean,
        purchases: List<Long>,
        consumed: Long = 0L,
    ) = CatalogV4RefundPlanner.plan(
        LegacyHolding("user", itemId, quantity, consumable, purchases, consumed),
    )
}
