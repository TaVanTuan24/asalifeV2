package io.github.tavantuan24.asalife.art

import io.github.tavantuan24.asalife.domain.overlay.FloatingAsaAppearance
import io.github.tavantuan24.asalife.domain.overlay.FloatingAsaMotion
import io.github.tavantuan24.asalife.domain.overlay.FloatingAsaOutfit

fun FloatingAsaOutfit.toOutfitId(): AsaOutfitId = when (this) {
    FloatingAsaOutfit.DEFAULT -> AsaOutfitId.DEFAULT
    FloatingAsaOutfit.PAJAMA -> AsaOutfitId.PAJAMA
    FloatingAsaOutfit.OFFICE -> AsaOutfitId.OFFICE
}

fun FloatingAsaMotion.toStripState(): AsaStripState = when (this) {
    FloatingAsaMotion.IDLE -> AsaStripState.IDLE
    FloatingAsaMotion.SLEEPY -> AsaStripState.SLEEPY
    FloatingAsaMotion.SLEEPING -> AsaStripState.SLEEPING
    FloatingAsaMotion.TYPING -> AsaStripState.TYPING
    FloatingAsaMotion.EATING -> AsaStripState.EATING
    FloatingAsaMotion.NAP -> AsaStripState.NAP
    FloatingAsaMotion.DRINKING -> AsaStripState.DRINKING
}

fun FloatingAsaOutfit.assetKey(): String = when (this) {
    FloatingAsaOutfit.DEFAULT -> AssetCatalog.DEFAULT_OUTFIT
    FloatingAsaOutfit.PAJAMA -> AssetCatalog.PAJAMA_OUTFIT
    FloatingAsaOutfit.OFFICE -> AssetCatalog.OFFICE_OUTFIT
}

/**
 * The floating bubble wears the schedule outfit. The shop outfit stays on Home.
 */
fun floatingBubbleOutfitAssetKey(shopOutfitAssetKey: String?, appearance: FloatingAsaAppearance): String {
    if (!appearance.ignoresShopOutfit && !shopOutfitAssetKey.isNullOrBlank()) return shopOutfitAssetKey
    return appearance.outfit.assetKey()
}
