package io.github.tavantuan24.asalife.tts.ami

import java.io.Closeable
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

interface PackTransport {
    /**
     * @param rangeEndInclusive when set, sends `Range: bytes=start-end` (inclusive).
     * Open-ended `bytes=start-` is used when this is null and [rangeStart] is positive,
     * and also when [rangeStart] is 0 with a non-null end (a bounded first slice).
     */
    fun open(url: String, rangeStart: Long, rangeEndInclusive: Long? = null): TransportBody

    /** Drops the connection blocked in a read. Default is a no-op for in-memory transports. */
    fun closeActive() {}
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

    override fun closeActive() {
        active.getAndSet(null)?.disconnect()
    }

    override fun open(url: String, rangeStart: Long, rangeEndInclusive: Long?): TransportBody {
        var current = url
        var redirects = 0
        while (redirects < 5) {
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
            active.set(connection)
            val status = try {
                connection.responseCode
            } catch (error: java.io.IOException) {
                if (active.get() === connection) active.compareAndSet(connection, null)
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
