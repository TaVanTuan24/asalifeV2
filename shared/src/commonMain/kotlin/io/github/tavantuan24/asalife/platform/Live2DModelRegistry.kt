package io.github.tavantuan24.asalife.platform

import io.github.tavantuan24.asalife.art.AssetCatalog
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

object Live2DModelRegistry {
    const val ASA_MODEL_JSON = "live2d/asa/Asa.model3.json"
    const val HIYORI_MODEL_JSON = "live2d/hiyori/Hiyori.model3.json"
    const val ASA_XANHSM_MODEL_JSON = "live2d/asa_xanhsm/Asa.model3.json"

    /** Outfit asset key -> the Asa export that wears it (`live2d/<id>/Asa.model3.json`). */
    val OUTFIT_MODELS: Map<String, String> = mapOf(
        AssetCatalog.XANHSM_OUTFIT to "asa_xanhsm",
        AssetCatalog.PAJAMA_OUTFIT to "asa_pajama",
        AssetCatalog.OFFICE_OUTFIT to "asa_office",
        AssetCatalog.BERET_GLASSES_OUTFIT to "asa_beret_glasses",
        AssetCatalog.HOODIE_OUTFIT to "asa_hoodie",
        AssetCatalog.SCHOOL_OUTFIT to "asa_school",
        AssetCatalog.SPORT_OUTFIT to "asa_sport",
        AssetCatalog.TET_OUTFIT to "asa_tet",
        AssetCatalog.CHRISTMAS_OUTFIT to "asa_christmas",
        AssetCatalog.YUKATA_OUTFIT to "asa_yukata",
    )

    fun modelJsonFor(modelId: String): String = "live2d/$modelId/Asa.model3.json"

    fun isLive2DOutfit(outfitAssetKey: String?): Boolean = outfitAssetKey in OUTFIT_MODELS

    /** Shown only by Live2D: the 2D sprite has no art for it and keeps the default outfit. */
    fun isLive2DOnlyOutfit(outfitAssetKey: String?): Boolean =
        outfitAssetKey != null && isLive2DOutfit(outfitAssetKey) &&
            AssetCatalog.resolveOutfitKey(outfitAssetKey) == AssetCatalog.DEFAULT_OUTFIT

    /** Asa wearing [outfitAssetKey] when that outfit has an export and it is present; [base] otherwise. */
    fun forOutfit(base: Live2DModelInfo?, outfitAssetKey: String?, present: (String) -> Boolean): Live2DModelInfo? {
        val modelId = OUTFIT_MODELS[outfitAssetKey] ?: return base
        if (base?.id != "asa") return base
        val path = modelJsonFor(modelId)
        if (!present(path)) return base
        return Live2DModelInfo(id = modelId, displayName = base.displayName, modelJsonAssetPath = path)
    }

    fun select(assetPaths: Collection<String>, preferAsa: Boolean): Live2DModelInfo? {
        val present = assetPaths.map { it.replace('\\', '/').trimStart('/') }.toSet()
        if (preferAsa && ASA_MODEL_JSON in present) {
            return Live2DModelInfo(id = "asa", displayName = "Asa", modelJsonAssetPath = ASA_MODEL_JSON)
        }
        if (HIYORI_MODEL_JSON in present) {
            return Live2DModelInfo(id = "hiyori", displayName = "Hiyori", modelJsonAssetPath = HIYORI_MODEL_JSON)
        }
        return null
    }
}

data class Live2DResolvedModel(
    val modelJsonPath: String,
    val directory: String,
    val mocPath: String,
    val texturePaths: List<String>,
    val physicsPath: String?,
    val posePath: String?,
    val motionGroups: Map<String, List<String>>,
    val hitAreaNames: List<String>,
)

object Live2DModelJson {
    private val json = Json { ignoreUnknownKeys = true }

    fun parse(modelJsonPath: String, jsonText: String): Live2DResolvedModel {
        val parsed = json.decodeFromString(ModelFile.serializer(), jsonText)
        val directory = modelJsonPath.substringBeforeLast('/', missingDelimiterValue = "")
        val moc = parsed.fileReferences.moc
        if (moc.isBlank()) error("Live2D model is missing FileReferences.Moc")
        val motions = parsed.fileReferences.motions.mapValues { (_, files) ->
            files.map { resolveModelRelative(directory, it.file) }
        }
        return Live2DResolvedModel(
            modelJsonPath = modelJsonPath,
            directory = directory,
            mocPath = resolveModelRelative(directory, moc),
            texturePaths = parsed.fileReferences.textures.map { resolveModelRelative(directory, it) },
            physicsPath = parsed.fileReferences.physics?.takeIf { it.isNotBlank() }?.let {
                resolveModelRelative(directory, it)
            },
            posePath = parsed.fileReferences.pose?.takeIf { it.isNotBlank() }?.let {
                resolveModelRelative(directory, it)
            },
            motionGroups = motions,
            hitAreaNames = parsed.hitAreas.map { it.name },
        )
    }
}

fun resolveModelRelative(directory: String, relative: String): String {
    val trimmed = relative.trim()
    if (trimmed.isEmpty()) error("empty Live2D path")
    if (trimmed.startsWith("/") || trimmed.contains('\\')) error("unsafe Live2D path: $relative")
    if (trimmed.split('/').any { it == ".." }) error("unsafe Live2D path: $relative")
    val child = trimmed.trim('/')
    val parent = directory.trim('/')
    return if (parent.isEmpty()) child else "$parent/$child"
}

@Serializable
private data class ModelFile(
    @SerialName("FileReferences") val fileReferences: FileReferences = FileReferences(),
    @SerialName("HitAreas") val hitAreas: List<HitArea> = emptyList(),
)

@Serializable
private data class FileReferences(
    @SerialName("Moc") val moc: String = "",
    @SerialName("Textures") val textures: List<String> = emptyList(),
    @SerialName("Physics") val physics: String? = null,
    @SerialName("Pose") val pose: String? = null,
    @SerialName("Motions") val motions: Map<String, List<MotionFile>> = emptyMap(),
)

@Serializable
private data class MotionFile(
    @SerialName("File") val file: String = "",
)

@Serializable
private data class HitArea(
    @SerialName("Name") val name: String = "",
)
