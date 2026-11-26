package io.github.tavantuan24.asalife.asahome.life

import java.io.File
import java.io.FileOutputStream

/**
 * Wave 2: the life state file in the main process (`filesDir/asahome/life.json`). Writes go to a
 * temp file that is fsynced and then renamed over the real one, so a crash mid-write leaves the
 * previous complete file, never a half-written one. The `:asahome` engine process never opens it.
 */
class FileAsaHomeLifeStore(private val file: File) : AsaHomeLifeStore {
    override fun read(): String? = if (file.exists()) file.readText() else null

    @Synchronized
    override fun write(text: String) {
        file.parentFile?.mkdirs()
        val tmp = File(file.parentFile, file.name + ".tmp")
        FileOutputStream(tmp).use { out ->
            out.write(text.toByteArray(Charsets.UTF_8))
            out.flush()
            out.fd.sync()
        }
        if (!tmp.renameTo(file)) {
            // Some filesystems refuse rename over an existing file: replace, then rename again.
            file.delete()
            check(tmp.renameTo(file)) { "could not replace ${file.name}" }
        }
    }
}
