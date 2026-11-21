package io.github.tavantuan24.asalife.tts.ami

import io.github.tavantuan24.asalife.feature.settings.AmiPackProblem
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.RandomAccessFile

class DownloadControl {
    @Volatile var pause: Boolean = false
    @Volatile var cancel: Boolean = false
}

sealed interface InstallResult {
    data object Installed : InstallResult
    data object Paused : InstallResult
    data object Cancelled : InstallResult
    data class Failed(val problem: AmiPackProblem) : InstallResult
}

/**
 * Downloads a pack into [root]/incoming, verifies every sha256, reassembles split
 * files in order, then renames the directory onto [root]/installed. A failed
 * attempt leaves the previous install in place.
 */
class PackInstaller(
    private val root: File,
    private val manifest: AmiPackManifest,
    private val transport: PackTransport,
    private val urlFor: (String) -> String,
    private val chunkBytes: Int = 64 * 1024,
    private val seedFrom: File? = null,
    /** Earlier manifest versions with byte-identical files, accepted as installed. */
    private val legacyVersions: Set<String> = emptySet(),
    /** Test seam. chmod cannot fail a write when the suite runs as root. */
    private val beforeLocalWrite: (File) -> Unit = {},
    /** Test seam for a marker or checksum read. chmod cannot fail a read as root. */
    private val beforeLocalRead: (File) -> Unit = {},
    /**
     * Null probes whether sibling files can be hard-linked. Tests pass true or
     * false so the space projection does not depend on the host filesystem.
     */
    private val allowHardLink: Boolean? = null,
    /** Test seam. Resume hashes retained files; tests hold this to prove the caller is not blocked. */
    private val beforeProjection: () -> Unit = {},
) {
    private val incoming = File(root, "incoming")
    private val installed = File(root, "installed")
    private val parkedIncoming = File(root, "incoming.bad")
    private val partCountFile = File(root, "backbone.parts")
    /** One install at a time. The controller does not overlap calls on this instance. */
    private var transferAllowed: () -> Boolean = { true }

    fun verifiedInstalled(): Boolean {
        val marker = File(installed, READY)
        if (!marker.isFile) return false
        beforeLocalRead(marker)
        val version = marker.readText()
        if (version != manifest.version && version !in legacyVersions) return false
        return manifest.installedFiles.all { file ->
            val onDisk = File(installed, file.name)
            onDisk.isFile && onDisk.length() == file.size
        }
    }

    fun installedLooksCorrupt(): Boolean {
        if (verifiedInstalled()) return false
        return installed.isDirectory && installed.listFiles()?.isNotEmpty() == true
    }

    /** Bytes of this pack that an installed sibling pack already holds with the same name and size. */
    fun seedableBytes(): Long {
        val seed = seedFrom ?: return 0L
        if (!File(seed, READY).isFile) return 0L
        return manifest.installedFiles.filter { file ->
            val source = File(seed, file.name)
            source.isFile && source.length() == file.size
        }.sumOf { it.size }
    }

    /**
     * Additional content bytes still to allocate. Valid partial files and
     * hard-linked sibling files count only when their checksum matches.
     * A completed file, part, or assembled slice counts only when its checksum
     * matches. Oversized leftovers, misaligned assemblies and duplicate part
     * files do not. A sibling that must be copied is not credited until those
     * bytes are already in incoming. A hard-linked assembly with a corrupt tail
     * is copied onto a new inode; part files that duplicate that prefix stay
     * allocated and are not credited.
     */
    fun remainingContentBytes(): Long {
        beforeProjection()
        val hardLink = hardLinks()
        val partsByTarget = manifest.items.filterIsInstance<PackWorkItem.Part>().groupBy { it.ofName }
        var credit = 0L
        for (file in manifest.installedFiles) {
            val parts = partsByTarget[file.name]
            credit += if (parts == null) creditedWhole(file, hardLink) else creditedSplit(file, parts, hardLink)
        }
        return (manifest.uploadBytes - credit).coerceAtLeast(0L)
    }

    /** [remainingContentBytes] plus the fixed assembly headroom. */
    fun remainingPeakBytes(): Long =
        remainingContentBytes() + io.github.tavantuan24.asalife.feature.settings.AMI_PACK_HEADROOM_BYTES

    /**
     * Unblocks a read waiting on the network so a policy pause can finish.
     * Disconnects only. The worker's use-block closes the body; closing it
     * here races the thread that is still reading.
     */
    fun closeActiveTransfer() {
        runCatching { transport.closeActive() }
    }

    fun incomingBytes(): Long {
        if (!incoming.isDirectory) return 0L
        return incoming.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    fun deleteIncoming() {
        incoming.deleteRecursively()
        parkedIncoming.deleteRecursively()
        partCountFile.delete()
    }

    fun deleteAll() {
        deleteIncoming()
        installed.deleteRecursively()
        File(root, "installed.bak").deleteRecursively()
    }

    fun install(
        control: DownloadControl,
        onProgress: (done: Long, total: Long) -> Unit,
        onVerify: () -> Unit = {},
        transferAllowed: () -> Boolean = { true },
    ): InstallResult {
        this.transferAllowed = transferAllowed
        transport.bindPolicy(transferAllowed)
        var swapped = false
        try {
            if (control.cancel) {
                deleteIncoming()
                return InstallResult.Cancelled
            }
            incoming.mkdirs()
            seedIncoming()
            var completed = 0L
            val partsByTarget = manifest.items.filterIsInstance<PackWorkItem.Part>().groupBy { it.ofName }
            for (item in manifest.items) {
                if (control.cancel) {
                    deleteIncoming()
                    return InstallResult.Cancelled
                }
                if (control.pause || !transferAllowed()) return InstallResult.Paused
                when (val step = ensureItem(item, partsByTarget, control) { fileDone ->
                    onProgress(completed + fileDone, manifest.uploadBytes)
                }) {
                    is ItemStep.Done -> completed += item.size
                    ItemStep.Paused -> return InstallResult.Paused
                    ItemStep.Cancelled -> {
                        deleteIncoming()
                        return InstallResult.Cancelled
                    }
                    is ItemStep.Failed -> return InstallResult.Failed(step.problem)
                }
                onProgress(completed, manifest.uploadBytes)
            }
            onVerify()
            return when (val assembled = finishAssemblies(partsByTarget)) {
                is ItemStep.Failed -> InstallResult.Failed(assembled.problem)
                ItemStep.Cancelled -> InstallResult.Cancelled
                ItemStep.Paused -> InstallResult.Paused
                is ItemStep.Done -> publish { swapped = true }
            }
        } catch (_: IOException) {
            if (control.cancel) {
                restoreBackupIfInstallMissing()
                deleteIncoming()
                return InstallResult.Cancelled
            }
            if (swapped && safeVerified() == true) return InstallResult.Installed
            if (swapped) undoSwap() else restoreBackupIfInstallMissing()
            removeIncomingReadyFile()
            return InstallResult.Failed(AmiPackProblem.STORAGE)
        } finally {
            this.transferAllowed = { true }
            transport.bindPolicy { true }
        }
    }

    /**
     * Links (or copies) files a sibling install already has with the same name
     * and size, so a test pack only downloads what changed. A sibling whose
     * checksum does not match is left untouched and is not seeded.
     */
    private fun seedIncoming() {
        val seed = seedFrom ?: return
        if (!File(seed, READY).isFile) return
        for (file in manifest.installedFiles) {
            val source = checksumMatchedSibling(file) ?: continue
            val dest = File(incoming, file.name)
            if (dest.exists()) continue
            val linked = runCatching {
                java.nio.file.Files.createLink(dest.toPath(), source.toPath())
                true
            }.getOrDefault(false)
            if (!linked) {
                runCatching { source.copyTo(dest, overwrite = true) }.onFailure { dest.delete() }
            }
            val parts = manifest.items.filterIsInstance<PackWorkItem.Part>().filter { it.ofName == file.name }
            if (parts.isNotEmpty() && dest.length() == file.size) writePartCount(file.name, parts.size)
        }
    }

    private fun publish(markSwapped: () -> Unit): InstallResult {
        val marker = File(incoming, READY)
        beforeLocalWrite(marker)
        marker.writeText(manifest.version)
        val backup = File(root, "installed.bak")
        restoreBackupIfInstallMissing()
        if (backup.exists() && safeVerified() == false) undoSwap()
        if (backup.exists() && safeVerified() != true) {
            removeIncomingReadyFile()
            return InstallResult.Failed(AmiPackProblem.STORAGE)
        }
        if (backup.exists() && !backup.deleteRecursively()) {
            removeIncomingReadyFile()
            return InstallResult.Failed(AmiPackProblem.STORAGE)
        }
        if (installed.exists() && !installed.renameTo(backup)) {
            removeIncomingReadyFile()
            return InstallResult.Failed(AmiPackProblem.STORAGE)
        }
        if (!incoming.renameTo(installed)) {
            if (!installed.exists() && backup.exists()) backup.renameTo(installed)
            removeIncomingReadyFile()
            return InstallResult.Failed(AmiPackProblem.STORAGE)
        }
        markSwapped()
        val ready = safeVerified()
        if (ready != true) {
            undoSwap()
            removeIncomingReadyFile()
            val stillBroken = ready == false && safeVerified() != true
            return InstallResult.Failed(if (stillBroken) AmiPackProblem.CORRUPT else AmiPackProblem.STORAGE)
        }
        backup.deleteRecursively()
        partCountFile.delete()
        return InstallResult.Installed
    }

    private fun safeVerified(): Boolean? = try {
        verifiedInstalled()
    } catch (_: IOException) {
        null
    }

    private fun restoreBackupIfInstallMissing() {
        val backup = File(root, "installed.bak")
        if (!installed.exists() && backup.exists()) backup.renameTo(installed)
    }

    /** installed is the unpublished tree and backup is the previous pack. */
    private fun undoSwap() {
        try {
            val backup = File(root, "installed.bak")
            if (!backup.exists()) return
            if (!installed.exists()) {
                backup.renameTo(installed)
                return
            }
            val parked = File(root, "incoming.bad")
            if (parked.exists() && !parked.deleteRecursively()) return
            if (!installed.renameTo(parked)) return
            if (!backup.renameTo(installed)) {
                parked.renameTo(installed)
                return
            }
            releaseParked(parked)
        } catch (_: IOException) {
            // Leave the backup in place.
        }
    }

    /** Old pack is restored. Keep the new tree as incoming without READY, or delete it. */
    private fun releaseParked(parked: File) {
        if (!parked.exists()) return
        val marker = File(parked, READY)
        if (marker.exists() && !marker.delete()) {
            parked.deleteRecursively()
            return
        }
        if (incoming.exists() || !parked.renameTo(incoming)) parked.deleteRecursively()
    }

    private fun removeIncomingReadyFile() {
        val marker = File(incoming, READY)
        if (marker.isFile) marker.delete()
    }

    private fun ensureItem(
        item: PackWorkItem,
        partsByTarget: Map<String, List<PackWorkItem.Part>>,
        control: DownloadControl,
        onFileProgress: (Long) -> Unit,
    ): ItemStep {
        if (control.cancel) return ItemStep.Cancelled
        if (control.pause || !transferAllowed()) return ItemStep.Paused
        if (item is PackWorkItem.Part) {
            val parts = partsByTarget.getValue(item.ofName).sortedBy { it.index }
            if (item.index == parts.first().index) truncateInvalidPrefix(item.ofName, parts)
            val completed = completedPartCount(item.ofName, parts)
            if (completed < 0) {
                File(incoming, item.ofName).delete()
                writePartCount(item.ofName, 0)
            }
            val doneNow = completedPartCount(item.ofName, parts).coerceAtLeast(0)
            if (item.index <= doneNow) return ItemStep.Done(item.size)
        }
        val dest = if (item is PackWorkItem.Part) File(incoming, item.name) else File(incoming, item.name)
        val downloaded = downloadFile(item, dest, control, onFileProgress)
        if (downloaded !is ItemStep.Done) return downloaded
        if (item is PackWorkItem.Part) {
            val parts = partsByTarget.getValue(item.ofName).sortedBy { it.index }
            val appended = appendPart(item, parts)
            if (appended !is ItemStep.Done) return appended
        }
        return ItemStep.Done(item.size)
    }

    private fun downloadFile(
        item: PackWorkItem,
        dest: File,
        control: DownloadControl,
        onFileProgress: (Long) -> Unit,
    ): ItemStep {
        var attempts = 0
        var lastProblem = AmiPackProblem.NETWORK
        while (attempts < 3) {
            if (control.cancel) return ItemStep.Cancelled
            if (control.pause || !transferAllowed()) return ItemStep.Paused
            attempts += 1
            try {
                if (dest.isFile && dest.length() > item.size) dest.delete()
                if (dest.isFile && dest.length() == item.size) {
                    if (hashDownloaded(dest) == item.sha256) {
                        onFileProgress(item.size)
                        return ItemStep.Done(item.size)
                    }
                    dest.delete()
                }
                val start = if (dest.isFile) dest.length() else 0L
                val ticket = transport.arm()
                if (control.cancel) return ItemStep.Cancelled
                if (control.pause || !transferAllowed() || transport.generation() != ticket) {
                    return if (control.cancel) ItemStep.Cancelled else ItemStep.Paused
                }
                transport.open(urlFor(item.fileId), start).use { response ->
                    if (response.status != 200 && response.status != 206) {
                        throw IOException("status ${response.status}")
                    }
                    val restart = start > 0L && response.status != 206
                    if (restart) dest.delete()
                    val base = if (restart || !dest.isFile) 0L else dest.length()
                    dest.parentFile?.mkdirs()
                    copyBody(response, dest, append = base > 0L, base = base, expected = item.size, control, onFileProgress)
                }
                if (dest.length() != item.size) throw IOException("short ${dest.length()} != ${item.size}")
                if (hashDownloaded(dest) != item.sha256) {
                    dest.delete()
                    lastProblem = AmiPackProblem.HASH
                    continue
                }
                return ItemStep.Done(item.size)
            } catch (paused: ControlStop) {
                return if (paused.cancel) ItemStep.Cancelled else ItemStep.Paused
            } catch (html: HtmlBody) {
                lastProblem = AmiPackProblem.HTML_INTERSTITIAL
            } catch (_: StorageFault) {
                return ItemStep.Failed(AmiPackProblem.STORAGE)
            } catch (_: IOException) {
                if (control.cancel) return ItemStep.Cancelled
                if (control.pause || !transferAllowed()) return ItemStep.Paused
                lastProblem = AmiPackProblem.NETWORK
            }
        }
        return ItemStep.Failed(lastProblem)
    }

    private fun copyBody(
        response: TransportBody,
        dest: File,
        append: Boolean,
        base: Long,
        expected: Long,
        control: DownloadControl,
        onFileProgress: (Long) -> Unit,
    ) {
        openLocalOutput(dest, append).use { output ->
            val buffer = ByteArray(chunkBytes)
            val sniff = ByteArrayOutputStream()
            var pendingSniff = true
            var written = base
            while (true) {
                if (control.cancel) throw ControlStop(cancel = true)
                if (control.pause || !transferAllowed()) throw ControlStop(cancel = false)
                val read = response.body.read(buffer)
                if (read < 0) break
                if (pendingSniff) {
                    sniff.write(buffer, 0, read)
                    val reached = sniff.size() >= 256 || base + sniff.size() >= expected
                    if (reached) {
                        val prefix = sniff.toByteArray()
                        if (looksLikeHtml(prefix, response.mime)) throw HtmlBody()
                        writeLocal(output, prefix)
                        written += prefix.size
                        pendingSniff = false
                    }
                } else {
                    writeLocal(output, buffer, read)
                    written += read
                }
                if (written > expected) throw IOException("oversize")
                onFileProgress(written)
            }
            if (pendingSniff && sniff.size() > 0) {
                val prefix = sniff.toByteArray()
                if (looksLikeHtml(prefix, response.mime)) throw HtmlBody()
                writeLocal(output, prefix)
                written += prefix.size
                onFileProgress(written)
            }
        }
    }

    private fun hashDownloaded(file: File): String = try {
        beforeLocalRead(file)
        PackHashes.sha256(file)
    } catch (error: IOException) {
        throw StorageFault(error)
    }

    private fun openLocalOutput(dest: File, append: Boolean): FileOutputStream = try {
        FileOutputStream(dest, append)
    } catch (error: IOException) {
        throw StorageFault(error)
    }

    private fun writeLocal(output: FileOutputStream, bytes: ByteArray, length: Int = bytes.size) {
        try {
            output.write(bytes, 0, length)
        } catch (error: IOException) {
            throw StorageFault(error)
        }
    }

    private fun appendPart(item: PackWorkItem.Part, parts: List<PackWorkItem.Part>): ItemStep {
        val assembled = File(incoming, item.ofName)
        val expectedStart = parts.filter { it.index < item.index }.sumOf { it.size }
        if (assembled.length() != expectedStart) {
            assembled.delete()
            writePartCount(item.ofName, 0)
            return ItemStep.Failed(AmiPackProblem.HASH)
        }
        val partFile = File(incoming, item.name)
        assembled.parentFile?.mkdirs()
        beforeLocalWrite(assembled)
        FileOutputStream(assembled, true).use { output ->
            partFile.inputStream().use { input -> input.copyTo(output) }
        }
        if (!partFile.delete()) partFile.deleteOnExit()
        writePartCount(item.ofName, item.index)
        return ItemStep.Done(item.size)
    }

    private fun finishAssemblies(partsByTarget: Map<String, List<PackWorkItem.Part>>): ItemStep {
        for ((name, parts) in partsByTarget) {
            val ordered = parts.sortedBy { it.index }
            val assembled = File(incoming, name)
            val expected = ordered.first().assembledSize
            val sha = ordered.first().assembledSha256
            if (assembled.length() != expected || PackHashes.sha256(assembled) != sha) {
                return ItemStep.Failed(AmiPackProblem.HASH)
            }
            ordered.forEach { File(incoming, it.name).delete() }
        }
        return ItemStep.Done(0)
    }

    private fun completedPartCount(target: String, parts: List<PackWorkItem.Part>): Int {
        val length = File(incoming, target).length()
        if (length == 0L) return 0
        var sum = 0L
        var count = 0
        for (part in parts) {
            sum += part.size
            count += 1
            if (sum == length) return count
            if (sum > length) return -1
        }
        return if (sum == length) count else -1
    }

    private fun hardLinks(): Boolean {
        allowHardLink?.let { return it }
        return probeHardLink()
    }

    private fun probeHardLink(): Boolean {
        val seed = seedFrom ?: return false
        if (!File(seed, READY).isFile) return false
        val source = seed.listFiles()?.firstOrNull { it.isFile } ?: return false
        root.mkdirs()
        val probe = File(root, ".ami-link-probe")
        probe.delete()
        return try {
            java.nio.file.Files.createLink(probe.toPath(), source.toPath())
            true
        } catch (_: Exception) {
            false
        } finally {
            probe.delete()
        }
    }

    private fun siblingCredit(file: InstalledPackFile, hardLink: Boolean): Long {
        if (!hardLink) return 0L
        return if (checksumMatchedSibling(file) != null) file.size else 0L
    }

    /** Sibling file with the right name, size and checksum, or null. */
    private fun checksumMatchedSibling(file: InstalledPackFile): File? {
        val seed = seedFrom ?: return null
        if (!File(seed, READY).isFile) return null
        val source = File(seed, file.name)
        if (!source.isFile || source.length() != file.size) return null
        if (!completeHashMatches(source, file.sha256)) return null
        return source
    }

    private fun creditedWhole(file: InstalledPackFile, hardLink: Boolean): Long {
        val dest = File(incoming, file.name)
        if (dest.isFile) {
            val length = dest.length()
            if (length <= 0L || length > file.size) return 0L
            if (length == file.size && !completeHashMatches(dest, file.sha256)) return 0L
            return length
        }
        return siblingCredit(file, hardLink)
    }

    /** Assembled bytes that end on a part boundary, plus part files not yet appended. */
    private fun creditedSplit(
        file: InstalledPackFile,
        parts: List<PackWorkItem.Part>,
        hardLink: Boolean,
    ): Long {
        val ordered = parts.sortedBy { it.index }
        val assembled = File(incoming, file.name)
        val anyPart = ordered.any { File(incoming, it.name).isFile }
        if (!assembled.exists() && !anyPart) return siblingCredit(file, hardLink)
        val length = if (assembled.isFile) assembled.length() else 0L
        if (length > file.size) return creditAfterCorruptAssembly(file, ordered, assembled)
        val completed = if (length == 0L) 0 else completedPartCount(file.name, ordered)
        if (completed < 0) return creditAfterCorruptAssembly(file, ordered, assembled)
        val slicesOk = completed == 0 || assembledSlicesMatch(assembled, ordered.take(completed))
        if (!slicesOk) return creditAfterCorruptAssembly(file, ordered, assembled)
        var credit = length
        ordered.drop(completed).forEach { credit += partCredit(it) }
        return credit.coerceAtMost(file.size)
    }

    /**
     * Repair copies a shared valid prefix onto a new inode and then skips the
     * part files that duplicate it. Those part files are not freed, so they
     * must not reduce the bytes the copy still allocates.
     */
    private fun creditAfterCorruptAssembly(
        file: InstalledPackFile,
        ordered: List<PackWorkItem.Part>,
        assembled: File,
    ): Long {
        if (assembled.isFile && sharesInode(assembled)) {
            val valid = validPrefixBytes(assembled, ordered)
            if (valid != null && valid > 0L && valid < assembled.length()) {
                val kept = partsCoveredBy(ordered, valid)
                return ordered.drop(kept).sumOf { partCredit(it) }.coerceAtMost(file.size)
            }
        }
        return ordered.sumOf { partCredit(it) }.coerceAtMost(file.size)
    }

    private fun partsCoveredBy(parts: List<PackWorkItem.Part>, bytes: Long): Int {
        var sum = 0L
        var count = 0
        for (part in parts) {
            if (sum + part.size > bytes) return count
            sum += part.size
            count += 1
        }
        return count
    }

    private fun partCredit(part: PackWorkItem.Part): Long {
        val file = File(incoming, part.name)
        if (!file.isFile) return 0L
        val length = file.length()
        if (length <= 0L || length > part.size) return 0L
        if (length == part.size && !completeHashMatches(file, part.sha256)) return 0L
        return length
    }

    private fun completeHashMatches(file: File, expected: String): Boolean =
        try {
            PackHashes.sha256(file) == expected
        } catch (_: IOException) {
            false
        }

    /** Each completed part-sized slice must match that part's checksum. */
    private fun assembledSlicesMatch(assembled: File, parts: List<PackWorkItem.Part>): Boolean {
        val valid = validPrefixBytes(assembled, parts) ?: return false
        return valid == parts.sumOf { it.size }
    }

    /**
     * Bytes from the start of [assembled] that match part checksums in order.
     * Null when the file cannot be read. Stops at the first mismatch or short tail.
     */
    private fun validPrefixBytes(assembled: File, parts: List<PackWorkItem.Part>): Long? {
        return try {
            assembled.inputStream().use { input ->
                val digest = java.security.MessageDigest.getInstance("SHA-256")
                val buffer = ByteArray(1024 * 1024)
                var valid = 0L
                for (part in parts) {
                    if (valid + part.size > assembled.length()) return valid
                    digest.reset()
                    var remaining = part.size
                    while (remaining > 0L) {
                        val n = input.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
                        if (n < 0) return valid
                        digest.update(buffer, 0, n)
                        remaining -= n
                    }
                    if (PackHashes.run { digest.digest().toHex() } != part.sha256) return valid
                    valid += part.size
                }
                valid
            }
        } catch (_: IOException) {
            null
        }
    }

    /** Keeps the last valid part boundary and drops the corrupt tail so resume can refetch it. */
    private fun truncateInvalidPrefix(target: String, parts: List<PackWorkItem.Part>) {
        val assembled = File(incoming, target)
        if (!assembled.isFile || assembled.length() <= 0L) return
        val ordered = parts.sortedBy { it.index }
        val valid = validPrefixBytes(assembled, ordered) ?: return
        if (valid >= assembled.length()) return
        if (valid == 0L) {
            assembled.delete()
        } else if (sharesInode(assembled)) {
            // setLength would shrink every name on this inode, including the installed sibling.
            replaceWithPrivatePrefix(assembled, valid)
        } else {
            beforeLocalWrite(assembled)
            RandomAccessFile(assembled, "rw").use { it.setLength(valid) }
        }
        val kept = if (valid == 0L) 0 else completedPartCount(target, ordered).coerceAtLeast(0)
        writePartCount(target, kept)
    }

    /** True when [file] is a hard link, including one seeded from the sibling install. */
    private fun sharesInode(file: File): Boolean {
        val sibling = seedFrom?.let { File(it, file.name) }
        if (sibling != null && sibling.isFile && sameFile(file, sibling)) return true
        return linkCount(file) > 1
    }

    private fun sameFile(left: File, right: File): Boolean =
        try {
            java.nio.file.Files.isSameFile(left.toPath(), right.toPath())
        } catch (_: IOException) {
            false
        }

    private fun linkCount(file: File): Int =
        try {
            (java.nio.file.Files.getAttribute(file.toPath(), "unix:nlink") as Number).toInt()
        } catch (_: Exception) {
            1
        }

    /**
     * Copies [valid] bytes onto a new inode, then drops the shared directory entry.
     * The sibling install keeps the bytes and length it had before repair.
     */
    private fun replaceWithPrivatePrefix(assembled: File, valid: Long) {
        val parent = assembled.parentFile ?: throw IOException("missing assembly directory")
        val copy = File(parent, assembled.name + ".private")
        if (copy.exists() && !copy.delete()) throw IOException("stale private prefix")
        beforeLocalWrite(copy)
        try {
            assembled.inputStream().use { input ->
                FileOutputStream(copy).use { output ->
                    val buffer = ByteArray(1024 * 1024)
                    var remaining = valid
                    while (remaining > 0L) {
                        val n = input.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
                        if (n < 0) throw IOException("short prefix")
                        output.write(buffer, 0, n)
                        remaining -= n
                    }
                }
            }
        } catch (error: IOException) {
            copy.delete()
            throw error
        }
        if (!assembled.delete()) {
            copy.delete()
            throw IOException("shared assembly is still linked")
        }
        if (!copy.renameTo(assembled)) {
            try {
                copy.copyTo(assembled, overwrite = false)
            } finally {
                copy.delete()
            }
        }
    }

    private fun writePartCount(target: String, count: Int) {
        beforeLocalWrite(partCountFile)
        val lines = partCountFile.takeIf { it.isFile }?.readLines().orEmpty()
            .filter { it.substringBefore('=') != target }
        partCountFile.writeText((lines + "$target=$count").joinToString("\n"))
    }

    private sealed interface ItemStep {
        data class Done(val bytes: Long) : ItemStep
        data object Paused : ItemStep
        data object Cancelled : ItemStep
        data class Failed(val problem: AmiPackProblem) : ItemStep
    }

    private class ControlStop(val cancel: Boolean) : RuntimeException()
    private class HtmlBody : RuntimeException()
    private class StorageFault(cause: IOException) : IOException(cause.message, cause)

    companion object {
        const val READY = "READY"
    }
}
