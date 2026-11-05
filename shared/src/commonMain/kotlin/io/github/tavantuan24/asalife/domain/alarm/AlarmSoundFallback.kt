package io.github.tavantuan24.asalife.domain.alarm

enum class AlarmAudioSource {
    BUNDLED,
    SYSTEM_RINGTONE,
    VIBRATE_AND_SHOW,
}

/**
 * Bundled chime first, then the platform alarm ringtone, then vibration plus
 * a visible alarm. Nothing in this choice uses the network.
 */
fun selectAlarmAudio(chimeReady: Boolean, ringtoneReady: Boolean): AlarmAudioSource = when {
    chimeReady -> AlarmAudioSource.BUNDLED
    ringtoneReady -> AlarmAudioSource.SYSTEM_RINGTONE
    else -> AlarmAudioSource.VIBRATE_AND_SHOW
}
