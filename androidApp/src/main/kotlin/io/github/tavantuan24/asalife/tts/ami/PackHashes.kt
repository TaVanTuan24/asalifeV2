package io.github.tavantuan24.asalife.tts.ami

import java.io.File
import java.io.InputStream
import java.security.MessageDigest

object PackHashes {
    fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input -> update(digest, input) }
        return digest.digest().toHex()
    }

    fun sha256(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(bytes)
        return digest.digest().toHex()
    }

    fun update(digest: MessageDigest, input: InputStream) {
        val buffer = ByteArray(1024 * 1024)
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            digest.update(buffer, 0, read)
        }
    }

    fun hex(bytes: ByteArray): String = bytes.toHex()

    fun ByteArray.toHex(): String {
        val out = CharArray(size * 2)
        val alphabet = "0123456789abcdef"
        for (index in indices) {
            val value = this[index].toInt() and 0xff
            out[index * 2] = alphabet[value ushr 4]
            out[index * 2 + 1] = alphabet[value and 0x0f]
        }
        return String(out)
    }
}

internal fun looksLikeHtml(prefix: ByteArray, mime: String?): Boolean {
    if (mime != null && mime.lowercase().contains("text/html")) return true
    val head = prefix.toString(Charsets.ISO_8859_1).trimStart().lowercase()
    return head.startsWith("<!doctype") ||
        head.startsWith("<html") ||
        head.startsWith("<head") ||
        head.startsWith("<body")
}
