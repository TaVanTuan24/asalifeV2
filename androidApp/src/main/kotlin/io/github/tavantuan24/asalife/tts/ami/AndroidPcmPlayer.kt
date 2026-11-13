package io.github.tavantuan24.asalife.tts.ami

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.roundToInt

class AndroidPcmPlayer : PcmPlayer {
    private val lock = Any()
    private var track: AudioTrack? = null
    private var rate = 0

    override fun write(samples: FloatArray, sampleRate: Int) {
        if (samples.isEmpty()) return
        val pcm = ShortArray(samples.size) { index ->
            (samples[index] * 32768f).roundToInt().coerceIn(-32768, 32767).toShort()
        }
        synchronized(lock) {
            val audio = track(sampleRate)
            var offset = 0
            while (offset < pcm.size) {
                val wrote = audio.write(pcm, offset, pcm.size - offset)
                if (wrote <= 0) break
                offset += wrote
            }
        }
    }

    override fun stop() {
        synchronized(lock) {
            track?.pause()
            track?.flush()
            track?.release()
            track = null
            rate = 0
        }
    }

    private fun track(sampleRate: Int): AudioTrack {
        val current = track
        if (current != null && rate == sampleRate) {
            if (current.playState != AudioTrack.PLAYSTATE_PLAYING) current.play()
            return current
        }
        current?.release()
        val min = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(sampleRate)
        val created = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setBufferSizeInBytes(min)
            .build()
        created.play()
        track = created
        rate = sampleRate
        return created
    }
}
