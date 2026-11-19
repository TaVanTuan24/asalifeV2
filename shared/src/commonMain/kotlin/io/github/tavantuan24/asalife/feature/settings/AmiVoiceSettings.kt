package io.github.tavantuan24.asalife.feature.settings

import kotlinx.coroutines.flow.StateFlow

enum class AmiVoiceChoice {
    SYSTEM,
    AMI,
}

/** Which Ami pack speaks: the full-precision v1 or the int8 "fast" variant. */
enum class AmiVoiceQuality {
    NATURAL,
    FAST,
}

/** Download state of the optional fast pack (only the changed graph is fetched). */
data class AmiFastPackUi(
    val ready: Boolean = false,
    val phase: AmiDownloadPhase = AmiDownloadPhase.IDLE,
    val bytesDone: Long = 0L,
    val bytesTotal: Long = 0L,
    val approxMegabytes: Int = 0,
    val problem: AmiPackProblem? = null,
)

enum class AmiDownloadPhase {
    IDLE,
    DOWNLOADING,
    PAUSED,
    VERIFYING,
    READY,
    FAILED,
}

enum class AmiPackProblem {
    HTML_INTERSTITIAL,
    NETWORK,
    HASH,
    SPACE,
    WIFI,
    CORRUPT,
    STORAGE,
}

data class AmiVoiceUiState(
    val packBytes: Long,
    val approxMegabytes: Int,
    val packReady: Boolean,
    val voice: AmiVoiceChoice,
    val effectiveVoice: AmiVoiceChoice,
    val wifiOnly: Boolean,
    val phase: AmiDownloadPhase,
    val bytesDone: Long,
    val bytesTotal: Long,
    val freeBytes: Long,
    val problem: AmiPackProblem?,
    val showSourceField: Boolean,
    val sourceTemplate: String,
    val showBenchmark: Boolean = false,
    val benchmarkResult: String? = null,
    val showQuality: Boolean = false,
    val quality: AmiVoiceQuality = AmiVoiceQuality.NATURAL,
    val fast: AmiFastPackUi = AmiFastPackUi(),
)

interface AmiVoiceSettings {
    val state: StateFlow<AmiVoiceUiState>
    fun setWifiOnly(enabled: Boolean)
    fun startDownload()
    fun pauseDownload()
    fun resumeDownload()
    fun cancelDownload()
    fun deletePack()
    fun selectVoice(choice: AmiVoiceChoice)
    fun setSourceTemplate(template: String)
    fun benchmark() {}
    fun selectQuality(quality: AmiVoiceQuality) {}
    fun startFastDownload() {}
    fun cancelFastDownload() {}
    fun deleteFastPack() {}
    fun preload() {}
}

fun effectiveAmiVoice(selected: AmiVoiceChoice, packReady: Boolean): AmiVoiceChoice =
    if (selected == AmiVoiceChoice.AMI && packReady) AmiVoiceChoice.AMI else AmiVoiceChoice.SYSTEM

/** Bytes to keep free beyond remaining content so one part can land beside the assembly. */
const val AMI_PACK_HEADROOM_BYTES: Long = 96L * 1024L * 1024L

/**
 * [packBytes] is additional content still to write. Callers subtract valid
 * partials and hard-linked sibling files first; copies and junk do not count.
 * This always keeps [AMI_PACK_HEADROOM_BYTES] on top of that remainder.
 */
fun canStartAmiDownload(
    wifiOnly: Boolean,
    onWifi: Boolean,
    freeBytes: Long,
    packBytes: Long,
): AmiPackProblem? {
    if (wifiOnly && !onWifi) return AmiPackProblem.WIFI
    if (freeBytes < packBytes + AMI_PACK_HEADROOM_BYTES) return AmiPackProblem.SPACE
    return null
}
