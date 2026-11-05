package io.github.tavantuan24.asalife.alarm

import android.content.pm.ServiceInfo

/**
 * The ringing service uses only [ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK].
 * `setAlarmClock` is already exempt from the background foreground-service
 * start restriction, so `systemExempted` is not declared (D7).
 * When that start is refused, the receiver posts the insistent notification fallback.
 */
object AlarmForegroundTypes {
    @Suppress("UNUSED_PARAMETER")
    fun attempts(exactGranted: Boolean): List<Int> =
        listOf(ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
}
