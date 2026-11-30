package io.github.tavantuan24.asalife.wallpaper

import android.content.Context
import android.util.Log
import io.github.tavantuan24.asalife.domain.repository.ProfileRepository
import io.github.tavantuan24.asalife.platform.Live2DModelRegistry
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

internal class WallpaperModelStore(private val file: File) {
    constructor(context: Context) : this(
        File(context.createDeviceProtectedStorageContext().noBackupFilesDir, "asa-wallpaper-model"),
    )

    val directory: File get() = checkNotNull(file.parentFile)
    val fileName: String get() = file.name

    fun readId(): String = try {
        file.readText().takeIf { it == BASE_MODEL || it in Live2DModelRegistry.OUTFIT_MODELS.values }
            ?: BASE_MODEL
    } catch (_: IOException) {
        BASE_MODEL
    }

    fun writeId(id: String) {
        if (file.isFile && readId() == id) return
        val temporary = File.createTempFile(file.name, ".tmp", directory)
        try {
            temporary.outputStream().use { output ->
                output.write(id.toByteArray(Charsets.UTF_8))
                output.fd.sync()
            }
            Files.move(temporary.toPath(), file.toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
        } finally {
            temporary.delete()
        }
    }

    companion object {
        const val BASE_MODEL = "asa"

        fun modelIdFor(outfitAssetKey: String?, modelExists: (String) -> Boolean): String {
            val id = Live2DModelRegistry.OUTFIT_MODELS[outfitAssetKey] ?: return BASE_MODEL
            return if (modelExists(Live2DModelRegistry.modelJsonFor(id))) id else BASE_MODEL
        }
    }
}

internal suspend fun publishWallpaperOutfit(context: Context, profiles: ProfileRepository) {
    val store = WallpaperModelStore(context)
    profiles.observeHome()
        .map { it?.equippedOutfitAssetKey }
        .distinctUntilChanged()
        .catch { error -> Log.w("AsaWallpaper", "Could not observe the equipped outfit", error) }
        .collect { outfit ->
            val id = WallpaperModelStore.modelIdFor(outfit) { path ->
                try {
                    context.assets.open(path).close()
                    true
                } catch (_: IOException) {
                    false
                }
            }
            try {
                store.writeId(id)
            } catch (error: IOException) {
                Log.w("AsaWallpaper", "Could not publish the equipped model", error)
            }
        }
}
