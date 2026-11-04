package io.github.tavantuan24.asalife.data.local

import kotlin.test.Test
import kotlin.test.assertEquals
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

    private fun plan(
        itemId: String,
        quantity: Long,
        consumable: Boolean,
        purchases: List<Long>,
    ) = CatalogV4RefundPlanner.plan(
        LegacyHolding("user", itemId, quantity, consumable, purchases),
    )
}
