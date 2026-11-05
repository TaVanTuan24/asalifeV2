package io.github.tavantuan24.asalife.domain.alarm

import kotlin.test.Test
import kotlin.test.assertEquals

class AlarmSoundFallbackTest {
    @Test
    fun choosesBundledThenRingtoneThenVibration() {
        assertEquals(AlarmAudioSource.BUNDLED, selectAlarmAudio(chimeReady = true, ringtoneReady = true))
        assertEquals(AlarmAudioSource.SYSTEM_RINGTONE, selectAlarmAudio(chimeReady = false, ringtoneReady = true))
        assertEquals(AlarmAudioSource.VIBRATE_AND_SHOW, selectAlarmAudio(chimeReady = false, ringtoneReady = false))
    }
}
