package io.github.tavantuan24.asalife.tts.ami

import java.io.ByteArrayInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.ZipInputStream

data class NpyArray(
    val shape: IntArray,
    val floats: FloatArray,
)

object Npy {
    fun read(bytes: ByteArray): NpyArray {
        require(bytes.size > 10 && bytes[0] == 0x93.toByte()) { "not an npy array" }
        val major = bytes[6].toInt()
        val headerLen = if (major == 1) {
            ByteBuffer.wrap(bytes, 8, 2).order(ByteOrder.LITTLE_ENDIAN).short.toInt() and 0xffff
        } else {
            ByteBuffer.wrap(bytes, 8, 4).order(ByteOrder.LITTLE_ENDIAN).int
        }
        val headerStart = if (major == 1) 10 else 12
        val header = bytes.copyOfRange(headerStart, headerStart + headerLen).toString(Charsets.US_ASCII)
        val descr = Regex("'descr':\\s*'([^']+)'").find(header)?.groupValues?.get(1)
            ?: error("npy descr missing")
        val shapeText = Regex("'shape':\\s*\\(([^)]*)\\)").find(header)?.groupValues?.get(1).orEmpty()
        val shape = shapeText.split(',').mapNotNull { it.trim().toIntOrNull() }.toIntArray()
        val count = if (shape.isEmpty()) 1 else shape.fold(1) { acc, dim -> acc * dim }
        val data = ByteBuffer.wrap(bytes, headerStart + headerLen, bytes.size - headerStart - headerLen)
            .order(ByteOrder.LITTLE_ENDIAN)
        val floats = FloatArray(count)
        when (descr) {
            "<f4", "|f4" -> repeat(count) { floats[it] = data.float }
            "<f8" -> repeat(count) { floats[it] = data.double.toFloat() }
            else -> error("unsupported npy descr $descr")
        }
        return NpyArray(shape, floats)
    }

    fun readNpz(bytes: ByteArray): Map<String, NpyArray> {
        val out = LinkedHashMap<String, NpyArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (entry.name.endsWith(".npy")) {
                    out[entry.name.removeSuffix(".npy")] = read(zip.readBytes())
                }
            }
        }
        return out
    }
}
