package io.github.tavantuan24.asalife.alarm

import android.os.Looper
import io.github.tavantuan24.asalife.domain.alarm.AlarmAudioSource
import java.io.File
import java.time.Duration
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.assertEquals
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowMediaPlayer
import org.robolectric.shadows.util.DataSource

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class AlarmRingerSpeechTest {
    @Test
    fun speechDucksTheRingtoneAndReleasesAudioOnCompletionOrCancellation() = runBlocking {
        val app = RuntimeEnvironment.getApplication()
        val directory = app.createDeviceProtectedStorageContext().filesDir
        val chime = File(directory, "alarm_chime_loop_16s.ogg").apply { writeBytes(byteArrayOf(1)) }
        val clip = File(directory, "test-voice.wav")
        ShadowMediaPlayer.addMediaInfo(DataSource.toDataSource(chime.absolutePath), ShadowMediaPlayer.MediaInfo(16_000, 0))
        ShadowMediaPlayer.addMediaInfo(DataSource.toDataSource(clip.absolutePath), ShadowMediaPlayer.MediaInfo(1_000, 25))
        val players = CopyOnWriteArrayList<ShadowMediaPlayer>()
        ShadowMediaPlayer.setCreateListener { _, shadow -> players += shadow }

        val ringer = AlarmRinger(app)
        val looper = shadowOf(Looper.getMainLooper())
        try {
            assertEquals(AlarmAudioSource.BUNDLED, ringer.start(usePlaceholder = false))
            val ringtone = players.single()
            val finished = launch(start = CoroutineStart.UNDISPATCHED) { ringer.speak(listOf(clip)) }
            looper.idleFor(Duration.ofMillis(100))
            yield()
            assertEquals(0.25f, ringtone.leftVolume)
            looper.idleFor(Duration.ofSeconds(2))
            withTimeout(2_500) { finished.join() }
            assertEquals(1f, ringtone.leftVolume)
            assertEquals(ShadowMediaPlayer.State.END, players.last().state)

            val interrupted = launch(start = CoroutineStart.UNDISPATCHED) { ringer.speak(listOf(clip)) }
            looper.idleFor(Duration.ofMillis(100))
            yield()
            assertEquals(0.25f, ringtone.rightVolume)
            interrupted.cancelAndJoin()
            assertEquals(1f, ringtone.rightVolume)
            assertEquals(ShadowMediaPlayer.State.END, players.last().state)
        } finally {
            ringer.stop()
            ShadowMediaPlayer.setCreateListener(null)
        }
    }
}
