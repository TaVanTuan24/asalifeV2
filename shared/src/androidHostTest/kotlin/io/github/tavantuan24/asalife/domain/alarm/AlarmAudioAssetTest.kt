package io.github.tavantuan24.asalife.domain.alarm

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class AlarmAudioAssetTest {
    @Test
    fun bundledChimeAndGreeting_arePresent() {
        val dir = listOf(
            File("src/commonMain/composeResources/files/audio"),
            File("shared/src/commonMain/composeResources/files/audio"),
        ).first { it.isDirectory }
        assertTrue(File(dir, "alarm_chime_loop_16s.ogg").length() > 0L)
        assertTrue(File(dir, "voice_wakeup_greeting.ogg").length() > 0L)
    }
}
