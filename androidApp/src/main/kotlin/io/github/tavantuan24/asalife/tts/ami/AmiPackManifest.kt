package io.github.tavantuan24.asalife.tts.ami

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long

/**
 * Pinned offline voice pack. The app embeds this document; it is not fetched
 * anonymously. Download URLs are built from each file id and a configurable template.
 */
data class AmiPackManifest(
    val version: String,
    val uploadBytes: Long,
    val urlTemplate: String,
    val items: List<PackWorkItem>,
    val installedFiles: List<InstalledPackFile>,
) {
    val approxMegabytes: Int
        get() = ((uploadBytes + (1024L * 1024L) - 1L) / (1024L * 1024L)).toInt()

    fun urlFor(fileId: String, templateOverride: String = ""): String {
        val template = templateOverride.trim().ifEmpty { urlTemplate }
        return if (template.contains("{file_id}")) {
            template.replace("{file_id}", fileId)
        } else {
            template.trimEnd('/') + "/" + fileId
        }
    }
}

data class InstalledPackFile(
    val name: String,
    val size: Long,
    val sha256: String,
)

sealed interface PackWorkItem {
    val name: String
    val size: Long
    val sha256: String
    val fileId: String

    data class Whole(
        override val name: String,
        override val size: Long,
        override val sha256: String,
        override val fileId: String,
    ) : PackWorkItem

    data class Part(
        override val name: String,
        override val size: Long,
        override val sha256: String,
        override val fileId: String,
        val ofName: String,
        val index: Int,
        val partCount: Int,
        val assembledSize: Long,
        val assembledSha256: String,
    ) : PackWorkItem
}

object AmiPackManifestParser {
    fun parse(json: String): AmiPackManifest {
        val root = Json.parseToJsonElement(json).jsonObject
        val version = root.str("version").trim()
        require(version.isNotEmpty()) { "manifest version is empty" }
        val uploadBytes = root.long("total_upload_bytes")
        val template = root.obj("download_method").str("url_template")
        require(template.contains("{file_id}")) { "url template must contain {file_id}" }
        val files = root.getValue("files").jsonArray
        val items = ArrayList<PackWorkItem>()
        val installed = ArrayList<InstalledPackFile>()
        for (element in files) {
            val file = element.jsonObject
            val name = safeName(file.str("name"))
            val size = file.long("size")
            val sha = sha(file.str("sha256"))
            require(size > 0L) { "$name has no size" }
            val split = file["split"]?.jsonPrimitive?.booleanOrNull == true
            if (!split) {
                items += PackWorkItem.Whole(name, size, sha, file.str("drive_file_id"))
                installed += InstalledPackFile(name, size, sha)
                continue
            }
            val parts = file.getValue("parts").jsonArray
            require(parts.size > 1) { "$name is split without parts" }
            var sum = 0L
            val parsed = ArrayList<PackWorkItem.Part>()
            for (partElement in parts) {
                val part = partElement.jsonObject
                val partName = safeName(part.str("name"))
                val partSize = part.long("size")
                val order = part.int("order")
                require(partSize > 0L) { "$partName has no size" }
                sum += partSize
                parsed += PackWorkItem.Part(
                    name = partName,
                    size = partSize,
                    sha256 = sha(part.str("sha256")),
                    fileId = part.str("drive_file_id"),
                    ofName = name,
                    index = order,
                    partCount = parts.size,
                    assembledSize = size,
                    assembledSha256 = sha,
                )
            }
            val ordered = parsed.sortedBy { it.index }
            require(ordered.map { it.index } == (1..ordered.size).toList()) {
                "$name parts must be ordered 1..n"
            }
            require(sum == size) { "$name part sizes sum to $sum, expected $size" }
            items += ordered
            installed += InstalledPackFile(name, size, sha)
        }
        val summed = items.sumOf { it.size }
        require(summed == uploadBytes) {
            "upload bytes $summed do not match declared $uploadBytes"
        }
        return AmiPackManifest(version, uploadBytes, template, items, installed)
    }

    private fun JsonObject.str(key: String): String = getValue(key).jsonPrimitive.content

    private fun JsonObject.long(key: String): Long = getValue(key).jsonPrimitive.long

    private fun JsonObject.int(key: String): Int = getValue(key).jsonPrimitive.int

    private fun JsonObject.obj(key: String): JsonObject = getValue(key).jsonObject

    private fun sha(value: String): String {
        val hex = value.trim().lowercase()
        require(hex.length == 64 && hex.all { it in '0'..'9' || it in 'a'..'f' }) {
            "sha256 must be 64 hex chars"
        }
        return hex
    }

    private fun safeName(name: String): String {
        require(name.isNotBlank()) { "empty file name" }
        require(!name.contains('/') && !name.contains('\\') && name != "." && name != "..") {
            "unsafe pack file name: $name"
        }
        require(!name.contains("..")) { "unsafe pack file name: $name" }
        return name
    }
}
