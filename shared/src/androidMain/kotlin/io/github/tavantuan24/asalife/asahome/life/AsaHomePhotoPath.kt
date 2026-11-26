package io.github.tavantuan24.asalife.asahome.life

import java.io.File

/**
 * Wave 3: the main process only exports a photo the engine itself took. The path must resolve
 * (after symlinks and `..`) inside one of the app's own folders, sit in a `photos` folder, be named
 * `asahome_*.png`, and be a small regular file. Anything else is refused with "path".
 */
object AsaHomePhotoPath {
    const val MAX_BYTES = 20L * 1024 * 1024
    private val NAME = Regex("^asahome_[A-Za-z0-9_]{1,64}\\.png$")

    fun check(raw: String, roots: List<File>): File? {
        if (raw.isBlank() || raw.contains('\u0000')) return null
        val f = runCatching { File(raw).canonicalFile }.getOrNull() ?: return null
        if (!NAME.matches(f.name)) return null
        if (f.parentFile?.name != "photos") return null
        val inside = roots.any { root ->
            val r = runCatching { root.canonicalFile }.getOrNull() ?: return@any false
            f.path.startsWith(r.path + File.separator)
        }
        if (!inside) return null
        if (!f.isFile) return null
        val len = f.length()
        if (len <= 0 || len > MAX_BYTES) return null
        return f
    }
}
