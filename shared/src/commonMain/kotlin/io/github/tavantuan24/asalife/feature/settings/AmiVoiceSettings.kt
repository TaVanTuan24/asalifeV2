package io.github.tavantuan24.asalife.feature.settings

import kotlinx.coroutines.flow.StateFlow

enum class AmiVoiceChoice {
    SYSTEM,
    AMI,
}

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
    val showTestPack: Boolean = false,
    val testPackSelected: Boolean = false,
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
    fun selectTestPack(enabled: Boolean) {}
    fun preload() {}
}

fun effectiveAmiVoice(selected: AmiVoiceChoice, packReady: Boolean): AmiVoiceChoice =
    if (selected == AmiVoiceChoice.AMI && packReady) AmiVoiceChoice.AMI else AmiVoiceChoice.SYSTEM

/** Bytes to keep free beyond the pack so one backbone part can land beside the install. */
const val AMI_PACK_HEADROOM_BYTES: Long = 96L * 1024L * 1024L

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
