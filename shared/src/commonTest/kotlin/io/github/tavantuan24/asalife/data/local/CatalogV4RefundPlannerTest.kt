package io.github.tavantuan24.asalife.data.local

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CatalogV4RefundPlannerTest {
    @Test
    fun consumableQuantity_zeroOneAndMany_andMissingPurchase() {
        assertNull(plan("food_cookie", quantity = 0, consumable = true, price = 30, paid = 30))
        assertEquals(30L, plan("food_cookie", 1, true, 30, null)?.amount)
        assertEquals(135L, plan("food_onigiri", 3, true, 45, null)?.amount)
        assertEquals(80L, plan("food_tea", 2, true, 60, 40)?.amount)
    }

    @Test
    fun durableItem_usesPaidPriceOnce_andFallsBackToCatalogPrice() {
        val paid = plan("accessory_bow", 1, false, 80, 80)
        assertEquals(80L, paid?.amount)
        assertEquals("refund:catalog_v4:user:accessory_bow", paid?.idempotencyKey)
        assertEquals(150L, plan("outfit_sakura", 1, false, 150, null)?.amount)
        assertEquals(100L, plan("decor_plant", 2, false, 100, null)?.amount)
        assertNull(plan("decor_desk_lamp", 1, false, 150, null))
    }

    private fun plan(
        itemId: String,
        quantity: Long,
        consumable: Boolean,
        price: Long,
        paid: Long?,
    ) = CatalogV4RefundPlanner.plan(
        LegacyHolding("user", itemId, quantity, consumable, price, paid),
    )
}
