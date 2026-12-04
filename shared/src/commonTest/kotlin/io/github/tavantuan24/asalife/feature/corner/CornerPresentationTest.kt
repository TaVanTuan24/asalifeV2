package io.github.tavantuan24.asalife.feature.corner

import io.github.tavantuan24.asalife.domain.model.ShopSeeds
import io.github.tavantuan24.asalife.domain.model.CompanionEquipment
import io.github.tavantuan24.asalife.domain.model.EquippedDecoration
import io.github.tavantuan24.asalife.domain.model.InventoryItem
import io.github.tavantuan24.asalife.domain.model.ItemType
import io.github.tavantuan24.asalife.domain.model.RoomSlot
import io.github.tavantuan24.asalife.domain.model.ShopItem
import io.github.tavantuan24.asalife.feature.inventory.InventoryUiState
import io.github.tavantuan24.asalife.feature.shop.ShopCategory
import io.github.tavantuan24.asalife.feature.shop.ShopUiState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CornerPresentationTest {
    private fun item(id: String, owned: Long = 0L, name: String? = null, enabled: Boolean = true, price: Long? = null): ShopItem {
        val seed = ShopSeeds.byId(id)!!
        return ShopItem(seed.id, seed.type, name ?: seed.name, price ?: seed.price, seed.assetKey, seed.isConsumable, enabled, owned)
    }

    private fun owned(id: String, quantity: Long = 1L, equipped: Boolean = false, name: String? = null): InventoryItem {
        val seed = ShopSeeds.byId(id)!!
        return InventoryItem(seed.id, name ?: seed.name, seed.type, seed.assetKey, quantity, equipped)
    }

    private fun shop(
        items: List<ShopItem>,
        balance: Long = 100L,
        pending: Boolean = false,
        equipment: CompanionEquipment = CompanionEquipment(),
    ) = ShopUiState.Content(balance, items, emptyList(), equipment, null, null, null, pending)

    private fun inventory(items: List<InventoryItem>, pending: Boolean = false) = InventoryUiState.Content(
        balance = 100L,
        inventory = items,
        equipment = CompanionEquipment(),
        busyItemId = null,
        busyAction = null,
        message = null,
        pendingConsumption = pending,
        selectedCategory = ShopCategory.ALL,
        eating = false,
    )

    @Test
    fun categories_matchShopAndOwnedIncludingAccessories() {
        val catalog = ShopSeeds.all.map { item(it.id) } + ShopItem("mystery", "PET", "Bí ẩn", 10L, "x", false, true, 0L)
        val ownedRows = ShopSeeds.all.map { owned(it.id) }
        ShopCategory.entries.forEach { category ->
            val shopIds = shop(catalog).copy(selectedCategory = category).visibleItems().map { it.id }.filter { it != "mystery" }
            val ownedIds = inventory(ownedRows).copy(selectedCategory = category).visibleItems().map { it.itemId }
            assertEquals(shopIds, ownedIds, category.name)
        }
        assertTrue("accessory_beret" in shop(catalog).copy(selectedCategory = ShopCategory.WEARABLES).visibleItems().map { it.id })
        assertTrue("accessory_glasses" in shop(catalog).copy(selectedCategory = ShopCategory.WEARABLES).visibleItems().map { it.id })
        assertTrue(ShopCategory.ALL.includesItemType("PET"))
        assertFalse(ShopCategory.WEARABLES.includesItemType("PET"))
    }

    @Test
    fun useActions_andSlotLabels_matchExistingItemTypes() {
        assertEquals(CornerUseAction.Wear, cornerUseAction(ItemType.OUTFIT))
        assertEquals(CornerUseAction.PutOn, cornerUseAction(ItemType.ACCESSORY))
        assertEquals(CornerUseAction.Eat, cornerUseAction(ItemType.FOOD))
        assertEquals(CornerUseAction.Place, cornerUseAction(ItemType.DECORATION))
        assertNull(cornerUseAction("PET"))
        val slots = mapOf(
            "decor_desk_lamp" to RoomSlot.LAMP,
            "decor_vase" to RoomSlot.VASE,
            "decor_notebook" to RoomSlot.NOTEBOOK,
            "decor_pillow" to RoomSlot.PILLOW,
            "decor_teddy" to RoomSlot.TEDDY,
        )
        slots.forEach { (id, slot) -> assertEquals(slot, cornerRoomSlot(id, null), id) }
        // A legacy row unknown to the catalog keeps its stored slot rather than an invented one.
        val legacy = CompanionEquipment(decorations = listOf(EquippedDecoration(RoomSlot.PILLOW, "decor_old", "Gối cũ", "decor.pillow.v1")))
        assertEquals(RoomSlot.PILLOW, cornerRoomSlot("decor_old", legacy))
        assertNull(cornerRoomSlot("decor_old", null))
    }

    @Test
    fun priceProjection_reportsExactBalanceAndShortfallWithoutOverflow() {
        assertEquals(CornerPrice(80L, 20L, 60L, null), cornerPrice(80L, 20L, true))
        assertEquals(CornerPrice(80L, 80L, 0L, 0L), cornerPrice(80L, 80L, true))
        assertEquals(CornerPrice(80L, 0L, 80L, null), cornerPrice(80L, 0L, true))
        assertEquals(CornerPrice(80L, Long.MAX_VALUE, 0L, Long.MAX_VALUE - 80L), cornerPrice(80L, Long.MAX_VALUE, true))
        assertEquals(CornerPrice(Long.MAX_VALUE, 0L, Long.MAX_VALUE, null), cornerPrice(Long.MAX_VALUE, 0L, true))
        assertEquals(CornerPrice(80L, -5L, 0L, null), cornerPrice(80L, -5L, true))
        assertEquals(CornerPrice(0L, 100L, 0L, null), cornerPrice(0L, 100L, true))
        assertEquals(CornerPrice(-1L, 100L, 0L, null), cornerPrice(-1L, 100L, true))
        assertEquals(CornerPrice(80L, 100L, 0L, null), cornerPrice(80L, 100L, false))
    }

    @Test
    fun details_preserveFullVietnameseNamesAndObservedQuantity() {
        val longName = "Bộ đồ ngủ mùa đông cùng Asa — phiên bản hoa anh đào (Winter edition)"
        val decomposed = "Bánh dâu"
        val details = cornerItemDetails(
            "outfit_pajama",
            shop(listOf(item("outfit_pajama", name = longName, price = 151L), item("food_cake", name = decomposed, owned = 7L))),
            inventory(listOf(owned("food_cake", quantity = 3L, name = decomposed))),
            mutationsBlocked = false,
        )!!
        assertEquals(longName, details.name)
        assertEquals(151L, details.price!!.price)
        val cake = cornerItemDetails(
            "food_cake",
            shop(listOf(item("food_cake", name = decomposed, owned = 7L))),
            inventory(listOf(owned("food_cake", quantity = 3L, name = decomposed))),
            mutationsBlocked = false,
        )!!
        assertEquals(decomposed, cake.name)
        // The observed inventory wins over the catalog's cached count.
        assertEquals(3L, cake.quantity)
    }

    @Test
    fun ownedDurableDisablesBuy_butOwnedFoodCanBeBoughtAgain() {
        val state = shop(listOf(item("accessory_beret", owned = 1L), item("food_bento", owned = 2L)), balance = 500L)
        val owned = InventoryUiState.Loading
        assertFalse(cornerItemDetails("accessory_beret", state, owned, false)!!.canBuy)
        val bento = cornerItemDetails("food_bento", state, owned, false)!!
        assertTrue(bento.canBuy)
        assertEquals(2L, bento.quantity)
    }

    @Test
    fun missingOrDisabledItem_neverBorrowsAnotherRowsAction() {
        val state = shop(listOf(item("food_bento"), item("food_latte", enabled = false)))
        assertNull(cornerItemDetails("accessory_beret", state, InventoryUiState.Loading, false))
        val latte = cornerItemDetails("food_latte", state, InventoryUiState.Loading, false)!!
        assertEquals("food_latte", latte.itemId)
        assertFalse(latte.canBuy)
        assertNull(latte.price!!.afterPurchase)
        // Owned-only row with no catalog entry has no price at all.
        val retired = cornerItemDetails("decor_teddy", state, inventory(listOf(owned("decor_teddy"))), false)!!
        assertNull(retired.price)
        assertFalse(retired.canBuy)
    }

    @Test
    fun blockedOperation_disablesPurchaseEquipAndConsumptionProjection() {
        val catalog = listOf(item("accessory_beret"), item("food_bento", owned = 1L))
        assertTrue(cornerItemDetails("accessory_beret", shop(catalog), InventoryUiState.Loading, false)!!.canBuy)
        // A pending use in Đồ của mình blocks buying in Mua đồ.
        assertFalse(cornerItemDetails("accessory_beret", shop(catalog), InventoryUiState.Loading, true)!!.canBuy)
        // A pending purchase blocks every buy decision.
        assertFalse(cornerItemDetails("food_bento", shop(catalog, pending = true), InventoryUiState.Loading, false)!!.canBuy)
        val pendingUse = inventory(listOf(owned("food_bento"), owned("accessory_beret")), pending = true)
        assertFalse(pendingUse.canConsume(pendingUse.inventory[0]))
        assertFalse(pendingUse.canEquip(pendingUse.inventory[1]))
    }

    @Test
    fun selectionRestoration_prefersRouteThenSavedThenLegacyCategory() {
        assertEquals(ShopCategory.ALL, restoreCornerCategory(null, null, null))
        assertEquals(CornerSelection().section, io.github.tavantuan24.asalife.app.CornerSection.Owned)
        assertEquals(ShopCategory.FOOD, restoreCornerCategory(null, null, "FOOD"))
        assertEquals(ShopCategory.WEARABLES, restoreCornerCategory(null, "WEARABLES", "FOOD"))
        assertEquals(ShopCategory.DECORATION, restoreCornerCategory("DECORATION", "WEARABLES", "FOOD"))
        assertEquals(ShopCategory.WEARABLES, restoreCornerCategory("", "WEARABLES", null))
        assertEquals(ShopCategory.ALL, restoreCornerCategory("HATS", "PETS", "??"))
        assertNotNull(CornerSelection().copy(detailItemId = "food_bento").detailItemId)
    }

    @Test
    fun tryOn_putsThePickedItemInItsOwnSlotOnly() {
        val worn = CompanionEquipment(
            outfitId = "outfit_pajama", outfitAssetKey = "outfit.pajama.v1",
            accessoryId = "accessory_beret", accessoryAssetKey = "accessory.beret.v1",
            decorations = listOf(EquippedDecoration(RoomSlot.VASE, "decor_vase", "Bình hoa anh đào", "decor.vase.v1")),
        )
        val outfit = tryOn(worn, "outfit_office", ItemType.OUTFIT, "Đồ công sở", "outfit.office.v1")
        assertEquals("outfit.office.v1", outfit.outfitAssetKey)
        assertEquals(worn.accessoryAssetKey, outfit.accessoryAssetKey)
        // Glasses go to the eyewear slot, so the worn beret stays on.
        val glasses = tryOn(worn, "accessory_glasses", ItemType.ACCESSORY, "Kính tròn", "accessory.glasses.v1")
        assertEquals("accessory.glasses.v1", glasses.eyewearAssetKey)
        assertEquals("accessory.beret.v1", glasses.accessoryAssetKey)
        // A decoration takes its room slot beside the ones already placed.
        val lamp = tryOn(worn, "decor_desk_lamp", ItemType.DECORATION, "Đèn bàn", "decor.desk_lamp.v1")
        assertEquals(setOf("decor_vase", "decor_desk_lamp"), lamp.decorations.map { it.itemId }.toSet())
        // Already worn or not wearable: the stage is unchanged, so no "Đang thử" chip.
        assertEquals(worn, tryOn(worn, "decor_vase", ItemType.DECORATION, "Bình hoa anh đào", "decor.vase.v1"))
        assertEquals(worn, tryOn(worn, "food_bento", ItemType.FOOD, "Cơm hộp", "food.bento.v1"))
    }
}
