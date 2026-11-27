package io.github.tavantuan24.asalife.asahome.life

import java.io.File
import java.io.FileOutputStream

/**
 * Wave 2: the life state file in the main process (`filesDir/asahome/life.json`). Writes go to a
 * temp file that is fsynced and then renamed over the real one, so a crash mid-write leaves the
 * previous complete file, never a half-written one. The `:asahome` engine process never opens it.
 *
 * Review r2: every good write is also kept as `life.json.bak`; an unreadable file is renamed to
 * `life.json.corrupt-<ms>` (never overwritten) and [AsaHomeLife] falls back to the backup.
 * Review r3: a missing main file also falls back to the backup; only the main file is fsynced.
 */
class FileAsaHomeLifeStore(private val file: File, private val now: () -> Long = { System.currentTimeMillis() }) : AsaHomeLifeStore {
    private val bak get() = File(file.parentFile, file.name + ".bak")

    override fun read(): String? = if (file.exists()) file.readText() else null

    override fun readBackup(): String? = bak.takeIf { it.exists() }?.readText()

    @Synchronized
    override fun quarantine() {
        if (!file.exists()) return
        val aside = File(file.parentFile, file.name + ".corrupt-" + now())
        if (!file.renameTo(aside)) {
            file.copyTo(aside, overwrite = false)
            file.delete()
        }
    }

    @Synchronized
    override fun write(text: String) {
        file.parentFile?.mkdirs()
        atomic(file, text, sync = true)
        // Review r3: one fsync per save. The backup is replaced atomically too but not synced: it
        // only has to survive a corrupt main file, and the main file was just synced.
        runCatching { atomic(bak, text, sync = false) }
    }

    /** Review r3: number of fsyncs so far (tests check one per save). */
    @Volatile
    var syncs = 0
        private set

    private fun atomic(target: File, text: String, sync: Boolean) {
        val tmp = File(target.parentFile, target.name + ".tmp")
        FileOutputStream(tmp).use { out ->
            out.write(text.toByteArray(Charsets.UTF_8))
            out.flush()
            if (sync) {
                out.fd.sync()
                syncs++
            }
        }
        if (!tmp.renameTo(target)) {
            // Some filesystems refuse rename over an existing file: replace, then rename again.
            target.delete()
            check(tmp.renameTo(target)) { "could not replace ${target.name}" }
        }
        // Round F TECH: fsync the directory too, so the rename itself survives a power cut.
        if (sync) target.parentFile?.let { dir -> if (syncDir(dir)) dirSyncs++ }
    }

    /** Round F: directory fsyncs so far (one per save when the platform allows it). */
    @Volatile
    var dirSyncs = 0
        private set

    private fun syncDir(dir: File): Boolean = runCatching {
        java.nio.channels.FileChannel.open(dir.toPath(), java.nio.file.StandardOpenOption.READ).use { it.force(true) }
        true
    }.getOrDefault(false)
}
