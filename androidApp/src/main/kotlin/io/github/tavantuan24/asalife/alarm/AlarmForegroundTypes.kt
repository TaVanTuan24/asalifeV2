package io.github.tavantuan24.asalife.alarm

import android.content.pm.ServiceInfo
import android.os.Build

/**
 * On API 34 and newer, an app that holds SCHEDULE_EXACT_ALARM may run an
 * alarm-ringing foreground service as [ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED].
 * That is the type Android documents for this exemption, so an exact-alarm
 * broadcast is allowed to start the service while the device is idle.
 *
 * mediaPlayback stays as well: the service plays the alarm, and it is the
 * valid fallback when the exemption is refused or exact alarms are not granted.
 * Below API 34 only mediaPlayback exists. The manifest declares both.
 */
object AlarmForegroundTypes {
    fun attempts(exactGranted: Boolean): List<Int> {
        val media = ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        if (Build.VERSION.SDK_INT < 34 || !exactGranted) return listOf(media)
        val exempted = ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED
        return listOf(exempted or media, media)
    }
}
