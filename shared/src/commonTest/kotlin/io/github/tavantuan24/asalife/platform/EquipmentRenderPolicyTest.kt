package io.github.tavantuan24.asalife.platform

import io.github.tavantuan24.asalife.art.AssetCatalog
import io.github.tavantuan24.asalife.art.ItemArtwork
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
        ShopSeeds.all.filter { it.type in ItemType.WEARABLE && !Live2DModelRegistry.isLive2DOutfit(it.assetKey) }.forEach { seed ->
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

    @Test
    fun xanhsmUniform_staysOnLive2D_butAnAccessoryStillNeedsTheSprite() {
        val uniform = CompanionEquipment(outfitId = "outfit_xanhsm", outfitAssetKey = AssetCatalog.XANHSM_OUTFIT)
        assertFalse(itemRequiresSprite("outfit_xanhsm", ItemType.OUTFIT, AssetCatalog.XANHSM_OUTFIT))
        assertEquals(CharacterRenderMode.LIVE2D, resolveHomeCharacter(CharacterRenderMode.LIVE2D, true, uniform))
        val withBeret = uniform.copy(accessoryId = "accessory_beret", accessoryAssetKey = AssetCatalog.BERET_ACCESSORY)
        assertEquals(CharacterRenderMode.SPRITE, resolveHomeCharacter(CharacterRenderMode.LIVE2D, true, withBeret))
        // The 2D sprite has no uniform art and keeps the default outfit.
        assertEquals(AssetCatalog.DEFAULT_OUTFIT, AssetCatalog.resolveOutfitKey(AssetCatalog.XANHSM_OUTFIT))
    }

    @Test
    fun everyLive2DOutfit_staysOnLive2D_andOnlyTheSpriteOutfitsKeepTheirSpriteArt() {
        val outfits = ShopSeeds.all.filter { it.type == ItemType.OUTFIT }
        assertTrue(outfits.all { Live2DModelRegistry.isLive2DOutfit(it.assetKey) }, "every outfit has a Live2D export")
        outfits.forEach { seed ->
            assertFalse(itemRequiresSprite(seed.id, seed.type, seed.assetKey), seed.id)
            assertTrue(AssetCatalog.itemArtworkFor(seed.assetKey) != ItemArtwork.UNKNOWN, seed.id)
        }
        // Pajama and office still have sprite art, so the "Live2D only" note is not shown for them.
        assertFalse(Live2DModelRegistry.isLive2DOnlyOutfit(AssetCatalog.PAJAMA_OUTFIT))
        assertFalse(Live2DModelRegistry.isLive2DOnlyOutfit(AssetCatalog.OFFICE_OUTFIT))
        assertTrue(Live2DModelRegistry.isLive2DOnlyOutfit(AssetCatalog.YUKATA_OUTFIT))
        assertFalse(Live2DModelRegistry.isLive2DOnlyOutfit(null))
        assertFalse(Live2DModelRegistry.isLive2DOnlyOutfit(AssetCatalog.DEFAULT_OUTFIT))
    }

    @Test
    fun xanhsmUniform_picksItsOwnModel_onlyForAsaAndWhenTheExportShips() {
        val asa = Live2DModelInfo(id = "asa", displayName = "Asa", modelJsonAssetPath = Live2DModelRegistry.ASA_MODEL_JSON)
        val hiyori = Live2DModelInfo(id = "hiyori", displayName = "Hiyori", modelJsonAssetPath = Live2DModelRegistry.HIYORI_MODEL_JSON)
        val present = { _: String -> true }
        assertEquals(Live2DModelRegistry.ASA_XANHSM_MODEL_JSON, Live2DModelRegistry.forOutfit(asa, AssetCatalog.XANHSM_OUTFIT, present)?.modelJsonAssetPath)
        assertEquals(asa, Live2DModelRegistry.forOutfit(asa, null, present))
        assertEquals("live2d/asa_pajama/Asa.model3.json", Live2DModelRegistry.forOutfit(asa, AssetCatalog.PAJAMA_OUTFIT, present)?.modelJsonAssetPath)
        assertEquals("asa_yukata", Live2DModelRegistry.forOutfit(asa, AssetCatalog.YUKATA_OUTFIT, present)?.id)
        assertEquals(asa, Live2DModelRegistry.forOutfit(asa, AssetCatalog.DEFAULT_OUTFIT, present))
        assertEquals(asa, Live2DModelRegistry.forOutfit(asa, "outfit.future.v9", present))
        assertEquals(asa, Live2DModelRegistry.forOutfit(asa, AssetCatalog.XANHSM_OUTFIT) { false })
        assertEquals(hiyori, Live2DModelRegistry.forOutfit(hiyori, AssetCatalog.XANHSM_OUTFIT, present))
        assertEquals(null, Live2DModelRegistry.forOutfit(null, AssetCatalog.XANHSM_OUTFIT, present))
    }
}
