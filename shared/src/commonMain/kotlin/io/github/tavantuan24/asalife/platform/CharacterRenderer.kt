package io.github.tavantuan24.asalife.platform

import io.github.tavantuan24.asalife.art.AssetCatalog
import io.github.tavantuan24.asalife.domain.model.CompanionEquipment

/**
 * How Home draws Asa. [LIVE2D] still falls back to [SPRITE] when the platform
 * factory cannot load Cubism Core or a model.
 */
enum class CharacterRenderMode {
    SPRITE,
    LIVE2D,
    ;

    companion object {
        fun fromStored(value: String?): CharacterRenderMode = when (value) {
            LIVE2D.name -> LIVE2D
            SPRITE.name -> SPRITE
            null, "" -> LIVE2D
            else -> SPRITE
        }
    }
}

data class Live2DModelInfo(
    val id: String,
    val displayName: String,
    val modelJsonAssetPath: String,
)

/**
 * Android supplies a real factory. iOS and host tests use
 * [UnavailableCharacterRendererFactory], so Home stays on the sprite.
 */
interface CharacterRendererFactory {
    fun isAvailable(): Boolean

    fun modelInfo(): Live2DModelInfo?

    /** Model that would be used once Core loads. Does not load native code. */
    fun preferredModel(): Live2DModelInfo? = modelInfo()

    /** The model to show for the worn outfit; the default model when that outfit has no Live2D export. */
    fun modelFor(outfitAssetKey: String?): Live2DModelInfo? = modelInfo()
}

/**
 * [Live2DHomeRequest] carries no clothing, so Live2D can only show the base outfit
 * with no accessories. Anything else, including unknown metadata, needs the sprite.
 */
fun equipmentRequiresSprite(equipment: CompanionEquipment): Boolean {
    val live2dOutfit = Live2DModelRegistry.isLive2DOutfit(equipment.outfitAssetKey)
    val outfit = !live2dOutfit && (
        !equipment.outfitId.isNullOrBlank() || !equipment.outfitName.isNullOrBlank() ||
            (!equipment.outfitAssetKey.isNullOrBlank() && equipment.outfitAssetKey != AssetCatalog.DEFAULT_OUTFIT)
        )
    val accessory = listOf(
        equipment.accessoryId, equipment.accessoryName, equipment.accessoryAssetKey,
        equipment.eyewearId, equipment.eyewearName, equipment.eyewearAssetKey,
    ).any { !it.isNullOrBlank() }
    return outfit || accessory
}

fun resolveHomeCharacter(
    stored: CharacterRenderMode,
    rendererAvailable: Boolean,
    equipment: CompanionEquipment = CompanionEquipment(),
): CharacterRenderMode = if (
    stored == CharacterRenderMode.LIVE2D && rendererAvailable && !equipmentRequiresSprite(equipment)
) {
    CharacterRenderMode.LIVE2D
} else {
    CharacterRenderMode.SPRITE
}

data class Live2DHomeRequest(
    val motionAllowed: Boolean,
    val onTap: () -> Unit,
    val onFailed: () -> Unit,
    /** Picks the Live2D model; an outfit in [Live2DModelRegistry.OUTFIT_MODELS] loads its own export. */
    val outfitAssetKey: String? = null,
    /** Outfit loading pop-up only: load progress 0-100, 100 once the first frame is on screen. */
    val onProgress: ((Int) -> Unit)? = null,
    /** The newest chat reply's emotion; null shows neutral again after one was shown. */
    val reaction: io.github.tavantuan24.asalife.domain.chat.ChatReaction? = null,
)
