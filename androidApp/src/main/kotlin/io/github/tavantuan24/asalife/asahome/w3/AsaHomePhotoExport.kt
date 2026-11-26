package io.github.tavantuan24.asalife.asahome.w3

import android.Manifest
import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import io.github.tavantuan24.asalife.asahome.life.AsaHomePhotoPath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Wave 3 (home review t282): saves an AsaHome photo to the phone gallery (Pictures/AsaLife) or
 * opens the share sheet. Main process only. The engine sends a path; it is checked by
 * [AsaHomePhotoPath] before anything is read. Returns null on success or a short reason.
 */
class AsaHomePhotoExport(private val context: Context) {
    private val roots: List<File> get() = listOfNotNull(context.filesDir, context.dataDir, context.getExternalFilesDir(null))

    suspend fun run(action: String, path: String): String? = withContext(Dispatchers.IO) {
        val file = AsaHomePhotoPath.check(path, roots) ?: return@withContext "path"
        runCatching {
            when (action) {
                "PHOTO_SAVE" -> save(file)
                "PHOTO_SHARE" -> share(file)
                else -> "unsupported"
            }
        }.getOrElse { "io" }
    }

    private fun save(file: File): String? {
        val name = file.name
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, name)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/$ALBUM")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return "io"
            val ok = runCatching {
                resolver.openOutputStream(uri)?.use { out -> file.inputStream().use { it.copyTo(out) } } != null
            }.getOrDefault(false)
            if (!ok) {
                resolver.delete(uri, null, null)
                return "io"
            }
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            return null
        }
        // API 26-28: legacy shared storage, needs WRITE_EXTERNAL_STORAGE (manifest maxSdkVersion=28).
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            return "permission"
        }
        @Suppress("DEPRECATION")
        val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), ALBUM)
        if (!dir.isDirectory && !dir.mkdirs()) return "io"
        val out = File(dir, name)
        file.copyTo(out, overwrite = true)
        android.media.MediaScannerConnection.scanFile(context, arrayOf(out.path), arrayOf("image/png"), null)
        return null
    }

    private fun share(file: File): String? {
        val dir = File(context.cacheDir, SHARE_DIR).apply { mkdirs() }
        dir.listFiles()?.filter { it.name != file.name }?.forEach { it.delete() }   // keep only the latest copy
        val copy = File(dir, file.name)
        file.copyTo(copy, overwrite = true)
        val uri = FileProvider.getUriForFile(context, authority(context), copy)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri(null, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(chooser)
        return null
    }

    companion object {
        const val ALBUM = "AsaLife"
        const val SHARE_DIR = "asahome_share"
        fun authority(context: Context) = "${context.packageName}.asahome.photos"
    }
}
