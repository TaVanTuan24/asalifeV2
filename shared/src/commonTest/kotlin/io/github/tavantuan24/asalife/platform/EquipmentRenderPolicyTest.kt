package io.github.tavantuan24.asalife.platform

import io.github.tavantuan24.asalife.art.AssetCatalog
import io.github.tavantuan24.asalife.data.local.ShopSeeds
import io.github.tavantuan24.asalife.domain.model.CompanionEquipment
import io.github.tavantuan24.asalife.domain.model.EquippedDecoration
import io.github.tavantuan24.asalife.domain.model.ItemType
import io.github.tavantuan24.asalife.feature.corner.itemRequiresSprite
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class EquipmentRenderPolicyTest {
    @Test
    fun baseEquipment_allowsAvailablePreferredLive2d() {
        assertFalse(equipmentRequiresSprite(CompanionEquipment()))
        assertFalse(equipmentRequiresSprite(CompanionEquipment(outfitAssetKey = AssetCatalog.DEFAULT_OUTFIT)))
        assertEquals(CharacterRenderMode.LIVE2D, resolveHomeCharacter(CharacterRenderMode.LIVE2D, true, CompanionEquipment()))
        assertEquals(CharacterRenderMode.LIVE2D, resolveHomeCharacter(CharacterRenderMode.LIVE2D, true))
    }

    @Test
    fun everyCatalogWearableAndUnknownMetadata_requiresSprite() {
        ShopSeeds.all.filter { it.type in ItemType.WEARABLE }.forEach { seed ->
            assertTrue(itemRequiresSprite(seed.id, seed.type, seed.assetKey), seed.id)
            val worn = if (seed.type == ItemType.OUTFIT) {
                CompanionEquipment(outfitId = seed.id, outfitAssetKey = seed.assetKey)
            } else {
                CompanionEquipment(accessoryId = seed.id, accessoryAssetKey = seed.assetKey)
            }
            assertEquals(CharacterRenderMode.SPRITE, resolveHomeCharacter(CharacterRenderMode.LIVE2D, true, worn), seed.id)
        }
        listOf(
            CompanionEquipment(outfitId = "outfit_future"),
            CompanionEquipment(outfitAssetKey = "outfit.future.v9"),
            CompanionEquipment(outfitName = "Áo mới"),
            CompanionEquipment(accessoryId = "accessory_beret"),
            CompanionEquipment(accessoryAssetKey = "accessory.beret.v1"),
            CompanionEquipment(eyewearId = "accessory_glasses"),
            CompanionEquipment(eyewearAssetKey = "accessory.glasses.v1"),
            CompanionEquipment(eyewearName = "Kính"),
        ).forEach { assertTrue(equipmentRequiresSprite(it), it.toString()) }
    }

    @Test
    fun decorations_doNotForceSpriteAndStoredSpriteStillWins() {
        val room = CompanionEquipment(
            decorations = ShopSeeds.all.filter { it.roomSlot != null }.map {
                EquippedDecoration(it.roomSlot!!, it.id, it.name, it.assetKey)
            },
        )
        assertEquals(5, room.decorations.size)
        assertFalse(equipmentRequiresSprite(room))
        assertEquals(CharacterRenderMode.LIVE2D, resolveHomeCharacter(CharacterRenderMode.LIVE2D, true, room))
        assertEquals(CharacterRenderMode.SPRITE, resolveHomeCharacter(CharacterRenderMode.LIVE2D, false, room))
        assertEquals(CharacterRenderMode.SPRITE, resolveHomeCharacter(CharacterRenderMode.SPRITE, true, room))
        ShopSeeds.all.filter { it.type == ItemType.DECORATION || it.type == ItemType.FOOD }.forEach {
            assertFalse(itemRequiresSprite(it.id, it.type, it.assetKey), it.id)
        }
    }

    @Test
    fun equipmentRoundTrip_changesEffectiveModeWithoutSettingsWrites() {
        val stored = CharacterRenderMode.LIVE2D
        val beret = CompanionEquipment(accessoryId = "accessory_beret", accessoryAssetKey = "accessory.beret.v1")
        val before = beret.copy()
        val modes = listOf(CompanionEquipment(), beret, CompanionEquipment()).map { resolveHomeCharacter(stored, true, it) }
        assertEquals(listOf(CharacterRenderMode.LIVE2D, CharacterRenderMode.SPRITE, CharacterRenderMode.LIVE2D), modes)
        // Pure inputs: the stored preference and the equipment value are untouched.
        assertEquals(CharacterRenderMode.LIVE2D, stored)
        assertEquals(before, beret)
    }
}
