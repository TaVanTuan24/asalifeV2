package io.github.tavantuan24.asalife.art

import io.github.tavantuan24.asalife.domain.overlay.FloatingAsaAppearance
import io.github.tavantuan24.asalife.domain.overlay.FloatingAsaMotion
import io.github.tavantuan24.asalife.domain.overlay.FloatingAsaOutfit
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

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

/** Bubble pickup: held while the finger drags it, then one landing on release. */
enum class FloatingAsaDragPhase { NONE, HELD, LANDING }

/**
 * Drag clips come in three outfits. Pajama and office follow the schedule outfit;
 * the casual outfit, and a bubble with no schedule appearance, use the evening set.
 */
fun floatingDragOutfit(appearance: FloatingAsaAppearance?): AsaOutfitId = when (appearance?.outfit) {
    FloatingAsaOutfit.PAJAMA -> AsaOutfitId.PAJAMA
    FloatingAsaOutfit.OFFICE -> AsaOutfitId.OFFICE
    FloatingAsaOutfit.DEFAULT, null -> AsaOutfitId.DEFAULT
}

fun FloatingAsaDragPhase.stripState(): AsaStripState? = when (this) {
    FloatingAsaDragPhase.NONE -> null
    FloatingAsaDragPhase.HELD -> AsaStripState.DRAG
    FloatingAsaDragPhase.LANDING -> AsaStripState.LAND
}

/** The held loop or landing strip for this appearance, or null when not dragging. */
fun floatingDragStrip(appearance: FloatingAsaAppearance?, phase: FloatingAsaDragPhase): SpriteStrip? {
    val state = phase.stripState() ?: return null
    return AsaSpriteRegistry.strip(floatingDragOutfit(appearance), state, beret = false)
}

/**
 * Phase after the finger lifts. With motion on, the landing plays once; with reduced
 * motion there is nothing to play, so the schedule pose comes straight back.
 */
fun floatingDragReleased(motionAllowed: Boolean): FloatingAsaDragPhase =
    if (motionAllowed) FloatingAsaDragPhase.LANDING else FloatingAsaDragPhase.NONE

/** The landing is over once one full pass of its timeline has played. */
fun floatingLandingDone(appearance: FloatingAsaAppearance?, elapsedMs: Long): Boolean {
    val land = floatingDragStrip(appearance, FloatingAsaDragPhase.LANDING) ?: return true
    return elapsedMs >= AsaSpritePlayback.timelineMs(land)
}

internal enum class FloatingLandingReturn { DIRECT, FADE, FALLBACK }

internal suspend fun floatingLandingReturn(
    motion: FloatingAsaMotion?,
    target: SpriteStrip?,
    isCached: (String) -> Boolean = { SpriteImageCache.peek(it) != null },
    load: suspend (String) -> Unit = { SpriteImageCache.load(it) },
): FloatingLandingReturn {
    val name = target?.resourceName ?: return FloatingLandingReturn.DIRECT
    if (!isCached(name)) {
        return try {
            load(name)
            FloatingLandingReturn.DIRECT
        } catch (_: Exception) {
            currentCoroutineContext().ensureActive()
            FloatingLandingReturn.FALLBACK
        }
    }
    return when (motion) {
        FloatingAsaMotion.TYPING, FloatingAsaMotion.EATING, FloatingAsaMotion.NAP, FloatingAsaMotion.SLEEPING ->
            FloatingLandingReturn.FADE
        else -> FloatingLandingReturn.DIRECT
    }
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
