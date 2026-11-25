package io.github.tavantuan24.asalife.live2d

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File
import kotlin.concurrent.thread

/**
 * Last Live2D frame on disk, so a cold start can show Asa while the model
 * loads (several seconds on slow GPUs) instead of an empty room.
 */
internal object Live2DStill {
    fun file(context: Context, modelPath: String): File =
        File(context.cacheDir, "live2d_still_${modelPath.hashCode().toUInt()}.png")

    /** Writes off the main thread; a torn write never replaces a good still. */
    fun save(frame: Bitmap, context: Context, modelPath: String) {
        val target = file(context, modelPath)
        thread(name = "Live2DStill") {
            runCatching {
                val partial = File(target.path + ".tmp")
                partial.outputStream().use { frame.compress(Bitmap.CompressFormat.PNG, 100, it) }
                if (!partial.renameTo(target)) partial.delete()
            }
        }
    }

    fun load(context: Context, modelPath: String): Bitmap? =
        runCatching { BitmapFactory.decodeFile(file(context, modelPath).path) }.getOrNull()
}
