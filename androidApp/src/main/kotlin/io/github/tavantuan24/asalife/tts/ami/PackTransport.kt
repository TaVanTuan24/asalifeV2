package io.github.tavantuan24.asalife.tts.ami

import java.io.Closeable
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

interface PackTransport {
    /**
     * @param rangeEndInclusive when set, sends a Range header (inclusive).
     * Open-ended bytes=start- is used when this is null and [rangeStart] is positive,
     * and also when [rangeStart] is 0 with a non-null end (a bounded first slice).
     */
    fun open(url: String, rangeStart: Long, rangeEndInclusive: Long? = null): TransportBody

    /** Drops the connection blocked in a read. Default is a no-op for in-memory transports. */
    fun closeActive() {}

    /**
     * Live Wi-Fi/cancel policy. Checked before every connection, including each redirect.
     * Default ignores it; [HttpPackTransport] does not.
     */
    fun bindPolicy(allowed: () -> Boolean) {}

    /** Snapshot of [closeActive] calls. The matching [open] must observe the same value. */
    fun arm(): Int = 0

    fun generation(): Int = 0
}

class TransportBody(
    val status: Int,
    val mime: String?,
    val body: InputStream,
    private val closeable: Closeable,
) : Closeable {
    override fun close() {
        runCatching { body.close() }
        runCatching { closeable.close() }
    }
}

/**
 * HTTP GET with Range resume. Redirects are followed manually so the Range
 * header is sent again. Callers must treat an HTML body as a Drive interstitial,
 * not as pack bytes.
 */
class HttpPackTransport : PackTransport {
    private val active = java.util.concurrent.atomic.AtomicReference<HttpURLConnection?>(null)
    private val policy = java.util.concurrent.atomic.AtomicReference<() -> Boolean>({ true })
    private val openedGeneration = java.util.concurrent.atomic.AtomicInteger(0)
    private val armedGeneration = java.util.concurrent.atomic.AtomicInteger(0)

    override fun bindPolicy(allowed: () -> Boolean) {
        policy.set(allowed)
    }

    override fun arm(): Int = openedGeneration.get().also { armedGeneration.set(it) }

    override fun generation(): Int = openedGeneration.get()

    override fun closeActive() {
        openedGeneration.incrementAndGet()
        active.getAndSet(null)?.disconnect()
    }

    private fun denied(): Boolean =
        armedGeneration.get() != openedGeneration.get() || !policy.get().invoke()

    override fun open(url: String, rangeStart: Long, rangeEndInclusive: Long?): TransportBody {
        var current = url
        var redirects = 0
        while (redirects < 5) {
            if (denied()) throw java.io.IOException("transfer denied")
            val connection = (URL(current).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 20_000
                readTimeout = 60_000
                setRequestProperty("Accept-Encoding", "identity")
                setRequestProperty("User-Agent", "AsaLife/0.1")
                val range = when {
                    rangeEndInclusive != null -> "bytes=$rangeStart-$rangeEndInclusive"
                    rangeStart > 0L -> "bytes=$rangeStart-"
                    else -> null
                }
                if (range != null) {
                    setRequestProperty("Range", range)
                }
            }
            if (denied()) {
                connection.disconnect()
                throw java.io.IOException("transfer denied")
            }
            active.set(connection)
            if (denied()) {
                active.compareAndSet(connection, null)
                connection.disconnect()
                throw java.io.IOException("transfer denied")
            }
            val status = try {
                connection.responseCode
            } catch (error: java.io.IOException) {
                if (active.get() === connection) active.compareAndSet(connection, null)
                if (denied()) throw java.io.IOException("transfer denied")
                throw error
            }
            if (status in 300..399) {
                val location = connection.getHeaderField("Location")
                if (active.get() === connection) active.compareAndSet(connection, null)
                connection.disconnect()
                if (location.isNullOrBlank()) {
                    throw java.io.IOException("redirect without location")
                }
                current = URL(URL(current), location).toString()
                redirects += 1
                continue
            }
            if (denied()) {
                if (active.get() === connection) active.compareAndSet(connection, null)
                connection.disconnect()
                throw java.io.IOException("transfer denied")
            }
            val stream = if (status >= 400) connection.errorStream else connection.inputStream
            return TransportBody(
                status = status,
                mime = connection.contentType,
                body = stream ?: java.io.ByteArrayInputStream(ByteArray(0)),
                closeable = Closeable {
                    if (active.get() === connection) active.compareAndSet(connection, null)
                    connection.disconnect()
                },
            )
        }
        throw java.io.IOException("too many redirects")
    }
}
