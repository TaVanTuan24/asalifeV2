package io.github.tavantuan24.asalife.tts.ami

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.StatFs
import android.util.Log
import io.github.tavantuan24.asalife.feature.settings.AmiDownloadPhase
import io.github.tavantuan24.asalife.feature.settings.AmiFastPackUi
import io.github.tavantuan24.asalife.feature.settings.AmiPackProblem
import io.github.tavantuan24.asalife.feature.settings.AmiVoiceChoice
import io.github.tavantuan24.asalife.feature.settings.AmiVoiceSettings
import io.github.tavantuan24.asalife.feature.settings.AmiVoiceQuality
import io.github.tavantuan24.asalife.feature.settings.AmiVoiceUiState
import io.github.tavantuan24.asalife.feature.settings.canStartAmiDownload
import io.github.tavantuan24.asalife.feature.settings.effectiveAmiVoice
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

interface AmiVoicePreferences {
    var voice: AmiVoiceChoice
    var wifiOnly: Boolean
    var sourceTemplate: String

    /** Which pack speaks once it is installed; the fast pack falls back to natural until then. */
    var quality: AmiVoiceQuality
        get() = AmiVoiceQuality.NATURAL
        set(_) {}
}

/** The optional int8 "Ami nhanh" pack, installed beside v1 and seeded from it. */
class AmiFastPack(val manifest: AmiPackManifest, val installer: PackInstaller)

class SharedPrefsAmiVoicePreferences(context: Context) : AmiVoicePreferences {
    private val prefs = context.applicationContext.getSharedPreferences("ami_voice", Context.MODE_PRIVATE)

    override var voice: AmiVoiceChoice
        get() = if (prefs.getString(KEY_VOICE, "system") == "ami") AmiVoiceChoice.AMI else AmiVoiceChoice.SYSTEM
        set(value) {
            prefs.edit().putString(KEY_VOICE, if (value == AmiVoiceChoice.AMI) "ami" else "system").apply()
        }

    override var wifiOnly: Boolean
        get() = prefs.getBoolean(KEY_WIFI, true)
        set(value) {
            prefs.edit().putBoolean(KEY_WIFI, value).apply()
        }

    override var sourceTemplate: String
        get() = prefs.getString(KEY_SOURCE, "").orEmpty()
        set(value) {
            prefs.edit().putString(KEY_SOURCE, value.trim()).apply()
        }

    override var quality: AmiVoiceQuality
        get() = amiQualityFrom(prefs)
        set(value) {
            prefs.edit()
                .putString(KEY_QUALITY, if (value == AmiVoiceQuality.FAST) QUALITY_FAST else QUALITY_NATURAL)
                .remove(KEY_LEGACY_VARIANT)
                .apply()
        }

    private companion object {
        const val KEY_VOICE = "voice"
        const val KEY_WIFI = "wifi_only"
        const val KEY_SOURCE = "source_template"
    }
}

class AmiVoiceController(
    private val manifest: AmiPackManifest,
    private val installer: PackInstaller,
    private val preferences: AmiVoicePreferences,
    private val onWifi: () -> Boolean,
    private val freeBytes: () -> Long,
    private val showSourceField: Boolean,
    private val benchmarkRun: () -> String = { "Không đo được" },
    private val preloadRun: () -> Unit = {},
    private val scope: CoroutineScope,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val fastPack: AmiFastPack? = null,
    private val closeEngines: () -> Unit = { AmiEngines.close() },
    private val watchNetwork: ((onChange: (Boolean) -> Unit) -> AutoCloseable)? = null,
) : AmiVoiceSettings {
    private val activeManifest: AmiPackManifest get() = manifest
    private val activeInstaller: PackInstaller get() = installer

    private var benchmarkText: String? = null
    private var fastControl = DownloadControl()
    private var fastJob: Job? = null
    private var fastUi = AmiFastPackUi()
    private val _state = MutableStateFlow(snapshot(phaseOverride = null, problem = null, bytesDone = 0L))
    override val state: StateFlow<AmiVoiceUiState> = _state.asStateFlow()
    private var control = DownloadControl()
    private var job: Job? = null
    /** Normal-pack failure kept until retry, cancel, or delete. Settings must not replace it with READY. */
    private var retainedProblem: AmiPackProblem? = null
    /** Explicit normal-pack pause. Kept with zero incoming bytes until resume, cancel, delete or install. */
    private var normalPaused = false
    private var networkWatch: AutoCloseable? = null

    init {
        networkWatch = watchNetwork?.invoke { onWifiNow -> onNetworkChanged(onWifiNow) }
        publish()
    }

    override fun setWifiOnly(enabled: Boolean) {
        preferences.wifiOnly = enabled
        _state.value = _state.value.copy(wifiOnly = enabled)
        val busy = job?.isActive == true || fastJob?.isActive == true
        if (busy && !transferAllowed()) {
            pauseForNetwork()
            return
        }
        if (busy) return
        publish()
    }

    override fun startDownload() {
        if (job?.isActive == true) return
        val resumingPause = normalPaused
        normalPaused = false
        control = DownloadControl()
        val active = control
        job = scope.launch {
            // Retained packs are hashed here. That read stays on the download dispatcher.
            val gate = withContext(dispatcher) { contentGate(activeInstaller, activeManifest.uploadBytes) }
            if (active.cancel) return@launch
            if (gate != null) {
                if (gate == AmiPackProblem.WIFI && retainedProblem == null && (readableIncoming() > 0L || resumingPause)) {
                    normalPaused = true
                    _state.value = snapshot(AmiDownloadPhase.PAUSED, AmiPackProblem.WIFI, readableIncoming())
                    return@launch
                }
                retainFailure(gate, readableIncoming())
                return@launch
            }
            retainedProblem = null
            _state.value = snapshot(AmiDownloadPhase.DOWNLOADING, null, activeInstaller.incomingBytes())
            val result = withContext(dispatcher) {
                activeInstaller.install(
                    control = active,
                    onProgress = { done, total ->
                        _state.value = snapshot(AmiDownloadPhase.DOWNLOADING, null, done).copy(bytesTotal = total)
                    },
                    onVerify = {
                        _state.value = snapshot(AmiDownloadPhase.VERIFYING, null, activeManifest.uploadBytes)
                    },
                    transferAllowed = { transferAllowed() },
                )
            }
            when (result) {
                InstallResult.Installed -> publish()
                InstallResult.Paused -> {
                    normalPaused = true
                    _state.value = snapshot(
                        AmiDownloadPhase.PAUSED,
                        if (transferAllowed()) null else AmiPackProblem.WIFI,
                        readableIncoming(),
                    )
                }
                InstallResult.Cancelled -> publish()
                is InstallResult.Failed -> retainFailure(result.problem, readableIncoming())
            }
        }
    }

    override fun pauseDownload() {
        control.pause = true
    }

    override fun resumeDownload() {
        startDownload()
    }

    override fun cancelDownload() {
        control.cancel = true
        val running = job
        scope.launch {
            running?.join()
            withContext(dispatcher) { activeInstaller.deleteIncoming() }
            retainedProblem = null
            normalPaused = false
            publish()
        }
    }

    override fun deletePack() {
        control.cancel = true
        val running = job
        scope.launch {
            running?.join()
            fastControl.cancel = true
            fastJob?.join()
            withContext(dispatcher) {
                closeEngines()
                activeInstaller.deleteAll()
                fastPack?.installer?.deleteAll()
            }
            preferences.voice = AmiVoiceChoice.SYSTEM
            preferences.quality = AmiVoiceQuality.NATURAL
            fastUi = AmiFastPackUi()
            retainedProblem = null
            normalPaused = false
            publish()
        }
    }

    override fun selectVoice(choice: AmiVoiceChoice) {
        if (choice == AmiVoiceChoice.AMI) {
            val ready = try {
                activeInstaller.verifiedInstalled()
            } catch (_: IOException) {
                keepStorageFailure()
                return
            }
            if (!ready) return
        }
        preferences.voice = choice
        publish()
        if (choice == AmiVoiceChoice.AMI) preload()
    }

    override fun setSourceTemplate(template: String) {
        preferences.sourceTemplate = template
        publish()
    }

    override fun selectQuality(quality: AmiVoiceQuality) {
        if (fastPack == null || preferences.quality == quality) return
        val engineChanges = fastPack.installer.verifiedInstalled()
        preferences.quality = quality
        benchmarkText = null
        publish()
        if (!engineChanges) return
        scope.launch {
            withContext(dispatcher) { closeEngines() }
            if (preferences.voice == AmiVoiceChoice.AMI) preload()
        }
    }

    override fun startFastDownload() {
        val pack = fastPack ?: return
        if (fastJob?.isActive == true) return
        fastControl = DownloadControl()
        val active = fastControl
        fastJob = scope.launch {
            val projected = withContext(dispatcher) {
                val seededBytes = pack.installer.seedableBytes()
                val deltaBytes = (pack.manifest.uploadBytes - seededBytes).coerceAtLeast(0L)
                Triple(contentGate(pack.installer, deltaBytes), seededBytes, deltaBytes)
            }
            val gate = projected.first
            val seeded = projected.second
            val delta = projected.third
            if (active.cancel) return@launch
            if (gate != null) {
                val resumable = gate == AmiPackProblem.WIFI &&
                    withContext(dispatcher) { runCatching { pack.installer.incomingBytes() > 0L }.getOrDefault(false) }
                fastUi = if (resumable) {
                    fastSnapshot(AmiDownloadPhase.PAUSED, AmiPackProblem.WIFI, fastUi.bytesDone)
                } else {
                    fastSnapshot(AmiDownloadPhase.FAILED, gate, 0L)
                }
                publish()
                return@launch
            }
            fastUi = fastSnapshot(AmiDownloadPhase.DOWNLOADING, null, 0L)
            publish()
            val result = withContext(dispatcher) {
                pack.installer.install(
                    control = active,
                    onProgress = { done, _ ->
                        publishFast(fastUi.copy(phase = AmiDownloadPhase.DOWNLOADING, bytesDone = (done - seeded).coerceIn(0L, delta)))
                    },
                    onVerify = {
                        publishFast(fastUi.copy(phase = AmiDownloadPhase.VERIFYING, bytesDone = delta))
                    },
                    transferAllowed = { transferAllowed() },
                )
            }
            fastUi = when (result) {
                InstallResult.Installed, InstallResult.Cancelled -> fastSnapshot(null, null, 0L)
                InstallResult.Paused -> fastSnapshot(
                    AmiDownloadPhase.PAUSED,
                    if (transferAllowed()) null else AmiPackProblem.WIFI,
                    fastUi.bytesDone,
                )
                is InstallResult.Failed -> fastSnapshot(AmiDownloadPhase.FAILED, result.problem, 0L)
            }
            if (result == InstallResult.Installed && preferences.quality == AmiVoiceQuality.FAST) {
                withContext(dispatcher) { closeEngines() }
                if (preferences.voice == AmiVoiceChoice.AMI) preload()
            }
            publish()
        }
    }

    override fun cancelFastDownload() {
        val pack = fastPack ?: return
        fastControl.cancel = true
        val running = fastJob
        scope.launch {
            running?.join()
            withContext(dispatcher) { pack.installer.deleteIncoming() }
            fastUi = fastSnapshot(null, null, 0L)
            publish()
        }
    }

    override fun deleteFastPack() {
        val pack = fastPack ?: return
        fastControl.cancel = true
        val running = fastJob
        scope.launch {
            running?.join()
            withContext(dispatcher) {
                closeEngines()
                pack.installer.deleteAll()
            }
            preferences.quality = AmiVoiceQuality.NATURAL
            fastUi = fastSnapshot(null, null, 0L)
            publish()
            if (preferences.voice == AmiVoiceChoice.AMI) preload()
        }
    }

    private fun publishFast(ui: AmiFastPackUi) {
        fastUi = ui
        _state.value = _state.value.copy(fast = ui)
    }

    private fun fastSnapshot(phase: AmiDownloadPhase?, problem: AmiPackProblem?, bytesDone: Long): AmiFastPackUi {
        val pack = fastPack ?: return AmiFastPackUi()
        val ready = runCatching { pack.installer.verifiedInstalled() }.getOrDefault(false)
        val delta = (pack.manifest.uploadBytes - runCatching { pack.installer.seedableBytes() }.getOrDefault(0L))
            .coerceAtLeast(0L)
        return AmiFastPackUi(
            ready = ready,
            phase = phase ?: if (ready) AmiDownloadPhase.READY else AmiDownloadPhase.IDLE,
            bytesDone = bytesDone,
            bytesTotal = delta,
            approxMegabytes = ((delta + MIB / 2) / MIB).toInt(),
            problem = problem,
        )
    }

    override fun benchmark() {
        benchmarkText = "Đang đo…"
        publish()
        scope.launch(dispatcher) {
            val text = runCatching { benchmarkRun() }.getOrElse { error ->
                Log.w(TAG, "benchmark failed", error)
                "Không đo được"
            }
            benchmarkText = text
            publish()
        }
    }

    override fun preload() {
        scope.launch(dispatcher) {
            runCatching { preloadRun() }
                .onFailure { error -> Log.w(TAG, "ami session preload failed", error) }
        }
    }

    /** Opens the sessions in the background when Ami is the chosen voice, so the first reply is not a cold load. */
    fun preloadIfSelected() {
        val ready = try {
            installer.verifiedInstalled()
        } catch (_: IOException) {
            keepStorageFailure()
            return
        }
        if (preferences.voice == AmiVoiceChoice.AMI && ready) preload()
    }

    fun close() {
        control.cancel = true
        fastControl.cancel = true
        installer.closeActiveTransfer()
        fastPack?.installer?.closeActiveTransfer()
        networkWatch?.close()
        networkWatch = null
        scope.coroutineContext[Job]?.cancel()
    }

    private fun transferAllowed(): Boolean = !preferences.wifiOnly || onWifi()

    /**
     * Space and Wi-Fi gate. [PackInstaller.remainingContentBytes] hashes retained files, which
     * can take long, so policy, connectivity and free space are read only after it.
     */
    private fun contentGate(installer: PackInstaller, fallbackBytes: Long): AmiPackProblem? {
        val packBytes = runCatching { installer.remainingContentBytes() }.getOrDefault(fallbackBytes)
        return canStartAmiDownload(
            wifiOnly = preferences.wifiOnly,
            onWifi = onWifi(),
            freeBytes = freeBytes(),
            packBytes = packBytes,
        )
    }

    private fun onNetworkChanged(onWifiNow: Boolean) {
        // The callback thread must not query ConnectivityManager. Recheck policy,
        // live connectivity, and job identity on the controller scope before pausing.
        val normal = job
        val fast = fastJob
        val busy = normal?.isActive == true || fast?.isActive == true
        if (!busy) {
            if (_state.value.phase != AmiDownloadPhase.PAUSED && fastUi.phase != AmiDownloadPhase.PAUSED) return
            scope.launch {
                if (job !== normal || fastJob !== fast) return@launch
                if (job?.isActive == true || fastJob?.isActive == true) return@launch
                val allowed = transferAllowed()
                val normalStale = _state.value.phase == AmiDownloadPhase.PAUSED &&
                    ((_state.value.problem == AmiPackProblem.WIFI) != !allowed)
                val fastStale = fastUi.phase == AmiDownloadPhase.PAUSED &&
                    ((fastUi.problem == AmiPackProblem.WIFI) != !allowed)
                if (normalStale || fastStale) publish()
            }
            return
        }
        if (!preferences.wifiOnly || onWifiNow) return
        scope.launch {
            if (!preferences.wifiOnly || onWifi()) return@launch
            if (normal?.isActive == true && job === normal) {
                control.pause = true
                installer.closeActiveTransfer()
            }
            if (fast?.isActive == true && fastJob === fast) {
                fastControl.pause = true
                fastPack?.installer?.closeActiveTransfer()
            }
        }
    }

    /** Stops both pack jobs without touching any other app connection. */
    private fun pauseForNetwork() {
        control.pause = true
        fastControl.pause = true
        installer.closeActiveTransfer()
        fastPack?.installer?.closeActiveTransfer()
    }

    private fun publish() {
        if (fastPack != null && fastJob?.isActive != true) {
            fastUi = when (fastUi.phase) {
                AmiDownloadPhase.FAILED -> fastUi
                AmiDownloadPhase.PAUSED -> fastUi.copy(
                    problem = if (transferAllowed()) null else AmiPackProblem.WIFI,
                )
                else -> pausedFastFromDisk() ?: fastSnapshot(null, null, 0L)
            }
        }
        retainedProblem?.let { retained ->
            val incoming = readableIncoming()
            val problem = try {
                activeInstaller.verifiedInstalled()
                retained
            } catch (_: IOException) {
                AmiPackProblem.STORAGE.also { retainedProblem = it }
            }
            _state.value = snapshot(AmiDownloadPhase.FAILED, problem, incoming)
            return
        }
        val ready = try {
            activeInstaller.verifiedInstalled()
        } catch (_: IOException) {
            retainFailure(AmiPackProblem.STORAGE, readableIncoming())
            return
        }
        if (!ready && preferences.voice == AmiVoiceChoice.AMI) {
            preferences.voice = AmiVoiceChoice.SYSTEM
        }
        val incoming = readableIncoming()
        val corrupt = try {
            activeInstaller.installedLooksCorrupt()
        } catch (_: IOException) {
            retainFailure(AmiPackProblem.STORAGE, incoming)
            return
        }
        val phase = when {
            // A paused replacement still has the previous pack installed.
            // Readiness must not hide Resume when Wi-Fi returns or the restriction is cleared.
            incoming > 0L && job?.isActive != true -> AmiDownloadPhase.PAUSED
            // A pause before the first byte keeps Resume when Wi-Fi returns or the restriction changes.
            normalPaused && job?.isActive != true -> AmiDownloadPhase.PAUSED
            ready -> AmiDownloadPhase.READY
            incoming > 0L -> AmiDownloadPhase.PAUSED
            corrupt -> AmiDownloadPhase.FAILED
            else -> AmiDownloadPhase.IDLE
        }
        val problem = when {
            corrupt && !ready -> AmiPackProblem.CORRUPT
            phase == AmiDownloadPhase.PAUSED && !transferAllowed() -> AmiPackProblem.WIFI
            else -> null
        }
        _state.value = snapshot(phase, problem, incoming)
    }

    private fun retainFailure(problem: AmiPackProblem, bytesDone: Long) {
        retainedProblem = problem
        _state.value = snapshot(AmiDownloadPhase.FAILED, problem, bytesDone)
    }

    private fun keepStorageFailure() {
        if (_state.value.phase != AmiDownloadPhase.FAILED || _state.value.problem != AmiPackProblem.STORAGE) {
            retainFailure(AmiPackProblem.STORAGE, readableIncoming())
        }
    }

    private fun readableIncoming(): Long = try {
        activeInstaller.incomingBytes()
    } catch (_: IOException) {
        0L
    }

    /** Startup has no in-memory pause. Incoming bytes are the paused transfer. */
    private fun pausedFastFromDisk(): AmiFastPackUi? {
        val pack = fastPack ?: return null
        val incoming = runCatching { pack.installer.incomingBytes() }.getOrDefault(0L)
        if (incoming <= 0L) return null
        val seeded = runCatching { pack.installer.seedableBytes() }.getOrDefault(0L)
        val delta = (pack.manifest.uploadBytes - seeded).coerceAtLeast(0L)
        val cap = if (delta > 0L) delta else incoming
        val done = (if (incoming > seeded) incoming - seeded else incoming).coerceIn(0L, cap)
        return fastSnapshot(
            AmiDownloadPhase.PAUSED,
            if (transferAllowed()) null else AmiPackProblem.WIFI,
            done,
        )
    }

    private fun snapshot(phaseOverride: AmiDownloadPhase?, problem: AmiPackProblem?, bytesDone: Long): AmiVoiceUiState {
        val ready = runCatching { activeInstaller.verifiedInstalled() }.getOrDefault(false)
        val selected = preferences.voice
        val phase = phaseOverride ?: if (ready) AmiDownloadPhase.READY else AmiDownloadPhase.IDLE
        return AmiVoiceUiState(
            packBytes = activeManifest.uploadBytes,
            approxMegabytes = activeManifest.approxMegabytes,
            packReady = ready,
            voice = selected,
            effectiveVoice = effectiveAmiVoice(selected, ready),
            wifiOnly = preferences.wifiOnly,
            phase = phase,
            bytesDone = bytesDone,
            bytesTotal = activeManifest.uploadBytes,
            freeBytes = runCatching { freeBytes() }.getOrDefault(0L),
            problem = problem,
            showSourceField = showSourceField,
            sourceTemplate = preferences.sourceTemplate,
            showBenchmark = showSourceField && ready,
            benchmarkResult = benchmarkText,
            showQuality = fastPack != null,
            quality = if (fastPack != null) preferences.quality else AmiVoiceQuality.NATURAL,
            fast = fastUi,
        )
    }

    companion object {
        private const val TAG = "AmiVoice"
        private const val MIB = 1024L * 1024L

        fun create(context: Context, showSourceField: Boolean): AmiVoiceController? {
            return try {
                val app = context.applicationContext
                val json = app.assets.open("ami/pack_manifest.json").bufferedReader().use { it.readText() }
                val manifest = AmiPackManifestParser.parse(json)
                val prefs = SharedPrefsAmiVoicePreferences(app)
                val root = File(app.filesDir, "ami-voice")
                root.mkdirs()
                val installer = PackInstaller(
                    root = root,
                    manifest = manifest,
                    transport = HttpPackTransport(),
                    urlFor = { fileId -> manifest.urlFor(fileId, prefs.sourceTemplate) },
                )
                val fastPack = loadFastPack(app, prefs, root)
                AmiVoiceController(
                    manifest = manifest,
                    installer = installer,
                    preferences = prefs,
                    onWifi = { app.isOnWifi() },
                    freeBytes = { StatFs(root.absolutePath).availableBytes },
                    showSourceField = showSourceField,
                    benchmarkRun = {
                        // Load and warm first; the load is shown apart and never counted.
                        val loadStarted = System.nanoTime()
                        val cold = !AmiEngines.isLoaded(app)
                        AmiEngines.preload(app)
                        val loadMs = (System.nanoTime() - loadStarted) / 1_000_000L
                        val sentences = amiSentences(AMI_BENCHMARK_TEXT)
                        fun run(): AmiSpeakReport = kotlinx.coroutines.runBlocking {
                            // Same text, same seed: every run makes the same frames, so runs compare.
                            val random = kotlin.random.Random(AMI_BENCHMARK_SEED)
                            AmiSentencePlayer(
                                synthesize = { text, cancelled -> AmiEngines.synthesize(app, text, cancelled) },
                                player = RealtimeSilentPlayer(),
                                cancelled = java.util.concurrent.atomic.AtomicBoolean(false),
                                streamSynthesize = { text, cancelled, onPcm, timing ->
                                    AmiEngines.synthesize(app, text, cancelled, onPcm, timing, random)
                                },
                            ).play(sentences)
                        }
                        run() // untimed: warms the whole pipeline (C4, codec stream, JIT)
                        val runs = ArrayList<AmiSpeakReport>(AMI_BENCHMARK_RUNS)
                        repeat(AMI_BENCHMARK_RUNS) {
                            // Short rest so one run's heat and GC do not spill into the next.
                            Thread.sleep(AMI_BENCHMARK_REST_MS)
                            runs += run()
                        }
                        val tag = if (amiInstalledDir(app).parentFile?.name == AMI_FAST_DIR) "[Asa nhanh] " else "[Asa tự nhiên] "
                        val line = amiBenchmarkSummary(tag, runs, loadMs = if (cold) loadMs else null)
                        Log.i(TAG, line)
                        line
                    },
                    preloadRun = { AmiEngines.preload(app) },
                    scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
                    fastPack = fastPack,
                    watchNetwork = { onChange -> watchWifi(app, onChange) },
                )
            } catch (error: Exception) {
                Log.e(TAG, "offline voice pack is unavailable", error)
                null
            }
        }
    }
}

/** The fast pack manifest ships in every build; unchanged files keep their v1 Drive ids. */
private fun loadFastPack(app: Context, prefs: SharedPrefsAmiVoicePreferences, v1Root: File): AmiFastPack? {
    val json = runCatching {
        app.assets.open("ami/pack_manifest_fast.json").bufferedReader().use { it.readText() }
    }.getOrNull() ?: return null
    val manifest = runCatching { AmiPackManifestParser.parse(json) }.getOrNull() ?: return null
    val root = File(app.filesDir, AMI_FAST_DIR)
    root.mkdirs()
    val installer = PackInstaller(
        root = root,
        manifest = manifest,
        transport = HttpPackTransport(),
        urlFor = { fileId -> manifest.urlFor(fileId, prefs.sourceTemplate) },
        seedFrom = File(v1Root, "installed"),
        legacyVersions = AMI_FAST_LEGACY_VERSIONS,
    )
    return AmiFastPack(manifest, installer)
}

private const val KEY_QUALITY = "voice_quality"
private const val KEY_LEGACY_VARIANT = "pack_variant"
private const val QUALITY_FAST = "fast"
private const val QUALITY_NATURAL = "natural"

/** Reads the saved quality; debug builds that used the int8 test switch count as fast. */
internal fun amiQualityFrom(prefs: android.content.SharedPreferences): AmiVoiceQuality {
    val saved = prefs.getString(KEY_QUALITY, null)
    if (saved != null) return if (saved == QUALITY_FAST) AmiVoiceQuality.FAST else AmiVoiceQuality.NATURAL
    return if (prefs.getString(KEY_LEGACY_VARIANT, null) == "int8_test") AmiVoiceQuality.FAST else AmiVoiceQuality.NATURAL
}

private fun watchWifi(app: Context, onChange: (Boolean) -> Unit): AutoCloseable {
    val manager = app.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onLost(network: Network) = onChange(false)

        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
            onChange(
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET),
            )
        }
    }
    return try {
        manager.registerDefaultNetworkCallback(callback)
        AutoCloseable { runCatching { manager.unregisterNetworkCallback(callback) } }
    } catch (_: RuntimeException) {
        AutoCloseable { }
    }
}

private fun Context.isOnWifi(): Boolean {
    val manager = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val network = manager.activeNetwork ?: return false
    val capabilities = manager.getNetworkCapabilities(network) ?: return false
    return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
}

internal const val AMI_BENCHMARK_TEXT = "Chào bạn! Hôm nay thế nào?"
internal const val AMI_BENCHMARK_SEED = 20_26L
internal const val AMI_BENCHMARK_RUNS = 5
internal const val AMI_BENCHMARK_REST_MS = 800L

/**
 * Benchmark output: takes as long as the audio would play, like a real
 * AudioTrack, but makes no sound, so five runs neither repeat the phrase
 * aloud nor depend on the speaker path.
 */
private class RealtimeSilentPlayer : PcmPlayer {
    override fun write(samples: FloatArray, sampleRate: Int) {
        Thread.sleep(samples.size * 1000L / sampleRate)
    }

    override fun stop() = Unit
}
