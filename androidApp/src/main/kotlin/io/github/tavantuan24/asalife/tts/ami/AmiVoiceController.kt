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
}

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
    private val benchmarkRun: () -> Unit = {},
    private val scope: CoroutineScope,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : AmiVoiceSettings {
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
            packBytes = manifest.uploadBytes,
        )
        if (gate != null) {
            _state.value = snapshot(AmiDownloadPhase.FAILED, gate, installer.incomingBytes())
            return
        }
        control = DownloadControl()
        val active = control
        job = scope.launch {
            _state.value = snapshot(AmiDownloadPhase.DOWNLOADING, null, installer.incomingBytes())
            val result = withContext(dispatcher) {
                installer.install(
                    control = active,
                    onProgress = { done, total ->
                        _state.value = snapshot(AmiDownloadPhase.DOWNLOADING, null, done).copy(bytesTotal = total)
                    },
                    onVerify = {
                        _state.value = snapshot(AmiDownloadPhase.VERIFYING, null, manifest.uploadBytes)
                    },
                )
            }
            when (result) {
                InstallResult.Installed -> publish()
                InstallResult.Paused -> _state.value = snapshot(AmiDownloadPhase.PAUSED, null, installer.incomingBytes())
                InstallResult.Cancelled -> publish()
                is InstallResult.Failed -> _state.value = snapshot(AmiDownloadPhase.FAILED, result.problem, installer.incomingBytes())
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
            withContext(dispatcher) { installer.deleteIncoming() }
            publish()
        }
    }

    override fun deletePack() {
        control.cancel = true
        val running = job
        scope.launch {
            running?.join()
            withContext(dispatcher) {
                AmiEngines.close()
                installer.deleteAll()
            }
            preferences.voice = AmiVoiceChoice.SYSTEM
            publish()
        }
    }

    override fun selectVoice(choice: AmiVoiceChoice) {
        if (choice == AmiVoiceChoice.AMI && !installer.verifiedInstalled()) return
        preferences.voice = choice
        publish()
    }

    override fun setSourceTemplate(template: String) {
        preferences.sourceTemplate = template
        publish()
    }

    override fun benchmark() {
        scope.launch(dispatcher) {
            runCatching { benchmarkRun() }
                .onFailure { error -> Log.w(TAG, "benchmark failed", error) }
        }
    }

    fun close() {
        control.cancel = true
        scope.coroutineContext[Job]?.cancel()
    }

    private fun publish() {
        val ready = installer.verifiedInstalled()
        if (!ready && preferences.voice == AmiVoiceChoice.AMI) {
            preferences.voice = AmiVoiceChoice.SYSTEM
        }
        val incoming = installer.incomingBytes()
        val corrupt = installer.installedLooksCorrupt()
        val phase = when {
            ready -> AmiDownloadPhase.READY
            incoming > 0L -> AmiDownloadPhase.PAUSED
            corrupt -> AmiDownloadPhase.FAILED
            else -> AmiDownloadPhase.IDLE
        }
        _state.value = snapshot(phase, if (corrupt && !ready) AmiPackProblem.CORRUPT else null, incoming)
    }

    private fun snapshot(phaseOverride: AmiDownloadPhase?, problem: AmiPackProblem?, bytesDone: Long): AmiVoiceUiState {
        val ready = runCatching { installer.verifiedInstalled() }.getOrDefault(false)
        val selected = preferences.voice
        val phase = phaseOverride ?: if (ready) AmiDownloadPhase.READY else AmiDownloadPhase.IDLE
        return AmiVoiceUiState(
            packBytes = manifest.uploadBytes,
            approxMegabytes = manifest.approxMegabytes,
            packReady = ready,
            voice = selected,
            effectiveVoice = effectiveAmiVoice(selected, ready),
            wifiOnly = preferences.wifiOnly,
            phase = phase,
            bytesDone = bytesDone,
            bytesTotal = manifest.uploadBytes,
            freeBytes = runCatching { freeBytes() }.getOrDefault(0L),
            problem = problem,
            showSourceField = showSourceField,
            sourceTemplate = preferences.sourceTemplate,
            showBenchmark = showSourceField && ready,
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
                AmiVoiceController(
                    manifest = manifest,
                    installer = installer,
                    preferences = prefs,
                    onWifi = { app.isOnWifi() },
                    freeBytes = { StatFs(root.absolutePath).availableBytes },
                    showSourceField = showSourceField,
                    benchmarkRun = {
                        val started = System.nanoTime()
                        val raw = AmiEngines.synthesize(app, "Chào bạn!") { false }
                        val audio = C4FinalProcessor.process(raw, C4FinalProcessor.SAMPLE_RATE)
                        val seconds = audio.size / C4FinalProcessor.SAMPLE_RATE.toDouble()
                        val rtf = if (seconds > 0.0) (System.nanoTime() - started) / 1_000_000_000.0 / seconds else 0.0
                        Log.i(TAG, "benchmark chars=9 dur_s=$seconds rtf=$rtf samples=${audio.size}")
                    },
                    scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
                )
            } catch (error: Exception) {
                Log.e(TAG, "offline voice pack is unavailable", error)
                null
            }
        }
    }
}

private fun Context.isOnWifi(): Boolean {
    val manager = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val network = manager.activeNetwork ?: return false
    val capabilities = manager.getNetworkCapabilities(network) ?: return false
    return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
}
