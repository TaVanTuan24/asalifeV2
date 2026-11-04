package io.github.tavantuan24.asalife.art

import androidx.compose.ui.graphics.ImageBitmap
import io.github.tavantuan24.asalife.resources.Res
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.concurrent.Volatile
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.jetbrains.compose.resources.decodeToImageBitmap

object SpriteImageCache {
    /**
     * Body, glasses, an effect, food, the idle/blink preload pair, and the strip
     * being swapped in can all be live together. Six entries evicts that set.
     */
    const val MAX_ENTRIES = 10

    private val cache = mutableMapOf<String, ImageBitmap>()
    private val order = ArrayDeque<String>()
    private val loading = mutableMapOf<String, CompletableDeferred<ImageBitmap>>()
    private val mutex = Mutex()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Volatile
    private var published: Map<String, ImageBitmap> = emptyMap()

    fun peek(name: String): ImageBitmap? = published[name]

    fun preload(name: String) {
        if (peek(name) != null) return
        // Robolectric worker threads do not see the Compose Android context.
        if (spriteLoadsBlockForTests()) return
        scope.launch {
            try {
                load(name)
            } catch (_: Throwable) {
                // The next frame loads this strip again if the preload missed.
            }
        }
    }

    @OptIn(ExperimentalResourceApi::class)
    suspend fun load(name: String): ImageBitmap {
        peek(name)?.let { return it }
        val (deferred, owner) = mutex.withLock {
            peek(name)?.let { return it }
            val existing = loading[name]
            if (existing != null) {
                existing to false
            } else {
                val created = CompletableDeferred<ImageBitmap>()
                loading[name] = created
                created to true
            }
        }
        if (owner) {
            try {
                val bitmap = if (spriteLoadsBlockForTests()) {
                    decode(name)
                } else {
                    withContext(Dispatchers.Default) { decode(name) }
                }
                mutex.withLock {
                    if (cache.put(name, bitmap) == null) order.addLast(name)
                    while (order.size > MAX_ENTRIES) cache.remove(order.removeFirst())
                    published = cache.toMap()
                }
                deferred.complete(bitmap)
                preloadCompanion(name)
            } catch (error: Throwable) {
                deferred.completeExceptionally(error)
                throw error
            } finally {
                mutex.withLock { loading.remove(name) }
            }
        }
        return deferred.await()
    }

    @OptIn(ExperimentalResourceApi::class)
    private suspend fun decode(name: String): ImageBitmap =
        Res.readBytes("drawable/$name.webp").decodeToImageBitmap()

    private fun preloadCompanion(name: String) {
        val next = when {
            "_idle_" in name -> name.replace("_idle_", "_blink_")
            "_blink_" in name -> name.replace("_blink_", "_idle_")
            else -> null
        }
        if (next != null) preload(next)
    }
}
