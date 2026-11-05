package io.github.tavantuan24.asalife.platform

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
}

fun resolveHomeCharacter(
    stored: CharacterRenderMode,
    rendererAvailable: Boolean,
): CharacterRenderMode = if (stored == CharacterRenderMode.LIVE2D && rendererAvailable) {
    CharacterRenderMode.LIVE2D
} else {
    CharacterRenderMode.SPRITE
}

data class Live2DHomeRequest(
    val motionAllowed: Boolean,
    val onTap: () -> Unit,
    val onFailed: () -> Unit,
)
