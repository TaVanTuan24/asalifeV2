package io.github.tavantuan24.asalife.platform

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

object Live2DModelRegistry {
    const val ASA_MODEL_JSON = "live2d/asa/Asa.model3.json"
    const val HIYORI_MODEL_JSON = "live2d/hiyori/Hiyori.model3.json"
    const val ASA_XANHSM_MODEL_JSON = "live2d/asa_xanhsm/Asa.model3.json"

    /** Asa in the Xanh SM uniform when that outfit is worn and its export is present; [base] otherwise. */
    fun forOutfit(base: Live2DModelInfo?, outfitAssetKey: String?, present: (String) -> Boolean): Live2DModelInfo? {
        if (base?.id != "asa" || outfitAssetKey != io.github.tavantuan24.asalife.art.AssetCatalog.XANHSM_OUTFIT) return base
        if (!present(ASA_XANHSM_MODEL_JSON)) return base
        return Live2DModelInfo(id = "asa_xanhsm", displayName = base.displayName, modelJsonAssetPath = ASA_XANHSM_MODEL_JSON)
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
