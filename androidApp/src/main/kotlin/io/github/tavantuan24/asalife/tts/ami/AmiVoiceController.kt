package io.github.tavantuan24.asalife.tts.ami

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.StatFs
import android.util.Log
import io.github.tavantuan24.asalife.feature.settings.AmiDownloadPhase
import io.github.tavantuan24.asalife.feature.settings.AmiPackProblem
import io.github.tavantuan24.asalife.feature.settings.AmiVoiceChoice
import io.github.tavantuan24.asalife.feature.settings.AmiVoiceSettings
import io.github.tavantuan24.asalife.feature.settings.AmiVoiceUiState
import io.github.tavantuan24.asalife.feature.settings.canStartAmiDownload
import io.github.tavantuan24.asalife.feature.settings.effectiveAmiVoice
import java.io.File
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

    /** Debug-only pack switch: [PACK_V1] or [PACK_INT8_TEST]. */
    var packVariant: String
        get() = PACK_V1
        set(_) {}
}

const val PACK_V1 = "v1"
const val PACK_INT8_TEST = "int8_test"

/** A second, debug-only pack (int8 test) installed beside v1. */
class AmiTestPack(val manifest: AmiPackManifest, val installer: PackInstaller)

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

    override var packVariant: String
        get() = if (prefs.getString(KEY_VARIANT, PACK_V1) == PACK_INT8_TEST) PACK_INT8_TEST else PACK_V1
        set(value) {
            prefs.edit().putString(KEY_VARIANT, if (value == PACK_INT8_TEST) PACK_INT8_TEST else PACK_V1).apply()
        }

    private companion object {
        const val KEY_VARIANT = "pack_variant"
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
    private val testPack: AmiTestPack? = null,
    private val closeEngines: () -> Unit = { AmiEngines.close() },
) : AmiVoiceSettings {
    private val usingTestPack: Boolean
        get() = testPack != null && preferences.packVariant == PACK_INT8_TEST
    private val activeManifest: AmiPackManifest
        get() = if (usingTestPack) testPack!!.manifest else manifest
    private val activeInstaller: PackInstaller
        get() = if (usingTestPack) testPack!!.installer else installer

    private var benchmarkText: String? = null
    private val _state = MutableStateFlow(snapshot(phaseOverride = null, problem = null, bytesDone = 0L))
    override val state: StateFlow<AmiVoiceUiState> = _state.asStateFlow()
    private var control = DownloadControl()
    private var job: Job? = null

    init {
        publish()
    }

    override fun setWifiOnly(enabled: Boolean) {
        preferences.wifiOnly = enabled
        publish()
    }

    override fun startDownload() {
        if (job?.isActive == true) return
        val gate = canStartAmiDownload(
            wifiOnly = preferences.wifiOnly,
            onWifi = onWifi(),
            freeBytes = freeBytes(),
            packBytes = (activeManifest.uploadBytes - activeInstaller.seedableBytes()).coerceAtLeast(0L),
        )
        if (gate != null) {
            _state.value = snapshot(AmiDownloadPhase.FAILED, gate, activeInstaller.incomingBytes())
            return
        }
        control = DownloadControl()
        val active = control
        job = scope.launch {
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
                )
            }
            when (result) {
                InstallResult.Installed -> publish()
                InstallResult.Paused -> _state.value = snapshot(AmiDownloadPhase.PAUSED, null, activeInstaller.incomingBytes())
                InstallResult.Cancelled -> publish()
                is InstallResult.Failed -> _state.value = snapshot(AmiDownloadPhase.FAILED, result.problem, activeInstaller.incomingBytes())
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
            publish()
        }
    }

    override fun deletePack() {
        control.cancel = true
        val running = job
        scope.launch {
            running?.join()
            withContext(dispatcher) {
                closeEngines()
                activeInstaller.deleteAll()
            }
            preferences.voice = AmiVoiceChoice.SYSTEM
            publish()
        }
    }

    override fun selectVoice(choice: AmiVoiceChoice) {
        if (choice == AmiVoiceChoice.AMI && !activeInstaller.verifiedInstalled()) return
        preferences.voice = choice
        publish()
        if (choice == AmiVoiceChoice.AMI) preload()
    }

    override fun setSourceTemplate(template: String) {
        preferences.sourceTemplate = template
        publish()
    }

    override fun selectTestPack(enabled: Boolean) {
        if (testPack == null || job?.isActive == true) return
        val wanted = if (enabled) PACK_INT8_TEST else PACK_V1
        if (preferences.packVariant == wanted) return
        scope.launch {
            withContext(dispatcher) { closeEngines() }
            preferences.packVariant = wanted
            benchmarkText = null
            publish()
            if (preferences.voice == AmiVoiceChoice.AMI) preload()
        }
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

    fun close() {
        control.cancel = true
        scope.coroutineContext[Job]?.cancel()
    }

    private fun publish() {
        val ready = activeInstaller.verifiedInstalled()
        if (!ready && preferences.voice == AmiVoiceChoice.AMI) {
            preferences.voice = AmiVoiceChoice.SYSTEM
        }
        val incoming = activeInstaller.incomingBytes()
        val corrupt = activeInstaller.installedLooksCorrupt()
        val phase = when {
            ready -> AmiDownloadPhase.READY
            incoming > 0L -> AmiDownloadPhase.PAUSED
            corrupt -> AmiDownloadPhase.FAILED
            else -> AmiDownloadPhase.IDLE
        }
        _state.value = snapshot(phase, if (corrupt && !ready) AmiPackProblem.CORRUPT else null, incoming)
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
            showTestPack = testPack != null,
            testPackSelected = usingTestPack,
        )
    }

    companion object {
        private const val TAG = "AmiVoice"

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
                val testPack = if (showSourceField) loadTestPack(app, prefs, root) else null
                AmiVoiceController(
                    manifest = manifest,
                    installer = installer,
                    preferences = prefs,
                    onWifi = { app.isOnWifi() },
                    freeBytes = { StatFs(root.absolutePath).availableBytes },
                    showSourceField = showSourceField,
                    benchmarkRun = {
                        val player = AndroidPcmPlayer()
                        try {
                            val report = kotlinx.coroutines.runBlocking {
                                AmiSentencePlayer(
                                    synthesize = { text, cancelled -> AmiEngines.synthesize(app, text, cancelled) },
                                    player = player,
                                    cancelled = java.util.concurrent.atomic.AtomicBoolean(false),
                                    streamSynthesize = { text, cancelled, onPcm, timing ->
                                        AmiEngines.synthesize(app, text, cancelled, onPcm, timing)
                                    },
                                ).play(amiSentences("Chào bạn! Hôm nay thế nào?"))
                            }
                            val line = (if (prefs.packVariant == PACK_INT8_TEST && testPack != null) "[int8] " else "") + report.summary()
                            Log.i(TAG, line)
                            line
                        } finally {
                            player.stop()
                        }
                    },
                    preloadRun = { AmiEngines.preload(app) },
                    scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
                    testPack = testPack,
                )
            } catch (error: Exception) {
                Log.e(TAG, "offline voice pack is unavailable", error)
                null
            }
        }
    }
}

/** Debug builds ship ami/pack_manifest_int8_test.json; release has no such asset. */
private fun loadTestPack(app: Context, prefs: SharedPrefsAmiVoicePreferences, v1Root: File): AmiTestPack? {
    val json = runCatching {
        app.assets.open("ami/pack_manifest_int8_test.json").bufferedReader().use { it.readText() }
    }.getOrNull() ?: return null
    val manifest = AmiPackManifestParser.parse(json)
    val root = File(app.filesDir, AMI_INT8_TEST_DIR)
    root.mkdirs()
    val installer = PackInstaller(
        root = root,
        manifest = manifest,
        transport = HttpPackTransport(),
        urlFor = { fileId -> manifest.urlFor(fileId, prefs.sourceTemplate) },
        seedFrom = File(v1Root, "installed"),
    )
    return AmiTestPack(manifest, installer)
}

private fun Context.isOnWifi(): Boolean {
    val manager = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val network = manager.activeNetwork ?: return false
    val capabilities = manager.getNetworkCapabilities(network) ?: return false
    return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
}
