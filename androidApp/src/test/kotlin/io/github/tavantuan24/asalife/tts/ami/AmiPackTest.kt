package io.github.tavantuan24.asalife.tts.ami

import io.github.tavantuan24.asalife.feature.settings.AMI_PACK_HEADROOM_BYTES
import io.github.tavantuan24.asalife.feature.settings.AmiDownloadPhase
import io.github.tavantuan24.asalife.feature.settings.AmiPackProblem
import io.github.tavantuan24.asalife.feature.settings.AmiVoiceChoice
import io.github.tavantuan24.asalife.feature.settings.AmiVoiceQuality
import io.github.tavantuan24.asalife.feature.settings.canStartAmiDownload
import io.github.tavantuan24.asalife.feature.settings.effectiveAmiVoice
import java.io.ByteArrayInputStream
import java.io.Closeable
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import java.util.ArrayDeque
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.Collections
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import java.net.InetSocketAddress
import com.sun.net.httpserver.HttpServer
import kotlin.coroutines.CoroutineContext
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.cancel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Test

class AmiPackTest {
    @Test
    fun embeddedManifest_matchesPinnedPack() {
        val manifest = AmiPackManifestParser.parse(File("src/main/assets/ami/pack_manifest.json").readText())
        assertEquals("app_offline_pack_v1", manifest.version)
        assertEquals(520_663_442L, manifest.uploadBytes)
        assertEquals(497, manifest.approxMegabytes)
        assertTrue(manifest.urlTemplate.contains("{file_id}"))
        assertTrue(manifest.urlTemplate.startsWith("https://drive.usercontent.google.com/download"))
        val backbone = manifest.installedFiles.single { it.name == "vieneu_backbone_shared.data" }
        assertEquals("c7c072193db33d0542457e2612c7272c44c4279d1cafaf0aa4c379964911db2f", backbone.sha256)
        assertEquals(415_319_040L, backbone.size)
        val parts = manifest.items.filterIsInstance<PackWorkItem.Part>()
        assertEquals(listOf(1, 2, 3, 4, 5), parts.map { it.index })
        assertEquals(backbone.size, parts.sumOf { it.size })
        assertEquals(backbone.sha256, parts.first().assembledSha256)
        val tokenizer = manifest.items.filterIsInstance<PackWorkItem.Whole>().single { it.name == "tokenizer.json" }
        assertEquals("6cc6bcbe380b8c37bd9f2514e37c5dfa3e00e122c6e3125dae5c4afe48e39158", tokenizer.sha256)
        assertEquals(22_320L, tokenizer.size)
    }

    @Test
    fun voice_fallsBackToSystemUntilThePackIsVerified() {
        assertEquals(AmiVoiceChoice.SYSTEM, effectiveAmiVoice(AmiVoiceChoice.AMI, packReady = false))
        assertEquals(AmiVoiceChoice.AMI, effectiveAmiVoice(AmiVoiceChoice.AMI, packReady = true))
        assertEquals(AmiVoiceChoice.SYSTEM, effectiveAmiVoice(AmiVoiceChoice.SYSTEM, packReady = true))
        assertEquals(AmiPackProblem.WIFI, canStartAmiDownload(wifiOnly = true, onWifi = false, freeBytes = Long.MAX_VALUE, packBytes = 100))
        assertEquals(
            AmiPackProblem.SPACE,
            canStartAmiDownload(wifiOnly = false, onWifi = true, freeBytes = 1024, packBytes = 520_663_442L),
        )
        assertNull(canStartAmiDownload(wifiOnly = true, onWifi = true, freeBytes = Long.MAX_VALUE, packBytes = 100))
    }

    @Test
    fun install_reassemblesPartsAndResumesAfterPause() {
        val root = tempRoot()
        val partA = "aaaa".toByteArray()
        val partB = "bbbbbbbb".toByteArray()
        val whole = "hello-ami".toByteArray()
        val assembled = partA + partB
        val transport = MapTransport(
            mutableMapOf(
                "whole" to whole,
                "p1" to partA,
                "p2" to partB,
            ),
        )
        val manifest = manifestOf(whole = whole, partA = partA, partB = partB)
        val installer = PackInstaller(root, manifest, transport, urlFor = { id -> "https://pack.test/?id=$id" }, chunkBytes = 4)
        val control = DownloadControl()
        val paused = installer.install(control, onProgress = { done, _ ->
            if (done >= 4) control.pause = true
        })
        assertEquals(InstallResult.Paused, paused)
        assertFalse(installer.verifiedInstalled())
        assertTrue(installer.incomingBytes() > 0L)

        val resumed = installer.install(DownloadControl(), onProgress = { _, _ -> })
        assertEquals(InstallResult.Installed, resumed)
        assertTrue(installer.verifiedInstalled())
        val installed = File(root, "installed")
        assertEquals(whole.toList(), File(installed, "whole.bin").readBytes().toList())
        assertEquals(assembled.toList(), File(installed, "joined.bin").readBytes().toList())
        assertEquals(PackHashes.sha256(assembled), PackHashes.sha256(File(installed, "joined.bin")))
        assertFalse(File(installed, "joined.bin.part01").exists())
        assertEquals(manifest.version, File(installed, "READY").readText())
    }

    @Test
    fun htmlInterstitial_isAnErrorAndIsNotSavedAsBytes() {
        val root = tempRoot()
        val whole = "hello-ami".toByteArray()
        val transport = MapTransport(mutableMapOf("whole" to whole, "p1" to "aaaa".toByteArray(), "p2" to "bbbbbbbb".toByteArray()))
        transport.htmlIds = setOf("whole")
        val manifest = manifestOf(whole = whole, partA = "aaaa".toByteArray(), partB = "bbbbbbbb".toByteArray())
        val installer = PackInstaller(root, manifest, transport, urlFor = { id -> "https://pack.test/?id=$id" }, chunkBytes = 8)
        val result = installer.install(DownloadControl(), onProgress = { _, _ -> })
        assertEquals(InstallResult.Failed(AmiPackProblem.HTML_INTERSTITIAL), result)
        assertFalse(installer.verifiedInstalled())
        val saved = File(root, "incoming/whole.bin")
        if (saved.exists()) {
            val text = saved.readText()
            assertFalse(text.contains("<html"), text)
            assertFalse(text.contains("<!DOCTYPE"), text)
        }
    }

    @Test
    fun failedReplacement_keepsTheVerifiedPack() {
        val root = tempRoot()
        val whole = "hello-ami".toByteArray()
        val partA = "aaaa".toByteArray()
        val partB = "bbbbbbbb".toByteArray()
        val transport = MapTransport(mutableMapOf("whole" to whole, "p1" to partA, "p2" to partB))
        val manifest = manifestOf(whole, partA, partB)
        val installer = PackInstaller(root, manifest, transport, urlFor = { id -> "https://pack.test/?id=$id" })
        assertEquals(InstallResult.Installed, installer.install(DownloadControl(), onProgress = { _, _ -> }))
        val original = File(root, "installed/whole.bin").readBytes()
        transport.bytes["whole"] = ByteArray(whole.size) { 'x'.code.toByte() }
        val again = installer.install(DownloadControl(), onProgress = { _, _ -> })
        assertTrue(again is InstallResult.Failed)
        assertEquals(AmiPackProblem.HASH, (again as InstallResult.Failed).problem)
        assertTrue(installer.verifiedInstalled())
        assertEquals(original.toList(), File(root, "installed/whole.bin").readBytes().toList())
    }

    @Test
    fun httpTransport_resumesWithRangeAndRejectsHtml() {
        val payload = ByteArray(300) { it.toByte() }
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/file") { exchange ->
            val range = exchange.requestHeaders.getFirst("Range")
            val start = range?.substringAfter("bytes=")?.substringBefore("-")?.toIntOrNull() ?: 0
            val slice = payload.copyOfRange(start, payload.size)
            if (start > 0) {
                exchange.responseHeaders.add("Content-Type", "application/octet-stream")
                exchange.sendResponseHeaders(206, slice.size.toLong())
            } else {
                exchange.responseHeaders.add("Content-Type", "application/octet-stream")
                exchange.sendResponseHeaders(200, slice.size.toLong())
            }
            exchange.responseBody.use { it.write(slice) }
        }
        server.createContext("/html") { exchange ->
            val html = "<!DOCTYPE html><html><body>confirm</body></html>".toByteArray()
            exchange.responseHeaders.add("Content-Type", "text/html")
            exchange.sendResponseHeaders(200, html.size.toLong())
            exchange.responseBody.use { it.write(html) }
        }
        server.start()
        try {
            val port = server.address.port
            val transport = HttpPackTransport()
            transport.open("http://127.0.0.1:$port/file", 100).use { body ->
                assertEquals(206, body.status)
                assertTrue(body.mime.orEmpty().contains("octet-stream"))
                assertEquals(payload.size - 100, body.body.readBytes().size)
            }
            transport.open("http://127.0.0.1:$port/html", 0).use { body ->
                val bytes = body.body.readBytes()
                assertTrue(looksLikeHtml(bytes, body.mime))
            }
        } finally {
            server.stop(0)
        }
    }


    @Test
    fun redirect_doesNotRequestAfterDenial() {
        val hits = Collections.synchronizedList(ArrayList<String>())
        val allow = AtomicBoolean(true)
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.executor = Executors.newCachedThreadPool { runnable ->
            Thread(runnable).apply { isDaemon = true }
        }
        val transport = HttpPackTransport()
        server.createContext("/blocked") { exchange ->
            hits.add(exchange.requestURI.path)
            exchange.sendResponseHeaders(200, 0)
            exchange.close()
        }
        server.createContext("/whole") { exchange ->
            hits.add(exchange.requestURI.path)
            allow.set(false)
            exchange.responseHeaders.add("Location", "/whole-bytes")
            exchange.sendResponseHeaders(302, -1)
            exchange.close()
        }
        server.createContext("/whole-bytes") { exchange ->
            hits.add(exchange.requestURI.path)
            val body = "hello-ami".toByteArray()
            exchange.sendResponseHeaders(200, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        server.createContext("/hop") { exchange ->
            hits.add(exchange.requestURI.path)
            exchange.responseHeaders.add("Location", "/land")
            exchange.sendResponseHeaders(302, -1)
            exchange.close()
        }
        server.createContext("/land") { exchange ->
            hits.add(exchange.requestURI.path)
            val body = byteArrayOf(7)
            exchange.sendResponseHeaders(200, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        server.start()
        try {
            val base = "http://127.0.0.1:${server.address.port}"
            transport.arm()
            transport.closeActive()
            val blocked = runCatching { transport.open("$base/blocked", 0).close() }
            assertTrue(blocked.exceptionOrNull() is IOException)
            assertEquals(emptyList<String>(), hits.toList())

            transport.arm()
            transport.open("$base/hop", 0).use { body ->
                assertEquals(200, body.status)
                assertEquals(1, body.body.readBytes().size)
            }
            assertEquals(listOf("/hop", "/land"), hits.toList())

            hits.clear()
            allow.set(true)
            val whole = "hello-ami".toByteArray()
            val partA = "aaaa".toByteArray()
            val partB = "bbbbbbbb".toByteArray()
            val manifest = manifestOf(whole, partA, partB)
            val installer = PackInstaller(
                tempRoot(),
                manifest,
                transport,
                urlFor = { id -> "$base/$id" },
            )
            val paused = installer.install(
                DownloadControl(),
                onProgress = { _, _ -> },
                transferAllowed = { allow.get() },
            )
            assertEquals(InstallResult.Paused, paused)
            assertEquals(listOf("/whole"), hits.toList())
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun controller_keepsSystemVoiceUntilInstallAndBlocksWifi() {
        runBlocking {
            val whole = "hello-ami".toByteArray()
            val partA = "aaaa".toByteArray()
            val partB = "bbbbbbbb".toByteArray()
            val transport = MapTransport(mutableMapOf("whole" to whole, "p1" to partA, "p2" to partB))
            val manifest = manifestOf(whole, partA, partB)
            val prefs = MemoryAmiPrefs()
            var wifi = false
            val installer = PackInstaller(
                tempRoot(),
                manifest,
                transport,
                urlFor = { id -> "https://pack.test/?id=$id" },
            )
            val controller = AmiVoiceController(
                manifest = manifest,
                installer = installer,
                preferences = prefs,
                onWifi = { wifi },
                freeBytes = { Long.MAX_VALUE },
                showSourceField = true,
                scope = CoroutineScope(Dispatchers.Unconfined),
                dispatcher = Dispatchers.Unconfined,
            )
            controller.selectVoice(AmiVoiceChoice.AMI)
            assertEquals(AmiVoiceChoice.SYSTEM, controller.state.value.effectiveVoice)
            controller.startDownload()
            assertEquals(AmiPackProblem.WIFI, controller.state.value.problem)
            assertEquals(AmiDownloadPhase.FAILED, controller.state.value.phase)
            wifi = true
            controller.startDownload()
            assertEquals(AmiDownloadPhase.READY, controller.state.value.phase)
            assertTrue(controller.state.value.packReady)
            controller.selectVoice(AmiVoiceChoice.AMI)
            assertEquals(AmiVoiceChoice.AMI, controller.state.value.effectiveVoice)
            controller.deletePack()
            assertEquals(AmiVoiceChoice.SYSTEM, controller.state.value.effectiveVoice)
            assertFalse(controller.state.value.packReady)
        }
    }

    @Test
    fun fastManifest_changesOnlyTheDecodeGraph() {
        val v1 = AmiPackManifestParser.parse(File("src/main/assets/ami/pack_manifest.json").readText())
        val fast = AmiPackManifestParser.parse(File("src/main/assets/ami/pack_manifest_fast.json").readText())
        assertEquals("app_offline_pack_fast_int8_v1", fast.version)
        assertEquals(v1.urlTemplate, fast.urlTemplate)
        assertEquals(v1.installedFiles.map { it.name }, fast.installedFiles.map { it.name })
        val changed = fast.installedFiles.filter { file -> v1.installedFiles.none { it == file } }
        assertEquals(listOf("vieneu_decode_step.onnx"), changed.map { it.name })
        assertEquals(117_179_199L, changed.single().size)
        val decodeParts = fast.items.filterIsInstance<PackWorkItem.Part>().filter { it.ofName == "vieneu_decode_step.onnx" }
        assertEquals(listOf(1, 2), decodeParts.map { it.index })
        assertTrue(decodeParts.all { it.size < 100L * 1024L * 1024L })
        // The parts live in the stable fast_int8_v1 folder, not the earlier int8_test copy.
        assertEquals(listOf("1gcBbtVu6Vg18W4i-eb3Eh3jVk-PF5CQN", "1ODMxWSjbro-eAVbvCzIcBhgmblm_iknC"), decodeParts.map { it.fileId })
        val v1Ids = v1.items.map { it.fileId }.toSet()
        val newItems = fast.items.filter { it.fileId !in v1Ids }
        assertEquals(decodeParts.map { it.fileId }, newItems.map { it.fileId })
        assertFalse(File("src/debug/assets/ami/pack_manifest_int8_test.json").exists())
    }

    @Test
    fun installer_acceptsALegacyVersionWithTheSameFiles() {
        val whole = "hello-ami".toByteArray()
        val partA = "aaaa".toByteArray()
        val partB = "bbbbbbbb".toByteArray()
        val manifest = manifestOf(whole, partA, partB)
        val root = tempRoot()
        val transport = MapTransport(mutableMapOf("whole" to whole, "p1" to partA, "p2" to partB))
        val old = PackInstaller(root, manifest.copy(version = "int8-test"), transport, urlFor = { id -> "https://pack.test/?id=$id" })
        assertEquals(InstallResult.Installed, old.install(DownloadControl(), onProgress = { _, _ -> }))
        val renamed = manifest.copy(version = "fast-v1")
        assertFalse(PackInstaller(root, renamed, transport, urlFor = { it }).verifiedInstalled())
        assertTrue(PackInstaller(root, renamed, transport, urlFor = { it }, legacyVersions = setOf("int8-test")).verifiedInstalled())
    }

    @Test
    fun installer_seedsUnchangedFilesFromTheSiblingPack() {
        val whole = "hello-ami".toByteArray()
        val partA = "aaaa".toByteArray()
        val partB = "bbbbbbbb".toByteArray()
        val manifest = manifestOf(whole, partA, partB)
        val v1Root = tempRoot()
        val v1 = PackInstaller(v1Root, manifest, MapTransport(mutableMapOf("whole" to whole, "p1" to partA, "p2" to partB)), urlFor = { id -> "https://pack.test/?id=$id" })
        assertEquals(InstallResult.Installed, v1.install(DownloadControl(), onProgress = { _, _ -> }))
        val empty = MapTransport(mutableMapOf())
        val sibling = PackInstaller(tempRoot(), manifest, empty, urlFor = { id -> "https://pack.test/?id=$id" }, seedFrom = File(v1Root, "installed"))
        assertEquals(manifest.installedFiles.sumOf { it.size }, sibling.seedableBytes())
        assertEquals(InstallResult.Installed, sibling.install(DownloadControl(), onProgress = { _, _ -> }))
        assertTrue(sibling.verifiedInstalled())
        sibling.deleteAll()
        assertTrue(v1.verifiedInstalled())
        assertEquals(whole.toList(), File(v1Root, "installed/whole.bin").readBytes().toList())
    }

    @Test
    fun controller_choosesFastVoiceDownloadsOnlyTheDeltaAndCanDeleteIt() {
        runBlocking {
            val whole = "hello-ami".toByteArray()
            val partA = "aaaa".toByteArray()
            val partB = "bbbbbbbb".toByteArray()
            val fastWhole = "fast-ami!!".toByteArray()
            val manifest = manifestOf(whole, partA, partB)
            val transport = MapTransport(mutableMapOf("whole" to whole, "p1" to partA, "p2" to partB))
            val v1Root = tempRoot()
            val v1 = PackInstaller(v1Root, manifest, transport, urlFor = { id -> "https://pack.test/?id=$id" })
            val fastManifest = manifestWithChangedWhole(manifest, fastWhole)
            val fastTransport = MapTransport(mutableMapOf("fast" to fastWhole))
            val fastInstaller = PackInstaller(
                tempRoot(),
                fastManifest,
                fastTransport,
                urlFor = { id -> "https://pack.test/?id=$id" },
                seedFrom = File(v1Root, "installed"),
            )
            val prefs = MemoryAmiPrefs()
            var closed = 0
            val controller = AmiVoiceController(
                manifest = manifest,
                installer = v1,
                preferences = prefs,
                onWifi = { true },
                freeBytes = { Long.MAX_VALUE },
                showSourceField = false,
                scope = CoroutineScope(Dispatchers.Unconfined),
                dispatcher = Dispatchers.Unconfined,
                fastPack = AmiFastPack(fastManifest, fastInstaller),
                closeEngines = { closed += 1 },
            )
            controller.startDownload()
            controller.selectVoice(AmiVoiceChoice.AMI)
            val start = controller.state.value
            assertTrue(start.showQuality)
            assertEquals(AmiVoiceQuality.NATURAL, start.quality)
            assertFalse(start.fast.ready)
            assertEquals(fastWhole.size.toLong(), start.fast.bytesTotal)

            // Choosing fast before it is downloaded keeps Ami (natural) speaking.
            controller.selectQuality(AmiVoiceQuality.FAST)
            assertEquals(AmiVoiceQuality.FAST, prefs.quality)
            assertEquals(AmiVoiceChoice.AMI, controller.state.value.effectiveVoice)
            assertEquals(0, closed)

            controller.startFastDownload()
            val ready = controller.state.value
            assertTrue(ready.fast.ready)
            assertEquals(AmiDownloadPhase.READY, ready.fast.phase)
            assertTrue(ready.packReady)
            assertEquals(1, closed)
            assertEquals(listOf("fast"), fastTransport.requested.distinct())

            controller.deleteFastPack()
            assertFalse(controller.state.value.fast.ready)
            assertEquals(AmiVoiceQuality.NATURAL, prefs.quality)
            assertTrue(v1.verifiedInstalled())
            assertEquals(AmiVoiceChoice.AMI, controller.state.value.effectiveVoice)

            controller.selectQuality(AmiVoiceQuality.FAST)
            controller.startFastDownload()
            controller.deletePack()
            assertFalse(fastInstaller.verifiedInstalled())
            assertEquals(AmiVoiceQuality.NATURAL, prefs.quality)
            assertEquals(AmiVoiceChoice.SYSTEM, controller.state.value.effectiveVoice)
        }
    }

    @Test
    fun liveDrive_tokenizerMatchesManifest_andPartRangeReturnsOctetStream() {
        // Optional. verify.sh treats a JUnit skip as a failure, so CI (env unset) returns
        // without contacting Drive. Run with AMI_PACK_LIVE=1 to exercise the public folder.
        if (System.getenv("AMI_PACK_LIVE") != "1") return
        val manifest = AmiPackManifestParser.parse(File("src/main/assets/ami/pack_manifest.json").readText())
        val tokenizer = manifest.items.filterIsInstance<PackWorkItem.Whole>().single { it.name == "tokenizer.json" }
        val transport = HttpPackTransport()
        transport.open(manifest.urlFor(tokenizer.fileId), 0).use { body ->
            assertEquals(200, body.status)
            val bytes = body.body.readBytes()
            assertEquals(tokenizer.size, bytes.size.toLong())
            assertEquals(tokenizer.sha256, PackHashes.sha256(bytes))
        }
        val part = manifest.items.filterIsInstance<PackWorkItem.Part>().single { it.index == 1 }
        transport.open(manifest.urlFor(part.fileId), 0, 1_048_575).use { body ->
            assertEquals(206, body.status)
            assertTrue(body.mime.orEmpty().contains("octet-stream"), body.mime)
            assertEquals(1_048_576, body.body.readBytes().size)
        }
    }

    @Test
    fun assemblyWriteFailure_reportsFailedAndPreservesInstall() {
        assertStorageFailurePreservesThenRetries { it.name == "joined.bin" }
    }

    @Test
    fun partMetadataWriteFailure_reportsFailedAndPreservesInstall() {
        assertStorageFailurePreservesThenRetries { it.name == "backbone.parts" }
    }

    @Test
    fun readyMarkerWriteFailure_reportsFailedAndPreservesInstall() {
        assertStorageFailurePreservesThenRetries { it.name == "READY" }
    }

    @Test
    fun controller_installIoFailure_reportsFailedForNormalAndFastPacks() {
        runBlocking {
            val whole = "hello-ami".toByteArray()
            val partA = "aaaa".toByteArray()
            val partB = "bbbbbbbb".toByteArray()
            val fastWhole = "fast-ami!!".toByteArray()
            val manifest = manifestOf(whole, partA, partB)
            val v1Root = tempRoot()
            var failWrites = false
            val probe: (File) -> Unit = {
                if (failWrites) throw IOException("injected write failure")
            }
            val v1 = PackInstaller(
                v1Root,
                manifest,
                MapTransport(mutableMapOf("whole" to whole, "p1" to partA, "p2" to partB)),
                urlFor = { id -> "https://pack.test/?id=$id" },
                beforeLocalWrite = probe,
            )
            val fastManifest = manifestWithChangedWhole(manifest, fastWhole)
            val fastRoot = tempRoot()
            val fastInstaller = PackInstaller(
                fastRoot,
                fastManifest,
                MapTransport(mutableMapOf("fast" to fastWhole)),
                urlFor = { id -> "https://pack.test/?id=$id" },
                seedFrom = File(v1Root, "installed"),
                beforeLocalWrite = probe,
            )
            var crashed: Throwable? = null
            val controller = AmiVoiceController(
                manifest = manifest,
                installer = v1,
                preferences = MemoryAmiPrefs(),
                onWifi = { true },
                freeBytes = { Long.MAX_VALUE },
                showSourceField = false,
                scope = CoroutineScope(
                    SupervisorJob() + Dispatchers.Unconfined + CoroutineExceptionHandler { _, error ->
                        crashed = error
                    },
                ),
                dispatcher = Dispatchers.Unconfined,
                fastPack = AmiFastPack(fastManifest, fastInstaller),
                closeEngines = {},
            )
            controller.startDownload()
            controller.selectVoice(AmiVoiceChoice.AMI)
            controller.startFastDownload()
            val v1Bytes = installedFiles(v1Root)
            val fastBytes = installedFiles(fastRoot)
            assertTrue(controller.state.value.packReady)
            assertTrue(controller.state.value.fast.ready)
            assertEquals(AmiVoiceChoice.AMI, controller.state.value.effectiveVoice)

            failWrites = true
            controller.startDownload()
            val failed = controller.state.value
            assertEquals(AmiDownloadPhase.FAILED, failed.phase)
            assertEquals(AmiPackProblem.STORAGE, failed.problem)
            assertTrue(failed.packReady)
            assertEquals(AmiVoiceChoice.AMI, failed.effectiveVoice)
            assertEquals(v1Bytes, installedFiles(v1Root))
            assertTrue(File(v1Root, "installed/READY").isFile)
            assertFalse(File(v1Root, "installed.bak").exists())
            controller.selectVoice(AmiVoiceChoice.AMI)
            assertEquals(AmiVoiceChoice.AMI, controller.state.value.effectiveVoice)

            controller.startFastDownload()
            val fastFailed = controller.state.value
            assertEquals(AmiDownloadPhase.FAILED, fastFailed.fast.phase)
            assertEquals(AmiPackProblem.STORAGE, fastFailed.fast.problem)
            assertTrue(fastFailed.fast.ready)
            assertTrue(fastFailed.packReady)
            assertEquals(AmiVoiceChoice.AMI, fastFailed.effectiveVoice)
            assertEquals(v1Bytes, installedFiles(v1Root))
            assertEquals(fastBytes, installedFiles(fastRoot))
            assertTrue(File(fastRoot, "installed/READY").isFile)
            check(crashed == null) { crashed!!.stackTraceToString() }

            failWrites = false
            controller.startDownload()
            assertEquals(AmiDownloadPhase.READY, controller.state.value.phase)
            assertEquals(null, controller.state.value.problem)
            controller.startFastDownload()
            assertEquals(AmiDownloadPhase.READY, controller.state.value.fast.phase)
            assertEquals(null, controller.state.value.fast.problem)
            assertEquals(v1Bytes, installedFiles(v1Root))
            assertEquals(fastBytes, installedFiles(fastRoot))
            assertTrue(v1.verifiedInstalled())
            assertTrue(fastInstaller.verifiedInstalled())
        }
    }

    @Test
    fun postSwapMarkerReadFailure_restoresOldPackAndReclaimsReplacement() {
        val root = tempRoot()
        val whole = "hello-ami".toByteArray()
        val partA = "aaaa".toByteArray()
        val partB = "bbbbbbbb".toByteArray()
        val manifest = manifestOf(whole, partA, partB)
        val transport = MapTransport(mutableMapOf("whole" to whole, "p1" to partA, "p2" to partB))
        var failInstalledMarker = false
        val installer = PackInstaller(
            root,
            manifest,
            transport,
            urlFor = { id -> "https://pack.test/?id=$id" },
            beforeLocalRead = { file ->
                if (failInstalledMarker && file.name == "READY" && file.parentFile?.name == "installed") {
                    failInstalledMarker = false
                    throw IOException("marker unreadable")
                }
            },
        )
        assertEquals(InstallResult.Installed, installer.install(DownloadControl(), onProgress = { _, _ -> }))
        val before = installedFiles(root)
        failInstalledMarker = true
        assertEquals(
            InstallResult.Failed(AmiPackProblem.STORAGE),
            installer.install(DownloadControl(), onProgress = { _, _ -> }),
        )
        assertEquals(before, installedFiles(root))
        assertTrue(installer.verifiedInstalled())
        assertFalse(File(root, "incoming.bad").exists())
        assertFalse(File(root, "installed.bak").exists())
        assertFalse(File(root, "incoming/READY").exists())
        assertEquals(whole.toList(), File(root, "incoming/whole.bin").readBytes().toList())
        assertEquals((partA + partB).toList(), File(root, "incoming/joined.bin").readBytes().toList())
        val calls = transport.requested.size
        assertEquals(InstallResult.Installed, installer.install(DownloadControl(), onProgress = { _, _ -> }))
        assertEquals(calls, transport.requested.size)
        assertFalse(File(root, "incoming.bad").exists())
        assertTrue(installer.verifiedInstalled())
        File(root, "incoming.bad").mkdirs()
        File(root, "incoming.bad/whole.bin").writeBytes(whole)
        installer.deleteAll()
        assertFalse(File(root, "incoming").exists())
        assertFalse(File(root, "incoming.bad").exists())
        assertFalse(File(root, "installed").exists())
        assertFalse(File(root, "installed.bak").exists())
    }

    @Test
    fun localOutputFailure_reportsStorageNotNetwork() {
        val root = tempRoot()
        val whole = "hello-ami".toByteArray()
        val partA = "aaaa".toByteArray()
        val partB = "bbbbbbbb".toByteArray()
        val manifest = manifestOf(whole, partA, partB)
        val transport = MapTransport(mutableMapOf("whole" to whole, "p1" to partA, "p2" to partB))
        val installer = PackInstaller(root, manifest, transport, urlFor = { id -> "https://pack.test/?id=$id" })
        assertEquals(InstallResult.Installed, installer.install(DownloadControl(), onProgress = { _, _ -> }))
        val before = installedFiles(root)
        val calls = transport.requested.size
        // A directory where whole.bin must be a file fails the output open on every host.
        // A symlink to /dev/full needs symlink privileges and does not exist on Windows.
        assertTrue(File(root, "incoming/whole.bin").mkdirs())
        assertEquals(
            InstallResult.Failed(AmiPackProblem.STORAGE),
            installer.install(DownloadControl(), onProgress = { _, _ -> }),
        )
        assertEquals(calls + 1, transport.requested.size)
        assertEquals("whole", transport.requested.last())
        assertEquals(before, installedFiles(root))
        assertTrue(installer.verifiedInstalled())
    }

    @Test
    fun checksumReadFailure_reportsStorageNotNetwork() {
        val root = tempRoot()
        val whole = "hello-ami".toByteArray()
        val partA = "aaaa".toByteArray()
        val partB = "bbbbbbbb".toByteArray()
        val manifest = manifestOf(whole, partA, partB)
        val transport = MapTransport(mutableMapOf("whole" to whole, "p1" to partA, "p2" to partB))
        var failChecksum = false
        val installer = PackInstaller(
            root,
            manifest,
            transport,
            urlFor = { id -> "https://pack.test/?id=$id" },
            beforeLocalRead = { file ->
                if (failChecksum && file.name == "whole.bin") throw IOException("checksum unreadable")
            },
        )
        assertEquals(InstallResult.Installed, installer.install(DownloadControl(), onProgress = { _, _ -> }))
        val before = installedFiles(root)
        val calls = transport.requested.size
        failChecksum = true
        assertEquals(
            InstallResult.Failed(AmiPackProblem.STORAGE),
            installer.install(DownloadControl(), onProgress = { _, _ -> }),
        )
        assertEquals(calls + 1, transport.requested.size)
        assertEquals("whole", transport.requested.last())
        assertEquals(before, installedFiles(root))
        assertTrue(installer.verifiedInstalled())
        assertFalse(File(root, "installed.bak").exists())
    }

    @Test
    fun transportFailure_reportsNetwork() {
        val root = tempRoot()
        val whole = "hello-ami".toByteArray()
        val partA = "aaaa".toByteArray()
        val partB = "bbbbbbbb".toByteArray()
        val manifest = manifestOf(whole, partA, partB)
        val transport = MapTransport(mutableMapOf("whole" to whole, "p1" to partA, "p2" to partB))
        val installer = PackInstaller(root, manifest, transport, urlFor = { id -> "https://pack.test/?id=$id" })
        assertEquals(InstallResult.Installed, installer.install(DownloadControl(), onProgress = { _, _ -> }))
        val before = installedFiles(root)
        val calls = transport.requested.size
        transport.networkIds = setOf("whole")
        assertEquals(
            InstallResult.Failed(AmiPackProblem.NETWORK),
            installer.install(DownloadControl(), onProgress = { _, _ -> }),
        )
        assertEquals(calls + 3, transport.requested.size)
        assertEquals(before, installedFiles(root))
        assertTrue(installer.verifiedInstalled())
    }

    @Test
    fun controller_persistentMarkerRead_skipsPreloadAndKeepsStorageFailure() {
        runBlocking {
            val whole = "hello-ami".toByteArray()
            val partA = "aaaa".toByteArray()
            val partB = "bbbbbbbb".toByteArray()
            val manifest = manifestOf(whole, partA, partB)
            val root = tempRoot()
            var blockMarker = false
            val installer = PackInstaller(
                root,
                manifest,
                MapTransport(mutableMapOf("whole" to whole, "p1" to partA, "p2" to partB)),
                urlFor = { id -> "https://pack.test/?id=$id" },
                beforeLocalRead = { file ->
                    if (blockMarker && file.name == "READY" && file.parentFile?.name == "installed") {
                        throw IOException("marker unreadable")
                    }
                },
            )
            assertEquals(InstallResult.Installed, installer.install(DownloadControl(), onProgress = { _, _ -> }))
            // Taken before the fault: every faulted call below must leave these bytes and the version marker alone.
            val installedBefore = installedFiles(root)
            assertTrue(installedBefore.any { it.first == "READY" })
            val prefs = MemoryAmiPrefs()
            prefs.voice = AmiVoiceChoice.AMI
            var preloads = 0
            var crashed: Throwable? = null
            blockMarker = true
            val controller = AmiVoiceController(
                manifest = manifest,
                installer = installer,
                preferences = prefs,
                onWifi = { true },
                freeBytes = { Long.MAX_VALUE },
                showSourceField = false,
                preloadRun = { preloads += 1 },
                scope = CoroutineScope(
                    SupervisorJob() + Dispatchers.Unconfined + CoroutineExceptionHandler { _, error ->
                        crashed = error
                    },
                ),
                dispatcher = Dispatchers.Unconfined,
            )
            assertEquals(AmiDownloadPhase.FAILED, controller.state.value.phase)
            assertEquals(AmiPackProblem.STORAGE, controller.state.value.problem)
            assertEquals(AmiVoiceChoice.AMI, prefs.voice)
            assertEquals(installedBefore, installedFiles(root))
            try {
                controller.preloadIfSelected()
                assertEquals(installedBefore, installedFiles(root))
                controller.selectVoice(AmiVoiceChoice.AMI)
                assertEquals(installedBefore, installedFiles(root))
            } catch (error: Throwable) {
                crashed = error
            }
            check(crashed == null) { crashed!!.stackTraceToString() }
            assertEquals(0, preloads)
            assertEquals(AmiDownloadPhase.FAILED, controller.state.value.phase)
            assertEquals(AmiPackProblem.STORAGE, controller.state.value.problem)
            assertEquals(AmiVoiceChoice.AMI, prefs.voice)
            assertEquals(installedBefore, installedFiles(root))
            blockMarker = false
            assertEquals(installedBefore, installedFiles(root))
            assertTrue(installer.verifiedInstalled())
        }
    }

    @Test
    fun zeroByteNormalPause_keepsResumeAfterWifiRecoveryAndPolicyChange() {
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val opens = AtomicInteger()
        val transport = object : PackTransport {
            override fun closeActive() {
                release.countDown()
            }

            override fun open(url: String, rangeStart: Long, rangeEndInclusive: Long?): TransportBody {
                opens.incrementAndGet()
                val stream = object : InputStream() {
                    override fun read(): Int {
                        val one = ByteArray(1)
                        val n = read(one, 0, 1)
                        return if (n < 0) -1 else one[0].toInt() and 0xff
                    }

                    override fun read(b: ByteArray, off: Int, len: Int): Int {
                        entered.countDown()
                        if (!release.await(5, TimeUnit.SECONDS)) throw IOException("timed out")
                        throw IOException("closed")
                    }
                }
                return TransportBody(200, "application/octet-stream", stream, Closeable { release.countDown() })
            }
        }
        val manifest = manifestOf("hello-ami".toByteArray(), "aaaa".toByteArray(), "bbbbbbbb".toByteArray())
        val installer = PackInstaller(tempRoot(), manifest, transport, urlFor = { id -> "https://pack.test/?id=$id" })
        val executor = Executors.newSingleThreadExecutor()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        var wifi = true
        var callback: ((Boolean) -> Unit)? = null
        try {
            val prefs = MemoryAmiPrefs()
            prefs.wifiOnly = true
            val controller = AmiVoiceController(
                manifest = manifest,
                installer = installer,
                preferences = prefs,
                onWifi = { wifi },
                freeBytes = { Long.MAX_VALUE },
                showSourceField = false,
                scope = scope,
                dispatcher = executor.asCoroutineDispatcher(),
                watchNetwork = { onChange ->
                    callback = onChange
                    AutoCloseable { }
                },
            )
            controller.startDownload()
            assertTrue(entered.await(5, TimeUnit.SECONDS))
            // Wi-Fi drops before the first byte arrives: the transfer pauses with nothing on disk.
            wifi = false
            checkNotNull(callback).invoke(false)
            runBlocking {
                withTimeout(5_000) {
                    controller.state.first { it.phase == AmiDownloadPhase.PAUSED && it.problem == AmiPackProblem.WIFI }
                }
            }
            assertEquals(0L, installer.incomingBytes())
            // The job finishes on the executor right after publishing PAUSED; let it end before the callback.
            executor.submit { }.get(5, TimeUnit.SECONDS)

            wifi = true
            checkNotNull(callback).invoke(true)
            assertEquals(AmiDownloadPhase.PAUSED, controller.state.value.phase)
            assertEquals(null, controller.state.value.problem)

            wifi = false
            controller.setWifiOnly(false)
            assertEquals(AmiDownloadPhase.PAUSED, controller.state.value.phase)
            assertEquals(null, controller.state.value.problem)
            controller.setWifiOnly(true)
            assertEquals(AmiDownloadPhase.PAUSED, controller.state.value.phase)
            assertEquals(AmiPackProblem.WIFI, controller.state.value.problem)

            // Resume while still blocked keeps the paused, resumable state; nothing restarts by itself.
            controller.resumeDownload()
            runBlocking {
                withTimeout(5_000) {
                    controller.state.first { it.phase == AmiDownloadPhase.PAUSED && it.problem == AmiPackProblem.WIFI }
                }
            }
            executor.submit { }.get(5, TimeUnit.SECONDS)
            assertEquals(1, opens.get())

            controller.cancelDownload()
            runBlocking { withTimeout(5_000) { controller.state.first { it.phase == AmiDownloadPhase.IDLE } } }
            controller.setWifiOnly(false)
            assertEquals(AmiDownloadPhase.IDLE, controller.state.value.phase)
            assertEquals(1, opens.get())
        } finally {
            release.countDown()
            scope.cancel()
            executor.shutdownNow()
        }
    }

    @Test
    fun normalAndFastGate_wifiRecoveryDuringProjection_usesLatestConnectivity() {
        runBlocking {
            val whole = "hello-ami".toByteArray()
            val partA = "aaaa".toByteArray()
            val partB = "bbbbbbbb".toByteArray()
            val fastWhole = "fast-ami!!".toByteArray()
            val manifest = manifestOf(whole, partA, partB)
            val fastManifest = manifestWithChangedWhole(manifest, fastWhole)
            var wifi = false
            // Wi-Fi comes back while retained files are being hashed.
            val installer = PackInstaller(
                tempRoot(),
                manifest,
                MapTransport(mutableMapOf("whole" to whole, "p1" to partA, "p2" to partB)),
                urlFor = { id -> "https://pack.test/?id=$id" },
                beforeProjection = { wifi = true },
            )
            val fastInstaller = PackInstaller(
                tempRoot(),
                fastManifest,
                MapTransport(mutableMapOf("fast" to fastWhole, "p1" to partA, "p2" to partB)),
                urlFor = { id -> "https://pack.test/?id=$id" },
                beforeProjection = { wifi = true },
            )
            val prefs = MemoryAmiPrefs()
            prefs.wifiOnly = true
            val controller = AmiVoiceController(
                manifest = manifest,
                installer = installer,
                preferences = prefs,
                onWifi = { wifi },
                freeBytes = { Long.MAX_VALUE },
                showSourceField = false,
                scope = CoroutineScope(Dispatchers.Unconfined),
                dispatcher = Dispatchers.Unconfined,
                fastPack = AmiFastPack(fastManifest, fastInstaller),
                closeEngines = {},
            )
            controller.startDownload()
            assertEquals(AmiDownloadPhase.READY, controller.state.value.phase)
            assertEquals(null, controller.state.value.problem)
            assertTrue(installer.verifiedInstalled())

            wifi = false
            controller.startFastDownload()
            assertTrue(controller.state.value.fast.ready)
            assertEquals(null, controller.state.value.fast.problem)
            assertTrue(fastInstaller.verifiedInstalled())
        }
    }

    @Test
    fun controller_failedReplacement_keepsRetryUntilRetryCancelOrDelete() {
        runBlocking {
            val whole = "hello-ami".toByteArray()
            val partA = "aaaa".toByteArray()
            val partB = "bbbbbbbb".toByteArray()
            val manifest = manifestOf(whole, partA, partB)
            val root = tempRoot()
            var failWrites = false
            val installer = PackInstaller(
                root,
                manifest,
                MapTransport(mutableMapOf("whole" to whole, "p1" to partA, "p2" to partB)),
                urlFor = { id -> "https://pack.test/?id=$id" },
                beforeLocalWrite = { if (failWrites) throw IOException("injected write failure") },
            )
            val prefs = MemoryAmiPrefs()
            val controller = AmiVoiceController(
                manifest = manifest,
                installer = installer,
                preferences = prefs,
                onWifi = { true },
                freeBytes = { Long.MAX_VALUE },
                showSourceField = true,
                scope = CoroutineScope(Dispatchers.Unconfined),
                dispatcher = Dispatchers.Unconfined,
            )
            controller.startDownload()
            controller.selectVoice(AmiVoiceChoice.AMI)
            val before = installedFiles(root)
            failWrites = true
            controller.startDownload()

            fun assertRetry() {
                val state = controller.state.value
                assertEquals(AmiDownloadPhase.FAILED, state.phase)
                assertEquals(AmiPackProblem.STORAGE, state.problem)
                assertTrue(state.packReady)
                assertEquals(AmiVoiceChoice.AMI, state.effectiveVoice)
                assertEquals(before, installedFiles(root))
            }
            assertRetry()
            controller.setWifiOnly(false)
            assertEquals(false, controller.state.value.wifiOnly)
            assertRetry()
            controller.selectVoice(AmiVoiceChoice.AMI)
            assertRetry()
            controller.setSourceTemplate("https://example.test/{file_id}")
            assertEquals("https://example.test/{file_id}", controller.state.value.sourceTemplate)
            assertEquals(false, controller.state.value.wifiOnly)
            assertRetry()

            failWrites = false
            controller.startDownload()
            assertEquals(AmiDownloadPhase.READY, controller.state.value.phase)
            assertEquals(null, controller.state.value.problem)
            assertEquals(before, installedFiles(root))

            failWrites = true
            controller.startDownload()
            assertRetry()
            controller.cancelDownload()
            assertEquals(AmiDownloadPhase.READY, controller.state.value.phase)
            assertEquals(null, controller.state.value.problem)
            assertEquals(AmiVoiceChoice.AMI, controller.state.value.effectiveVoice)
            assertEquals(before, installedFiles(root))

            controller.startDownload()
            assertRetry()
            controller.deletePack()
            assertEquals(AmiDownloadPhase.IDLE, controller.state.value.phase)
            assertEquals(null, controller.state.value.problem)
            assertFalse(controller.state.value.packReady)
            assertEquals(AmiVoiceChoice.SYSTEM, controller.state.value.effectiveVoice)
        }
    }

    @Test
    fun resume_requiresOnlyRemainingSpace() {
        runBlocking {
            val root = tempRoot()
            val whole = "hello-ami".toByteArray()
            val partA = "aaaa".toByteArray()
            val partB = "bbbbbbbb".toByteArray()
            val manifest = manifestOf(whole, partA, partB)
            val installer = PackInstaller(
                root,
                manifest,
                MapTransport(mutableMapOf("whole" to whole, "p1" to partA, "p2" to partB)),
                urlFor = { id -> "https://pack.test/?id=$id" },
            )
            val control = DownloadControl()
            val paused = installer.install(control, onProgress = { done, _ ->
                if (done >= whole.size) control.pause = true
            })
            assertEquals(InstallResult.Paused, paused)
            val content = installer.remainingContentBytes()
            assertEquals(manifest.uploadBytes - whole.size, content)
            val peak = installer.remainingPeakBytes()
            assertEquals(content + AMI_PACK_HEADROOM_BYTES, peak)
            assertTrue(peak < manifest.uploadBytes + AMI_PACK_HEADROOM_BYTES)
            var free = peak - 1
            val controller = AmiVoiceController(
                manifest = manifest,
                installer = installer,
                preferences = MemoryAmiPrefs(),
                onWifi = { true },
                freeBytes = { free },
                showSourceField = false,
                scope = CoroutineScope(Dispatchers.Unconfined),
                dispatcher = Dispatchers.Unconfined,
            )
            controller.startDownload()
            assertEquals(AmiPackProblem.SPACE, controller.state.value.problem)
            assertEquals(AmiDownloadPhase.FAILED, controller.state.value.phase)
            assertEquals(whole.toList(), File(root, "incoming/whole.bin").readBytes().toList())
            free = peak
            controller.startDownload()
            assertEquals(AmiDownloadPhase.READY, controller.state.value.phase)
            assertTrue(installer.verifiedInstalled())
        }
    }

    @Test
    fun corruptIncoming_isNotCreditedAsRemainingSpace() {
        val root = tempRoot()
        val whole = "hello-ami".toByteArray()
        val partA = "aaaa".toByteArray()
        val partB = "bbbbbbbb".toByteArray()
        val manifest = manifestOf(whole, partA, partB)
        val installer = PackInstaller(
            root,
            manifest,
            MapTransport(mutableMapOf()),
            urlFor = { id -> "https://pack.test/?id=$id" },
        )
        assertEquals(manifest.uploadBytes, installer.remainingContentBytes())
        File(root, "incoming").mkdirs()
        File(root, "incoming/whole.bin").writeBytes(ByteArray(whole.size + 32))
        File(root, "incoming/joined.bin").writeBytes(byteArrayOf(1, 2, 3))
        assertEquals(manifest.uploadBytes, installer.remainingContentBytes())
        File(root, "incoming/joined.bin").writeBytes(partA)
        File(root, "incoming/joined.bin.part01").writeBytes(partA)
        assertEquals(manifest.uploadBytes - partA.size, installer.remainingContentBytes())
    }


    @Test
    fun checksumInvalid_isNotCreditedAndCannotBypassSpace() {
        runBlocking {
            val root = tempRoot()
            val whole = "hello-ami".toByteArray()
            val partA = "aaaa".toByteArray()
            val partB = "bbbbbbbb".toByteArray()
            val manifest = manifestOf(whole, partA, partB)
            val transport = MapTransport(mutableMapOf("whole" to whole, "p1" to partA, "p2" to partB))
            val installer = PackInstaller(
                root,
                manifest,
                transport,
                urlFor = { id -> "https://pack.test/?id=$id" },
            )
            val incoming = File(root, "incoming")
            incoming.mkdirs()
            File(incoming, "whole.bin").writeBytes(whole.copyOf(4))
            assertEquals(manifest.uploadBytes - 4, installer.remainingContentBytes())

            val badWhole = whole.copyOf().also { it[0] = (it[0].toInt() + 1).toByte() }
            File(incoming, "whole.bin").writeBytes(badWhole)
            assertEquals(manifest.uploadBytes, installer.remainingContentBytes())

            File(incoming, "whole.bin").delete()
            File(incoming, "joined.bin.part01").writeBytes(ByteArray(partA.size) { 1 })
            assertEquals(manifest.uploadBytes, installer.remainingContentBytes())
            File(incoming, "joined.bin.part01").writeBytes(partA)
            assertEquals(manifest.uploadBytes - partA.size, installer.remainingContentBytes())

            File(incoming, "joined.bin.part01").delete()
            File(incoming, "joined.bin").writeBytes(ByteArray(partA.size) { 2 })
            assertEquals(manifest.uploadBytes, installer.remainingContentBytes())
            File(incoming, "joined.bin").writeBytes(partA + ByteArray(partB.size) { 3 })
            assertEquals(manifest.uploadBytes, installer.remainingContentBytes())
            File(incoming, "joined.bin").writeBytes(partA)
            assertEquals(manifest.uploadBytes - partA.size, installer.remainingContentBytes())
            File(incoming, "joined.bin").writeBytes(partA + partB)
            assertEquals(manifest.uploadBytes - (partA.size + partB.size), installer.remainingContentBytes())

            File(incoming, "joined.bin").delete()
            File(incoming, "whole.bin").writeBytes(badWhole)
            val free = manifest.uploadBytes - whole.size + AMI_PACK_HEADROOM_BYTES
            val controller = AmiVoiceController(
                manifest = manifest,
                installer = installer,
                preferences = MemoryAmiPrefs(),
                onWifi = { true },
                freeBytes = { free },
                showSourceField = false,
                scope = CoroutineScope(Dispatchers.Unconfined),
                dispatcher = Dispatchers.Unconfined,
            )
            controller.startDownload()
            assertEquals(AmiPackProblem.SPACE, controller.state.value.problem)
            assertEquals(AmiDownloadPhase.FAILED, controller.state.value.phase)
            assertEquals(emptyList<String>(), transport.requested.toList())
            assertEquals(badWhole.toList(), File(incoming, "whole.bin").readBytes().toList())
        }
    }

    @Test
    fun replacement_budgetPreservesOldPackAndAssemblyHeadroom() {
        runBlocking {
            val root = tempRoot()
            val whole = "hello-ami".toByteArray()
            val partA = "aaaa".toByteArray()
            val partB = "bbbbbbbb".toByteArray()
            val manifest = manifestOf(whole, partA, partB)
            val installer = PackInstaller(
                root,
                manifest,
                MapTransport(mutableMapOf("whole" to whole, "p1" to partA, "p2" to partB)),
                urlFor = { id -> "https://pack.test/?id=$id" },
            )
            assertEquals(InstallResult.Installed, installer.install(DownloadControl(), onProgress = { _, _ -> }))
            val before = installedFiles(root)
            val peak = installer.remainingPeakBytes()
            assertEquals(manifest.uploadBytes + AMI_PACK_HEADROOM_BYTES, peak)
            val controller = AmiVoiceController(
                manifest = manifest,
                installer = installer,
                preferences = MemoryAmiPrefs(),
                onWifi = { true },
                freeBytes = { peak - 1 },
                showSourceField = false,
                scope = CoroutineScope(Dispatchers.Unconfined),
                dispatcher = Dispatchers.Unconfined,
            )
            controller.startDownload()
            assertEquals(AmiPackProblem.SPACE, controller.state.value.problem)
            assertEquals(before, installedFiles(root))
            val seed = File(root, "installed")
            val linked = PackInstaller(
                tempRoot(),
                manifest,
                MapTransport(mutableMapOf()),
                urlFor = { id -> "https://pack.test/?id=$id" },
                seedFrom = seed,
                allowHardLink = true,
            )
            assertEquals(AMI_PACK_HEADROOM_BYTES, linked.remainingPeakBytes())
            val copied = PackInstaller(
                tempRoot(),
                manifest,
                MapTransport(mutableMapOf()),
                urlFor = { id -> "https://pack.test/?id=$id" },
                seedFrom = seed,
                allowHardLink = false,
            )
            assertEquals(manifest.uploadBytes + AMI_PACK_HEADROOM_BYTES, copied.remainingPeakBytes())
            assertEquals(before, installedFiles(root))
        }
    }

    @Test
    fun wifiLoss_pausesBeforeNextRequest() {
        runBlocking {
            val whole = "hello-ami".toByteArray()
            val partA = "aaaa".toByteArray()
            val partB = "bbbbbbbb".toByteArray()
            var onWifi = true
            val requested = ArrayList<String>()
            val transport = object : PackTransport {
                override fun open(url: String, rangeStart: Long, rangeEndInclusive: Long?): TransportBody {
                    val id = url.substringAfter("id=").substringBefore("&")
                    requested += id
                    if (!onWifi) throw IOException("request $id while wifi is down")
                    val data = when (id) {
                        "whole" -> whole
                        "p1" -> partA
                        "p2" -> partB
                        else -> throw IOException(id)
                    }
                    val from = rangeStart.toInt().coerceIn(0, data.size)
                    val slice = data.copyOfRange(from, data.size)
                    val status = if (rangeStart > 0L) 206 else 200
                    return TransportBody(
                        status,
                        "application/octet-stream",
                        ByteArrayInputStream(slice),
                        Closeable { if (id == "whole") onWifi = false },
                    )
                }
            }
            val manifest = manifestOf(whole, partA, partB)
            val root = tempRoot()
            val installer = PackInstaller(root, manifest, transport, urlFor = { id -> "https://pack.test/?id=$id" })
            val controller = AmiVoiceController(
                manifest = manifest,
                installer = installer,
                preferences = MemoryAmiPrefs(),
                onWifi = { onWifi },
                freeBytes = { Long.MAX_VALUE },
                showSourceField = false,
                scope = CoroutineScope(Dispatchers.Unconfined),
                dispatcher = Dispatchers.Unconfined,
            )
            controller.startDownload()
            assertEquals(AmiDownloadPhase.PAUSED, controller.state.value.phase)
            assertEquals(AmiPackProblem.WIFI, controller.state.value.problem)
            assertEquals(listOf("whole"), requested)
            assertEquals(whole.toList(), File(root, "incoming/whole.bin").readBytes().toList())
            onWifi = true
            controller.resumeDownload()
            assertEquals(AmiDownloadPhase.READY, controller.state.value.phase)
            assertNull(controller.state.value.problem)
            assertEquals(listOf("whole", "p1", "p2"), requested)
            assertTrue(installer.verifiedInstalled())
        }
    }

    @Test
    fun wifiOnlyEnabledDuringDownload_pausesCellularTransfer() {
        val whole = "hello-ami".toByteArray()
        val partA = "aaaa".toByteArray()
        val partB = "bbbbbbbb".toByteArray()
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val opens = AtomicInteger()
        val reader = AtomicReference<Thread?>()
        val closedOffWorker = AtomicBoolean(false)
        val transport = object : PackTransport {
            override fun closeActive() {
                release.countDown()
            }

            override fun open(url: String, rangeStart: Long, rangeEndInclusive: Long?): TransportBody {
                opens.incrementAndGet()
                val stream = object : InputStream() {
                    override fun close() {
                        val worker = reader.get()
                        if (worker == null || Thread.currentThread() != worker) closedOffWorker.set(true)
                        release.countDown()
                    }

                    override fun read(): Int {
                        val one = ByteArray(1)
                        val n = read(one, 0, 1)
                        return if (n < 0) -1 else one[0].toInt() and 0xff
                    }

                    override fun read(b: ByteArray, off: Int, len: Int): Int {
                        reader.compareAndSet(null, Thread.currentThread())
                        entered.countDown()
                        if (!release.await(5, TimeUnit.SECONDS)) throw IOException("timed out")
                        throw IOException("closed")
                    }
                }
                return TransportBody(200, "application/octet-stream", stream, Closeable { release.countDown() })
            }
        }
        val manifest = manifestOf(whole, partA, partB)
        val root = tempRoot()
        val installer = PackInstaller(root, manifest, transport, urlFor = { id -> "https://pack.test/?id=$id" })
        val executor = Executors.newSingleThreadExecutor()
        val dispatcher = executor.asCoroutineDispatcher()
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        try {
            val prefs = MemoryAmiPrefs()
            prefs.wifiOnly = false
            val controller = AmiVoiceController(
                manifest = manifest,
                installer = installer,
                preferences = prefs,
                onWifi = { false },
                freeBytes = { Long.MAX_VALUE },
                showSourceField = false,
                scope = scope,
                dispatcher = dispatcher,
            )
            controller.startDownload()
            assertTrue(entered.await(5, TimeUnit.SECONDS))
            assertEquals(AmiDownloadPhase.DOWNLOADING, controller.state.value.phase)
            controller.setWifiOnly(true)
            runBlocking {
                withTimeout(5_000) {
                    controller.state.first { it.phase == AmiDownloadPhase.PAUSED && it.problem == AmiPackProblem.WIFI }
                }
            }
            assertEquals(1, opens.get())
            assertFalse(closedOffWorker.get())
            assertTrue(File(root, "incoming").exists())
            assertFalse(installer.verifiedInstalled())
            assertEquals(true, controller.state.value.wifiOnly)
        } finally {
            scope.cancel()
            executor.shutdownNow()
        }
    }


    @Test
    fun networkCallback_usesReportedCapabilities() {
        val whole = "hello-ami".toByteArray()
        val partA = "aaaa".toByteArray()
        val partB = "bbbbbbbb".toByteArray()
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val opens = AtomicInteger()
        val queriesAfterStart = AtomicInteger()
        val transport = object : PackTransport {
            override fun closeActive() {
                release.countDown()
            }

            override fun open(url: String, rangeStart: Long, rangeEndInclusive: Long?): TransportBody {
                opens.incrementAndGet()
                val stream = object : InputStream() {
                    override fun close() {
                        release.countDown()
                    }

                    override fun read(): Int {
                        val one = ByteArray(1)
                        val n = read(one, 0, 1)
                        return if (n < 0) -1 else one[0].toInt() and 0xff
                    }

                    override fun read(b: ByteArray, off: Int, len: Int): Int {
                        entered.countDown()
                        if (!release.await(5, TimeUnit.SECONDS)) throw IOException("timed out")
                        throw IOException("closed")
                    }
                }
                return TransportBody(200, "application/octet-stream", stream, Closeable { release.countDown() })
            }
        }
        val manifest = manifestOf(whole, partA, partB)
        val installer = PackInstaller(
            tempRoot(),
            manifest,
            transport,
            urlFor = { id -> "https://pack.test/?id=$id" },
        )
        val executor = Executors.newSingleThreadExecutor()
        val dispatcher = executor.asCoroutineDispatcher()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        var reportWifi = true
        var callback: ((Boolean) -> Unit)? = null
        try {
            val prefs = MemoryAmiPrefs()
            prefs.wifiOnly = true
            val controller = AmiVoiceController(
                manifest = manifest,
                installer = installer,
                preferences = prefs,
                onWifi = {
                    if (entered.count == 0L) queriesAfterStart.incrementAndGet()
                    reportWifi
                },
                freeBytes = { Long.MAX_VALUE },
                showSourceField = false,
                scope = scope,
                dispatcher = dispatcher,
                watchNetwork = { onChange ->
                    callback = onChange
                    AutoCloseable { }
                },
            )
            controller.startDownload()
            assertTrue(entered.await(5, TimeUnit.SECONDS))
            reportWifi = false
            val queriesBefore = queriesAfterStart.get()
            val report = checkNotNull(callback)
            report(true)
            assertEquals(AmiDownloadPhase.DOWNLOADING, controller.state.value.phase)
            assertEquals(queriesBefore, queriesAfterStart.get())
            report(false)
            runBlocking {
                withTimeout(5_000) {
                    controller.state.first { it.phase == AmiDownloadPhase.PAUSED && it.problem == AmiPackProblem.WIFI }
                }
            }
            assertEquals(1, opens.get())
        } finally {
            scope.cancel()
            executor.shutdownNow()
        }
    }

    @Test
    fun fastPack_wifiLossAndResume_obeySamePolicy() {
        runBlocking {
            val whole = "hello-ami".toByteArray()
            val partA = "aaaa".toByteArray()
            val partB = "bbbbbbbb".toByteArray()
            val fastWhole = ByteArray(300) { it.toByte() }
            val manifest = manifestOf(whole, partA, partB)
            val v1Root = tempRoot()
            val v1Transport = MapTransport(mutableMapOf("whole" to whole, "p1" to partA, "p2" to partB))
            val v1 = PackInstaller(v1Root, manifest, v1Transport, urlFor = { id -> "https://pack.test/?id=$id" })
            val fastManifest = manifestWithChangedWhole(manifest, fastWhole)
            var onWifi = true
            val requested = ArrayList<Pair<String, Long>>()
            val fastTransport = object : PackTransport {
                override fun open(url: String, rangeStart: Long, rangeEndInclusive: Long?): TransportBody {
                    val id = url.substringAfter("id=").substringBefore("&")
                    requested += id to rangeStart
                    if (!onWifi) throw IOException("request $id while wifi is down")
                    val from = rangeStart.toInt().coerceIn(0, fastWhole.size)
                    var index = from
                    var served = 0
                    val stream = object : InputStream() {
                        override fun read(): Int {
                            val one = ByteArray(1)
                            val n = read(one, 0, 1)
                            return if (n < 0) -1 else one[0].toInt() and 0xff
                        }

                        override fun read(b: ByteArray, off: Int, len: Int): Int {
                            if (index >= fastWhole.size) return -1
                            b[off] = fastWhole[index]
                            index += 1
                            served += 1
                            if (rangeStart == 0L && served == 256) onWifi = false
                            return 1
                        }
                    }
                    val status = if (rangeStart > 0L) 206 else 200
                    return TransportBody(status, "application/octet-stream", stream, Closeable {})
                }
            }
            val fastInstaller = PackInstaller(
                tempRoot(),
                fastManifest,
                fastTransport,
                urlFor = { id -> "https://pack.test/?id=$id" },
                seedFrom = File(v1Root, "installed"),
            )
            val controller = AmiVoiceController(
                manifest = manifest,
                installer = v1,
                preferences = MemoryAmiPrefs(),
                onWifi = { onWifi },
                freeBytes = { Long.MAX_VALUE },
                showSourceField = false,
                scope = CoroutineScope(Dispatchers.Unconfined),
                dispatcher = Dispatchers.Unconfined,
                fastPack = AmiFastPack(fastManifest, fastInstaller),
                closeEngines = {},
            )
            controller.startDownload()
            assertEquals(AmiDownloadPhase.READY, controller.state.value.phase)
            val before = installedFiles(v1Root)
            controller.selectVoice(AmiVoiceChoice.AMI)
            controller.startFastDownload()
            assertEquals(AmiDownloadPhase.PAUSED, controller.state.value.fast.phase)
            assertEquals(AmiPackProblem.WIFI, controller.state.value.fast.problem)
            assertEquals(listOf("fast" to 0L), requested)
            assertEquals(before, installedFiles(v1Root))
            assertEquals(AmiVoiceChoice.AMI, controller.state.value.effectiveVoice)
            assertTrue(v1.verifiedInstalled())
            onWifi = true
            controller.startFastDownload()
            assertEquals(AmiDownloadPhase.READY, controller.state.value.fast.phase)
            assertTrue(fastInstaller.verifiedInstalled())
            assertEquals(before, installedFiles(v1Root))
            assertTrue(v1.verifiedInstalled())
            assertEquals(listOf("fast"), requested.map { it.first }.distinct())
            assertTrue(requested.any { it.first == "fast" && it.second > 0L })
        }
    }

    @Test
    fun recreatedFastPack_restoresPauseFromIncoming() {
        runBlocking {
            val whole = "hello-ami".toByteArray()
            val partA = "aaaa".toByteArray()
            val partB = "bbbbbbbb".toByteArray()
            val fastWhole = ByteArray(300) { it.toByte() }
            val manifest = manifestOf(whole, partA, partB)
            val v1Root = tempRoot()
            val v1 = PackInstaller(
                v1Root,
                manifest,
                MapTransport(mutableMapOf("whole" to whole, "p1" to partA, "p2" to partB)),
                urlFor = { id -> "https://pack.test/?id=$id" },
            )
            val fastManifest = manifestWithChangedWhole(manifest, fastWhole)
            var onWifi = true
            val fastTransport = object : PackTransport {
                override fun open(url: String, rangeStart: Long, rangeEndInclusive: Long?): TransportBody {
                    if (!onWifi) throw IOException("wifi down")
                    val from = rangeStart.toInt().coerceIn(0, fastWhole.size)
                    var index = from
                    var served = 0
                    val stream = object : InputStream() {
                        override fun read(): Int {
                            val one = ByteArray(1)
                            val n = read(one, 0, 1)
                            return if (n < 0) -1 else one[0].toInt() and 0xff
                        }

                        override fun read(b: ByteArray, off: Int, len: Int): Int {
                            if (index >= fastWhole.size) return -1
                            b[off] = fastWhole[index]
                            index += 1
                            served += 1
                            if (rangeStart == 0L && served == 40) onWifi = false
                            return 1
                        }
                    }
                    val status = if (rangeStart > 0L) 206 else 200
                    return TransportBody(status, "application/octet-stream", stream, Closeable {})
                }
            }
            val fastRoot = tempRoot()
            val fastInstaller = PackInstaller(
                fastRoot,
                fastManifest,
                fastTransport,
                urlFor = { id -> "https://pack.test/?id=$id" },
                seedFrom = File(v1Root, "installed"),
            )
            fun open(wifi: () -> Boolean) = AmiVoiceController(
                manifest = manifest,
                installer = v1,
                preferences = MemoryAmiPrefs(),
                onWifi = wifi,
                freeBytes = { Long.MAX_VALUE },
                showSourceField = false,
                scope = CoroutineScope(Dispatchers.Unconfined),
                dispatcher = Dispatchers.Unconfined,
                fastPack = AmiFastPack(fastManifest, fastInstaller),
                closeEngines = {},
            )
            val first = open { onWifi }
            first.startDownload()
            assertEquals(AmiDownloadPhase.READY, first.state.value.phase)
            first.startFastDownload()
            assertEquals(AmiDownloadPhase.PAUSED, first.state.value.fast.phase)
            assertEquals(AmiPackProblem.WIFI, first.state.value.fast.problem)
            assertTrue(fastInstaller.incomingBytes() > 0L)

            val offline = open { false }
            assertEquals(AmiDownloadPhase.READY, offline.state.value.phase)
            assertEquals(AmiDownloadPhase.PAUSED, offline.state.value.fast.phase)
            assertEquals(AmiPackProblem.WIFI, offline.state.value.fast.problem)
            assertFalse(offline.state.value.fast.ready)
            assertTrue(offline.state.value.fast.bytesDone > 0L)

            val online = open { true }
            assertEquals(AmiDownloadPhase.PAUSED, online.state.value.fast.phase)
            assertNull(online.state.value.fast.problem)
            assertTrue(online.state.value.fast.bytesDone > 0L)
            assertFalse(online.state.value.fast.ready)

            onWifi = true
            val finisher = PackInstaller(
                fastRoot,
                fastManifest,
                MapTransport(mutableMapOf("fast" to fastWhole, "p1" to partA, "p2" to partB)),
                urlFor = { id -> "https://pack.test/?id=$id" },
                seedFrom = File(v1Root, "installed"),
            )
            assertEquals(InstallResult.Installed, finisher.install(DownloadControl(), onProgress = { _, _ -> }))
            File(fastRoot, "incoming").mkdirs()
            File(fastRoot, "incoming/whole.bin").writeBytes(fastWhole.copyOf(24))
            val replacementOffline = AmiVoiceController(
                manifest = manifest,
                installer = v1,
                preferences = MemoryAmiPrefs(),
                onWifi = { false },
                freeBytes = { Long.MAX_VALUE },
                showSourceField = false,
                scope = CoroutineScope(Dispatchers.Unconfined),
                dispatcher = Dispatchers.Unconfined,
                fastPack = AmiFastPack(fastManifest, finisher),
                closeEngines = {},
            )
            assertTrue(replacementOffline.state.value.fast.ready)
            assertEquals(AmiDownloadPhase.PAUSED, replacementOffline.state.value.fast.phase)
            assertEquals(AmiPackProblem.WIFI, replacementOffline.state.value.fast.problem)
            assertTrue(replacementOffline.state.value.fast.bytesDone > 0L)
            val replacementOnline = AmiVoiceController(
                manifest = manifest,
                installer = v1,
                preferences = MemoryAmiPrefs(),
                onWifi = { true },
                freeBytes = { Long.MAX_VALUE },
                showSourceField = false,
                scope = CoroutineScope(Dispatchers.Unconfined),
                dispatcher = Dispatchers.Unconfined,
                fastPack = AmiFastPack(fastManifest, finisher),
                closeEngines = {},
            )
            assertTrue(replacementOnline.state.value.fast.ready)
            assertEquals(AmiDownloadPhase.PAUSED, replacementOnline.state.value.fast.phase)
            assertNull(replacementOnline.state.value.fast.problem)
            assertTrue(replacementOnline.state.value.fast.bytesDone > 0L)
        }
    }

    @Test
    fun resumeEntries_returnWhileDiskProjectionIsHeld() {
        val whole = "hello-ami".toByteArray()
        val partA = "aaaa".toByteArray()
        val partB = "bbbbbbbb".toByteArray()
        val fastWhole = "fast-ami!!".toByteArray()
        val manifest = manifestOf(whole, partA, partB)
        val fastManifest = manifestWithChangedWhole(manifest, fastWhole)
        val releaseNormal = CountDownLatch(1)
        val releaseFast = CountDownLatch(1)
        val normalEntered = CountDownLatch(1)
        val fastEntered = CountDownLatch(1)
        val normalThread = AtomicReference<Thread?>(null)
        val fastThread = AtomicReference<Thread?>(null)
        val caller = Thread.currentThread()
        fun hold(entered: CountDownLatch, release: CountDownLatch, thread: AtomicReference<Thread?>) {
            thread.set(Thread.currentThread())
            entered.countDown()
            check(release.await(5, TimeUnit.SECONDS)) { "disk projection was not released" }
        }
        val normalOnce = AtomicBoolean(false)
        val fastOnce = AtomicBoolean(false)
        val installer = PackInstaller(
            tempRoot(),
            manifest,
            MapTransport(mutableMapOf("whole" to whole, "p1" to partA, "p2" to partB)),
            urlFor = { id -> "https://pack.test/?id=$id" },
            beforeProjection = {
                if (normalOnce.compareAndSet(false, true)) hold(normalEntered, releaseNormal, normalThread)
            },
        )
        val fastInstaller = PackInstaller(
            tempRoot(),
            fastManifest,
            MapTransport(mutableMapOf("fast" to fastWhole, "p1" to partA, "p2" to partB)),
            urlFor = { id -> "https://pack.test/?id=$id" },
            beforeProjection = {
                if (fastOnce.compareAndSet(false, true)) hold(fastEntered, releaseFast, fastThread)
            },
        )
        val executor = Executors.newSingleThreadExecutor()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val prefs = MemoryAmiPrefs()
            prefs.wifiOnly = false
            val controller = AmiVoiceController(
                manifest = manifest,
                installer = installer,
                preferences = prefs,
                onWifi = { true },
                freeBytes = { Long.MAX_VALUE },
                showSourceField = false,
                scope = scope,
                dispatcher = executor.asCoroutineDispatcher(),
                fastPack = AmiFastPack(fastManifest, fastInstaller),
                closeEngines = {},
            )
            controller.resumeDownload()
            assertTrue(normalEntered.await(5, TimeUnit.SECONDS), "resume returned before disk projection")
            assertTrue(normalThread.get() != caller, "resume hashed on the caller")
            assertEquals(1L, releaseNormal.count)
            releaseNormal.countDown()

            controller.startFastDownload()
            assertTrue(fastEntered.await(5, TimeUnit.SECONDS), "fast start returned before disk projection")
            assertTrue(fastThread.get() != caller, "fast start hashed on the caller")
            assertEquals(1L, releaseFast.count)
            releaseFast.countDown()
        } finally {
            releaseNormal.countDown()
            releaseFast.countDown()
            scope.cancel()
            executor.shutdownNow()
        }
    }

    @Test
    fun queuedNetworkLoss_doesNotPauseAfterPreferenceOrWifiReturns() {
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val closes = AtomicInteger()
        val transport = blockingTransport(entered, release, closes)
        val queue = QueuedDispatcher()
        val executor = Executors.newSingleThreadExecutor()
        val scope = CoroutineScope(SupervisorJob() + queue)
        var onWifi = true
        var callback: ((Boolean) -> Unit)? = null
        try {
            val prefs = MemoryAmiPrefs()
            prefs.wifiOnly = true
            val manifest = manifestOf("hello-ami".toByteArray(), "aaaa".toByteArray(), "bbbbbbbb".toByteArray())
            val controller = AmiVoiceController(
                manifest = manifest,
                installer = PackInstaller(tempRoot(), manifest, transport, urlFor = { id -> "https://pack.test/?id=$id" }),
                preferences = prefs,
                onWifi = { onWifi },
                freeBytes = { Long.MAX_VALUE },
                showSourceField = false,
                scope = scope,
                dispatcher = executor.asCoroutineDispatcher(),
                watchNetwork = { onChange ->
                    callback = onChange
                    AutoCloseable { }
                },
            )
            controller.startDownload()
            pump(queue) { entered.count == 0L }
            assertEquals(AmiDownloadPhase.DOWNLOADING, controller.state.value.phase)
            assertEquals(0, queue.size())

            onWifi = false
            checkNotNull(callback).invoke(false)
            assertEquals(1, queue.size())
            onWifi = true
            queue.takeFirst().run()
            assertEquals(0, closes.get())
            assertEquals(AmiDownloadPhase.DOWNLOADING, controller.state.value.phase)
            assertEquals(0, queue.size())

            onWifi = false
            checkNotNull(callback).invoke(false)
            assertEquals(1, queue.size())
            controller.setWifiOnly(false)
            assertEquals(1, queue.size())
            queue.takeFirst().run()
            assertEquals(0, closes.get())
            assertEquals(AmiDownloadPhase.DOWNLOADING, controller.state.value.phase)
            assertEquals(false, controller.state.value.wifiOnly)
            assertEquals(0, queue.size())
        } finally {
            release.countDown()
            scope.cancel()
            executor.shutdownNow()
        }
    }

    @Test
    fun queuedNetworkLoss_doesNotPauseAReplacementDownload() {
        val firstEntered = CountDownLatch(1)
        val secondEntered = CountDownLatch(1)
        val firstHold = CountDownLatch(1)
        val secondHold = CountDownLatch(1)
        val closes = AtomicInteger()
        val stage = AtomicInteger(0)
        val transport = object : PackTransport {
            override fun closeActive() {
                closes.incrementAndGet()
            }

            override fun open(url: String, rangeStart: Long, rangeEndInclusive: Long?): TransportBody {
                val stream = object : InputStream() {
                    override fun read(): Int {
                        val one = ByteArray(1)
                        val count = read(one, 0, 1)
                        return if (count < 0) -1 else one[0].toInt() and 0xff
                    }

                    override fun read(b: ByteArray, off: Int, len: Int): Int {
                        try {
                            when (stage.get()) {
                                0 -> {
                                    firstEntered.countDown()
                                    if (!firstHold.await(5, TimeUnit.SECONDS)) throw IOException("timed out")
                                    stage.set(1)
                                }
                                1 -> Unit
                                else -> {
                                    secondEntered.countDown()
                                    if (!secondHold.await(5, TimeUnit.SECONDS)) throw IOException("timed out")
                                }
                            }
                        } catch (error: InterruptedException) {
                            throw IOException("interrupted")
                        }
                        throw IOException("closed")
                    }
                }
                return TransportBody(200, "application/octet-stream", stream, Closeable { })
            }
        }
        val queue = QueuedDispatcher()
        val executor = Executors.newSingleThreadExecutor()
        val scope = CoroutineScope(SupervisorJob() + queue)
        var onWifi = true
        var callback: ((Boolean) -> Unit)? = null
        try {
            val prefs = MemoryAmiPrefs()
            prefs.wifiOnly = true
            val manifest = manifestOf("hello-ami".toByteArray(), "aaaa".toByteArray(), "bbbbbbbb".toByteArray())
            val controller = AmiVoiceController(
                manifest = manifest,
                installer = PackInstaller(tempRoot(), manifest, transport, urlFor = { id -> "https://pack.test/?id=$id" }),
                preferences = prefs,
                onWifi = { onWifi },
                freeBytes = { Long.MAX_VALUE },
                showSourceField = false,
                scope = scope,
                dispatcher = executor.asCoroutineDispatcher(),
                watchNetwork = { onChange ->
                    callback = onChange
                    AutoCloseable { }
                },
            )
            controller.startDownload()
            pump(queue) { firstEntered.count == 0L }
            assertEquals(AmiDownloadPhase.DOWNLOADING, controller.state.value.phase)

            onWifi = false
            checkNotNull(callback).invoke(false)
            assertEquals(1, queue.size())
            val stalePause = queue.takeFirst()
            firstHold.countDown()
            pump(queue) { controller.state.value.phase == AmiDownloadPhase.PAUSED }
            assertEquals(AmiPackProblem.WIFI, controller.state.value.problem)
            assertEquals(0, queue.size())
            assertEquals(0, closes.get())

            stage.set(2)
            onWifi = true
            controller.startDownload()
            pump(queue) { secondEntered.count == 0L }
            assertEquals(AmiDownloadPhase.DOWNLOADING, controller.state.value.phase)
            assertEquals(0, queue.size())
            onWifi = false
            stalePause.run()
            assertEquals(0, closes.get(), "stale network loss paused the replacement download")
            assertEquals(AmiDownloadPhase.DOWNLOADING, controller.state.value.phase)
            assertEquals(0, queue.size())
        } finally {
            firstHold.countDown()
            secondHold.countDown()
            scope.cancel()
            executor.shutdownNow()
        }
    }

    @Test
    fun wifiReturn_clearsPausedExplanationWithoutResuming() {
        runBlocking {
            val whole = "hello-ami".toByteArray()
            val partA = "aaaa".toByteArray()
            val partB = "bbbbbbbb".toByteArray()
            var onWifi = true
            val requested = ArrayList<String>()
            val transport = object : PackTransport {
                override fun open(url: String, rangeStart: Long, rangeEndInclusive: Long?): TransportBody {
                    val id = url.substringAfter("id=").substringBefore("&")
                    requested += id
                    if (!onWifi) throw IOException("request $id while wifi is down")
                    val data = when (id) {
                        "whole" -> whole
                        "p1" -> partA
                        "p2" -> partB
                        else -> throw IOException(id)
                    }
                    val from = rangeStart.toInt().coerceIn(0, data.size)
                    return TransportBody(
                        if (rangeStart > 0L) 206 else 200,
                        "application/octet-stream",
                        ByteArrayInputStream(data.copyOfRange(from, data.size)),
                        Closeable { if (id == "whole") onWifi = false },
                    )
                }
            }
            val manifest = manifestOf(whole, partA, partB)
            var callback: ((Boolean) -> Unit)? = null
            val controller = AmiVoiceController(
                manifest = manifest,
                installer = PackInstaller(tempRoot(), manifest, transport, urlFor = { id -> "https://pack.test/?id=$id" }),
                preferences = MemoryAmiPrefs(),
                onWifi = { onWifi },
                freeBytes = { Long.MAX_VALUE },
                showSourceField = false,
                scope = CoroutineScope(Dispatchers.Unconfined),
                dispatcher = Dispatchers.Unconfined,
                watchNetwork = { onChange ->
                    callback = onChange
                    AutoCloseable { }
                },
            )
            controller.startDownload()
            assertEquals(AmiDownloadPhase.PAUSED, controller.state.value.phase)
            assertEquals(AmiPackProblem.WIFI, controller.state.value.problem)
            val requestsAtPause = requested.toList()
            onWifi = true
            checkNotNull(callback).invoke(true)
            assertEquals(AmiDownloadPhase.PAUSED, controller.state.value.phase)
            assertNull(controller.state.value.problem)
            assertEquals(requestsAtPause, requested.toList())
            controller.resumeDownload()
            assertEquals(AmiDownloadPhase.READY, controller.state.value.phase)
            assertNull(controller.state.value.problem)
        }
    }

    @Test
    fun wifiReturn_keepsResumeForPausedReplacement() {
        runBlocking {
            val whole = "hello-ami".toByteArray()
            val partA = "aaaa".toByteArray()
            val partB = "bbbbbbbb".toByteArray()
            var onWifi = true
            var dropWifiWhenWholeCloses = false
            val requested = ArrayList<String>()
            val transport = object : PackTransport {
                override fun open(url: String, rangeStart: Long, rangeEndInclusive: Long?): TransportBody {
                    val id = url.substringAfter("id=").substringBefore("&")
                    requested += id
                    if (!onWifi) throw IOException("request $id while wifi is down")
                    val data = when (id) {
                        "whole" -> whole
                        "p1" -> partA
                        "p2" -> partB
                        else -> throw IOException(id)
                    }
                    val from = rangeStart.toInt().coerceIn(0, data.size)
                    return TransportBody(
                        if (rangeStart > 0L) 206 else 200,
                        "application/octet-stream",
                        ByteArrayInputStream(data.copyOfRange(from, data.size)),
                        Closeable { if (dropWifiWhenWholeCloses && id == "whole") onWifi = false },
                    )
                }
            }
            val manifest = manifestOf(whole, partA, partB)
            val root = tempRoot()
            val installer = PackInstaller(root, manifest, transport, urlFor = { id -> "https://pack.test/?id=$id" })
            var callback: ((Boolean) -> Unit)? = null
            val controller = AmiVoiceController(
                manifest = manifest,
                installer = installer,
                preferences = MemoryAmiPrefs(),
                onWifi = { onWifi },
                freeBytes = { Long.MAX_VALUE },
                showSourceField = false,
                scope = CoroutineScope(Dispatchers.Unconfined),
                dispatcher = Dispatchers.Unconfined,
                watchNetwork = { onChange ->
                    callback = onChange
                    AutoCloseable { }
                },
            )
            controller.startDownload()
            assertEquals(AmiDownloadPhase.READY, controller.state.value.phase)
            assertTrue(controller.state.value.packReady)
            val installedBefore = installedFiles(root)
            dropWifiWhenWholeCloses = true
            controller.startDownload()
            assertEquals(AmiDownloadPhase.PAUSED, controller.state.value.phase)
            assertEquals(AmiPackProblem.WIFI, controller.state.value.problem)
            assertTrue(controller.state.value.packReady)
            assertEquals(installedBefore, installedFiles(root))
            val requestsAtPause = requested.toList()

            val revived = AmiVoiceController(
                manifest = manifest,
                installer = installer,
                preferences = MemoryAmiPrefs(),
                onWifi = { true },
                freeBytes = { Long.MAX_VALUE },
                showSourceField = false,
                scope = CoroutineScope(Dispatchers.Unconfined),
                dispatcher = Dispatchers.Unconfined,
            )
            assertEquals(AmiDownloadPhase.PAUSED, revived.state.value.phase)
            assertTrue(revived.state.value.packReady)
            assertNull(revived.state.value.problem)

            controller.setWifiOnly(false)
            assertEquals(AmiDownloadPhase.PAUSED, controller.state.value.phase)
            assertNull(controller.state.value.problem)
            assertTrue(controller.state.value.packReady)
            assertEquals(requestsAtPause, requested.toList())

            controller.setWifiOnly(true)
            assertEquals(AmiDownloadPhase.PAUSED, controller.state.value.phase)
            assertEquals(AmiPackProblem.WIFI, controller.state.value.problem)

            onWifi = true
            checkNotNull(callback).invoke(true)
            assertEquals(AmiDownloadPhase.PAUSED, controller.state.value.phase)
            assertNull(controller.state.value.problem)
            assertTrue(controller.state.value.packReady)
            assertEquals(requestsAtPause, requested.toList())

            controller.resumeDownload()
            assertEquals(AmiDownloadPhase.READY, controller.state.value.phase)
            assertNull(controller.state.value.problem)
            assertTrue(installer.verifiedInstalled())
            assertEquals(installedBefore, installedFiles(root))
        }
    }

    @Test
    fun corruptSibling_isNotCreditedAndCannotBypassSpace() {
        runBlocking {
            val whole = ByteArray(8) { 'a'.code.toByte() }
            val partA = "aaaa".toByteArray()
            val partB = "bbbbbbbb".toByteArray()
            val manifest = manifestOf(whole, partA, partB)
            val seedRoot = tempRoot()
            val seed = File(seedRoot, "installed")
            seed.mkdirs()
            File(seed, PackInstaller.READY).writeText(manifest.version)
            File(seed, "whole.bin").writeBytes(ByteArray(whole.size) { 'x'.code.toByte() })
            File(seed, "joined.bin").writeBytes(ByteArray(partA.size + partB.size) { 'y'.code.toByte() })
            val sourceBefore = installedFiles(seedRoot)
            val transport = MapTransport(mutableMapOf("whole" to whole, "p1" to partA, "p2" to partB))
            val installer = PackInstaller(
                tempRoot(),
                manifest,
                transport,
                urlFor = { id -> "https://pack.test/?id=$id" },
                seedFrom = seed,
                allowHardLink = true,
            )
            assertEquals(manifest.uploadBytes, installer.remainingContentBytes())
            val controller = AmiVoiceController(
                manifest = manifest,
                installer = installer,
                preferences = MemoryAmiPrefs(),
                onWifi = { true },
                freeBytes = { AMI_PACK_HEADROOM_BYTES },
                showSourceField = false,
                scope = CoroutineScope(Dispatchers.Unconfined),
                dispatcher = Dispatchers.Unconfined,
            )
            controller.startDownload()
            assertEquals(AmiPackProblem.SPACE, controller.state.value.problem)
            assertEquals(AmiDownloadPhase.FAILED, controller.state.value.phase)
            assertEquals(emptyList<String>(), transport.requested.toList())
            assertEquals(sourceBefore, installedFiles(seedRoot))

            val retryTransport = MapTransport(mutableMapOf("whole" to whole, "p1" to partA, "p2" to partB))
            val retry = PackInstaller(
                tempRoot(),
                manifest,
                retryTransport,
                urlFor = { id -> "https://pack.test/?id=$id" },
                seedFrom = seed,
                allowHardLink = true,
            )
            assertEquals(InstallResult.Installed, retry.install(DownloadControl(), onProgress = { _, _ -> }))
            assertEquals(listOf("whole", "p1", "p2"), retryTransport.requested.toList())
            assertEquals(sourceBefore, installedFiles(seedRoot))
        }
    }

    @Test
    fun corruptAssembledPrefix_truncatesAndResumes() {
        val whole = "hello-ami".toByteArray()
        val partA = "aaaa".toByteArray()
        val partB = "bbbbbbbb".toByteArray()
        val manifest = manifestOf(whole, partA, partB)
        fun resume(assembled: ByteArray, expectedRequests: List<String>) {
            val root = tempRoot()
            File(root, "incoming").mkdirs()
            File(root, "incoming/whole.bin").writeBytes(whole)
            File(root, "incoming/joined.bin").writeBytes(assembled)
            val transport = MapTransport(mutableMapOf("whole" to whole, "p1" to partA, "p2" to partB))
            val installer = PackInstaller(
                root,
                manifest,
                transport,
                urlFor = { id -> "https://pack.test/?id=$id" },
            )
            assertEquals(InstallResult.Installed, installer.install(DownloadControl(), onProgress = { _, _ -> }))
            assertEquals(expectedRequests, transport.requested.toList())
            assertEquals((partA + partB).toList(), File(root, "installed/joined.bin").readBytes().toList())
        }
        resume(ByteArray(partA.size) { 2 }, listOf("p1", "p2"))
        resume(partA + ByteArray(partB.size) { 3 }, listOf("p2"))
    }

    @Test
    fun hardLinkedRepair_keepsSiblingBytesAfterFailedResume() {
        val whole = "hello-ami".toByteArray()
        val partA = "aaaa".toByteArray()
        val partB = "bbbbbbbb".toByteArray()
        val manifest = manifestOf(whole, partA, partB)
        val seedRoot = tempRoot()
        val seed = File(seedRoot, "installed")
        seed.mkdirs()
        File(seed, PackInstaller.READY).writeText(manifest.version)
        File(seed, "whole.bin").writeBytes(whole)
        File(seed, "joined.bin").writeBytes(partA + partB)
        val root = tempRoot()
        val transport = MapTransport(mutableMapOf("whole" to whole, "p1" to partA, "p2" to partB))
        transport.networkIds = setOf("whole", "p1", "p2")
        val installer = PackInstaller(
            root,
            manifest,
            transport,
            urlFor = { id -> "https://pack.test/?id=$id" },
            seedFrom = seed,
            allowHardLink = true,
        )
        val paused = DownloadControl()
        paused.pause = true
        assertEquals(InstallResult.Paused, installer.install(paused, onProgress = { _, _ -> }))
        val retained = File(root, "incoming/joined.bin")
        val sibling = File(seed, "joined.bin")
        assertTrue(java.nio.file.Files.isSameFile(retained.toPath(), sibling.toPath()))
        RandomAccessFile(retained, "rw").use { file ->
            file.seek(partA.size.toLong())
            file.write(byteArrayOf('X'.code.toByte()))
        }
        val siblingBefore = sibling.readBytes()
        val wholeBefore = File(seed, "whole.bin").readBytes()
        assertEquals((partA + partB).size, siblingBefore.size)
        assertEquals(InstallResult.Failed(AmiPackProblem.NETWORK), installer.install(DownloadControl(), onProgress = { _, _ -> }))
        assertEquals(siblingBefore.size.toLong(), sibling.length())
        assertEquals(siblingBefore.toList(), sibling.readBytes().toList())
        assertEquals(wholeBefore.toList(), File(seed, "whole.bin").readBytes().toList())
        val incomingAfter = File(root, "incoming/joined.bin")
        val stillShared = incomingAfter.isFile && java.nio.file.Files.isSameFile(incomingAfter.toPath(), sibling.toPath())
        assertFalse(stillShared)
        assertEquals(partA.toList(), incomingAfter.readBytes().toList())
    }

    @Test
    fun hardLinkedCorruptPrefix_budgetsCopyAndDeniesShortDisk() {
        runBlocking {
            val partSize = 8
            val parts = (1..5).map { index -> ByteArray(partSize) { index.toByte() } }
            val correct = parts.fold(ByteArray(0)) { acc, part -> acc + part }
            val manifest = manifestOfParts(parts)
            val seedRoot = tempRoot()
            val seed = File(seedRoot, "installed")
            seed.mkdirs()
            File(seed, PackInstaller.READY).writeText(manifest.version)
            val sibling = File(seed, "joined.bin")
            sibling.writeBytes(correct)
            val root = tempRoot()
            val incoming = File(root, "incoming")
            incoming.mkdirs()
            parts.dropLast(1).forEachIndexed { index, bytes ->
                File(incoming, "joined.bin.part0${index + 1}").writeBytes(bytes)
            }
            val assembled = File(incoming, "joined.bin")
            java.nio.file.Files.createLink(assembled.toPath(), sibling.toPath())
            RandomAccessFile(sibling, "rw").use { file ->
                file.seek((parts.size - 1L) * partSize)
                file.write(0)
            }
            val siblingBefore = sibling.readBytes()
            val bytes = parts.mapIndexed { index, part -> "p${index + 1}" to part }.toMap().toMutableMap()
            val transport = MapTransport(bytes)
            val installer = PackInstaller(
                root,
                manifest,
                transport,
                urlFor = { id -> "https://pack.test/?id=$id" },
                seedFrom = seed,
                allowHardLink = true,
            )
            val content = installer.remainingContentBytes()
            assertEquals(correct.size.toLong(), content)
            val peak = installer.remainingPeakBytes()
            assertEquals(content + AMI_PACK_HEADROOM_BYTES, peak)
            assertTrue(peak > partSize + AMI_PACK_HEADROOM_BYTES)
            val controller = AmiVoiceController(
                manifest = manifest,
                installer = installer,
                preferences = MemoryAmiPrefs(),
                onWifi = { true },
                freeBytes = { peak - 1 },
                showSourceField = false,
                scope = CoroutineScope(Dispatchers.Unconfined),
                dispatcher = Dispatchers.Unconfined,
            )
            controller.startDownload()
            assertEquals(AmiPackProblem.SPACE, controller.state.value.problem)
            assertEquals(AmiDownloadPhase.FAILED, controller.state.value.phase)
            assertEquals(emptyList<String>(), transport.requested.toList())
            assertEquals(siblingBefore.toList(), sibling.readBytes().toList())
            assertTrue(java.nio.file.Files.isSameFile(assembled.toPath(), sibling.toPath()))

            val baseline = (parts.size - 1L) * partSize
            var observed = 0L
            val installed = installer.install(DownloadControl(), onProgress = { _, _ ->
                val sum = incoming.listFiles()?.sumOf { it.length() } ?: 0L
                val additional = sum - baseline
                if (additional > observed) observed = additional
            })
            assertEquals(InstallResult.Installed, installed)
            assertEquals(listOf("p5"), transport.requested.toList())
            assertEquals(correct.size.toLong(), observed)
            assertTrue(observed <= peak)
            assertEquals(siblingBefore.toList(), sibling.readBytes().toList())
            assertEquals(correct.toList(), File(root, "installed/joined.bin").readBytes().toList())
            assertFalse(java.nio.file.Files.isSameFile(File(root, "installed/joined.bin").toPath(), sibling.toPath()))

            val privateRoot = tempRoot()
            val privateIncoming = File(privateRoot, "incoming")
            privateIncoming.mkdirs()
            File(privateIncoming, "joined.bin").writeBytes(siblingBefore)
            parts.dropLast(1).forEachIndexed { index, part ->
                File(privateIncoming, "joined.bin.part0${index + 1}").writeBytes(part)
            }
            val privateInstaller = PackInstaller(
                privateRoot,
                manifest,
                MapTransport(mutableMapOf()),
                urlFor = { id -> "https://pack.test/?id=$id" },
            )
            assertEquals(manifest.uploadBytes - baseline, privateInstaller.remainingContentBytes())
        }
    }

    @Test
    fun openingFailure_disconnectsBeforeAbandoningConnection() {
        val disconnects = AtomicInteger()
        var phase = 0
        val transport = HttpPackTransport {
            phase += 1
            val failStatus = phase == 1
            object : HttpURLConnection(URL("http://127.0.0.1/pack")) {
                override fun disconnect() {
                    disconnects.incrementAndGet()
                }

                override fun usingProxy(): Boolean = false

                override fun connect() {}

                override fun getResponseCode(): Int {
                    if (failStatus) throw IOException("status failed")
                    return 200
                }

                override fun getInputStream(): InputStream = throw IOException("stream failed")
            }
        }
        val statusFailed = runCatching { transport.open("http://127.0.0.1/pack", 0) }
        assertTrue(statusFailed.exceptionOrNull() is IOException)
        assertEquals("status failed", statusFailed.exceptionOrNull()?.message)
        assertEquals(1, disconnects.get())
        transport.closeActive()
        assertEquals(1, disconnects.get())

        transport.arm()
        val streamFailed = runCatching { transport.open("http://127.0.0.1/pack", 0) }
        assertTrue(streamFailed.exceptionOrNull() is IOException)
        assertEquals("stream failed", streamFailed.exceptionOrNull()?.message)
        assertEquals(2, disconnects.get())
        transport.closeActive()
        assertEquals(2, disconnects.get())
    }

    private fun blockingTransport(
        entered: CountDownLatch,
        release: CountDownLatch,
        closes: AtomicInteger,
    ): PackTransport = object : PackTransport {
        override fun closeActive() {
            closes.incrementAndGet()
        }

        override fun open(url: String, rangeStart: Long, rangeEndInclusive: Long?): TransportBody {
            val stream = object : InputStream() {
                override fun read(): Int {
                    val one = ByteArray(1)
                    val count = read(one, 0, 1)
                    return if (count < 0) -1 else one[0].toInt() and 0xff
                }

                override fun read(b: ByteArray, off: Int, len: Int): Int {
                    entered.countDown()
                    try {
                        if (!release.await(5, TimeUnit.SECONDS)) throw IOException("timed out")
                    } catch (error: InterruptedException) {
                        throw IOException("interrupted")
                    }
                    throw IOException("closed")
                }
            }
            return TransportBody(200, "application/octet-stream", stream, Closeable { })
        }
    }

    private fun pump(queue: QueuedDispatcher, until: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 5_000
        while (!until()) {
            if (queue.size() > 0) queue.takeFirst().run() else Thread.sleep(10)
            if (System.currentTimeMillis() > deadline) error("timed out pumping queued coroutines")
        }
    }

    private fun tempRoot(): File = File.createTempFile("ami-pack", "").apply {
        delete()
        mkdirs()
    }

    /** Same pack with whole.bin replaced, the way the fast pack swaps only the decode graph. */
    private fun manifestWithChangedWhole(base: AmiPackManifest, whole: ByteArray): AmiPackManifest {
        val items = base.items.map { item ->
            if (item is PackWorkItem.Whole) PackWorkItem.Whole("whole.bin", whole.size.toLong(), PackHashes.sha256(whole), "fast") else item
        }
        val files = base.installedFiles.map { file ->
            if (file.name == "whole.bin") InstalledPackFile("whole.bin", whole.size.toLong(), PackHashes.sha256(whole)) else file
        }
        return base.copy(version = "fast-pack", uploadBytes = items.sumOf { it.size }, items = items, installedFiles = files)
    }

    private fun manifestOf(whole: ByteArray, partA: ByteArray, partB: ByteArray): AmiPackManifest {
        val assembled = partA + partB
        return AmiPackManifest(
            version = "test-pack",
            uploadBytes = (whole.size + partA.size + partB.size).toLong(),
            urlTemplate = "https://pack.test/?id={file_id}",
            items = listOf(
                PackWorkItem.Whole("whole.bin", whole.size.toLong(), PackHashes.sha256(whole), "whole"),
                PackWorkItem.Part(
                    name = "joined.bin.part01",
                    size = partA.size.toLong(),
                    sha256 = PackHashes.sha256(partA),
                    fileId = "p1",
                    ofName = "joined.bin",
                    index = 1,
                    partCount = 2,
                    assembledSize = assembled.size.toLong(),
                    assembledSha256 = PackHashes.sha256(assembled),
                ),
                PackWorkItem.Part(
                    name = "joined.bin.part02",
                    size = partB.size.toLong(),
                    sha256 = PackHashes.sha256(partB),
                    fileId = "p2",
                    ofName = "joined.bin",
                    index = 2,
                    partCount = 2,
                    assembledSize = assembled.size.toLong(),
                    assembledSha256 = PackHashes.sha256(assembled),
                ),
            ),
            installedFiles = listOf(
                InstalledPackFile("whole.bin", whole.size.toLong(), PackHashes.sha256(whole)),
                InstalledPackFile("joined.bin", assembled.size.toLong(), PackHashes.sha256(assembled)),
            ),
        )
    }

    private fun manifestOfParts(parts: List<ByteArray>): AmiPackManifest {
        val assembled = parts.fold(ByteArray(0)) { acc, part -> acc + part }
        val assembledSha = PackHashes.sha256(assembled)
        val items = parts.mapIndexed { index, bytes ->
            val number = index + 1
            PackWorkItem.Part(
                name = "joined.bin.part0" + number,
                size = bytes.size.toLong(),
                sha256 = PackHashes.sha256(bytes),
                fileId = "p" + number,
                ofName = "joined.bin",
                index = number,
                partCount = parts.size,
                assembledSize = assembled.size.toLong(),
                assembledSha256 = assembledSha,
            )
        }
        return AmiPackManifest(
            version = "test-pack",
            uploadBytes = assembled.size.toLong(),
            urlTemplate = "https://pack.test/?id={file_id}",
            items = items,
            installedFiles = listOf(
                InstalledPackFile("joined.bin", assembled.size.toLong(), assembledSha),
            ),
        )
    }

    private fun assertStorageFailurePreservesThenRetries(failWhen: (File) -> Boolean) {
        val root = tempRoot()
        val whole = "hello-ami".toByteArray()
        val partA = "aaaa".toByteArray()
        val partB = "bbbbbbbb".toByteArray()
        val manifest = manifestOf(whole, partA, partB)
        var fail = false
        val installer = PackInstaller(
            root,
            manifest,
            MapTransport(mutableMapOf("whole" to whole, "p1" to partA, "p2" to partB)),
            urlFor = { id -> "https://pack.test/?id=$id" },
            beforeLocalWrite = { file ->
                if (fail && failWhen(file)) throw IOException("injected write failure")
            },
        )
        assertEquals(InstallResult.Installed, installer.install(DownloadControl(), onProgress = { _, _ -> }))
        val before = installedFiles(root)
        assertEquals(manifest.version, File(root, "installed/READY").readText())
        fail = true
        assertEquals(
            InstallResult.Failed(AmiPackProblem.STORAGE),
            installer.install(DownloadControl(), onProgress = { _, _ -> }),
        )
        assertEquals(before, installedFiles(root))
        assertTrue(installer.verifiedInstalled())
        assertTrue(File(root, "installed/READY").isFile)
        assertEquals(manifest.version, File(root, "installed/READY").readText())
        assertFalse(File(root, "installed.bak").exists())
        fail = false
        assertEquals(InstallResult.Installed, installer.install(DownloadControl(), onProgress = { _, _ -> }))
        assertEquals(before, installedFiles(root))
        assertTrue(installer.verifiedInstalled())
    }

    private fun installedFiles(root: File): List<Pair<String, List<Byte>>> {
        val dir = File(root, "installed")
        return dir.walkTopDown().filter { it.isFile }.sortedBy { it.path }.map { file ->
            file.relativeTo(dir).invariantSeparatorsPath to file.readBytes().toList()
        }.toList()
    }
}

private class MapTransport(val bytes: MutableMap<String, ByteArray>) : PackTransport {
    var htmlIds: Set<String> = emptySet()
    var networkIds: Set<String> = emptySet()
    val requested = ArrayList<String>()

    override fun open(url: String, rangeStart: Long, rangeEndInclusive: Long?): TransportBody {
        val id = url.substringAfter("id=").substringBefore("&")
        requested += id
        if (id in networkIds) throw IOException("offline")
        if (id in htmlIds) {
            val html = "<!DOCTYPE html><html><body>virus scan</body></html>".toByteArray()
            return TransportBody(200, "text/html", ByteArrayInputStream(html), Closeable {})
        }
        val data = bytes.getValue(id)
        val from = rangeStart.toInt().coerceIn(0, data.size)
        val toExclusive = ((rangeEndInclusive?.plus(1)) ?: data.size.toLong()).toInt().coerceIn(from, data.size)
        val slice = data.copyOfRange(from, toExclusive)
        val status = if (rangeStart > 0L || rangeEndInclusive != null) 206 else 200
        return TransportBody(status, "application/octet-stream", ByteArrayInputStream(slice), Closeable {})
    }
}

private class MemoryAmiPrefs : AmiVoicePreferences {
    override var voice: AmiVoiceChoice = AmiVoiceChoice.SYSTEM
    override var wifiOnly: Boolean = true
    override var sourceTemplate: String = ""
    override var quality: AmiVoiceQuality = AmiVoiceQuality.NATURAL
}

/** Runs a coroutine only when the test pulls it, so a newer preference can win. */
private class QueuedDispatcher : CoroutineDispatcher() {
    private val tasks = ArrayDeque<Runnable>()

    override fun dispatch(context: CoroutineContext, block: Runnable) {
        synchronized(tasks) { tasks.addLast(block) }
    }

    fun size(): Int = synchronized(tasks) { tasks.size }

    fun takeFirst(): Runnable = synchronized(tasks) {
        check(tasks.isNotEmpty()) { "no queued coroutine" }
        tasks.removeFirst()
    }
}
