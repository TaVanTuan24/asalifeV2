package io.github.tavantuan24.asalife.tts.ami

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.roundToInt

/** Streaming PCM output. Tests substitute a fake so a blocked write can be ordered. */
internal interface PcmOutput {
    fun write(pcm: ShortArray, offset: Int, size: Int): Int
    fun play()
    fun pause()
    fun flush()
    fun release()
    fun playState(): Int
}

/**
 * Plays synthesized speech. [stop] pauses the active track immediately and
 * does not wait for a blocked [PcmOutput.write] to drain. The native track
 * is released only after that writer has left, so a write never touches a
 * released track. A later playback gets a fresh track. A write is admitted
 * only if its generation is still current. Writers of one track take turns on
 * a lock [stop] does not take, and a writer that waited rechecks retirement
 * before it touches the track.
 */
class AndroidPcmPlayer internal constructor(
    private val createOutput: (Int) -> PcmOutput,
) : PcmPlayer {
    constructor() : this(::AndroidPcmOutput)

    private val lock = Any()
    private var active: OutputSession? = null
    private var epoch = 0L

    override fun generation(): Long = synchronized(lock) { epoch }

    override fun write(samples: FloatArray, sampleRate: Int) {
        if (samples.isEmpty()) return
        // Bind before conversion. Stop during that work must not let this write adopt the new epoch.
        write(samples, sampleRate, generation())
    }

    override fun write(samples: FloatArray, sampleRate: Int, generation: Long) {
        if (samples.isEmpty()) return
        val pcm = ShortArray(samples.size) { index ->
            (samples[index] * 32768f).roundToInt().coerceIn(-32768, 32767).toShort()
        }
        val session = begin(sampleRate, generation) ?: return
        try {
            // stop pauses this track without taking writeLock, so a blocked write cannot freeze it.
            synchronized(session.writeLock) {
                var offset = 0
                while (offset < pcm.size && !stopped(session)) {
                    val wrote = session.output.write(pcm, offset, pcm.size - offset)
                    if (wrote <= 0) break
                    offset += wrote
                }
            }
        } finally {
            end(session)
        }
    }

    override fun stop() {
        val session = synchronized(lock) {
            epoch += 1
            val current = active
            active = null
            if (current != null) current.stopRequested = true
            current
        } ?: return
        interrupt(session)
    }

    private fun begin(sampleRate: Int, generation: Long): OutputSession? {
        val retired = synchronized(lock) {
            if (epoch != generation) return null
            val current = active
            if (current != null && current.rate == sampleRate && !current.stopRequested) {
                if (current.output.playState() != AudioTrack.PLAYSTATE_PLAYING) current.output.play()
                current.writers += 1
                return current
            }
            if (current != null) {
                active = null
                current.stopRequested = true
            }
            current
        }
        if (retired != null) interrupt(retired)
        val created = createOutput(sampleRate)
        try {
            created.play()
        } catch (error: RuntimeException) {
            created.release()
            throw error
        }
        val session = synchronized(lock) {
            if (epoch != generation || active != null) {
                null
            } else {
                OutputSession(created, sampleRate).also {
                    it.writers = 1
                    active = it
                }
            }
        }
        if (session == null) created.release()
        return session
    }

    /** Pause unblocks a streaming write. Release waits until that writer leaves. */
    private fun interrupt(session: OutputSession) {
        session.output.pause()
        session.output.flush()
        synchronized(lock) { session.interrupted = true }
        releaseIfIdle(session)
    }

    private fun end(session: OutputSession) {
        synchronized(lock) { session.writers -= 1 }
        releaseIfIdle(session)
    }

    private fun releaseIfIdle(session: OutputSession) {
        val output = synchronized(lock) {
            if (session.writers == 0 && session.stopRequested && session.interrupted && !session.released) {
                session.released = true
                session.output
            } else {
                null
            }
        } ?: return
        output.release()
    }

    private fun stopped(session: OutputSession): Boolean = synchronized(lock) { session.stopRequested }

    private class OutputSession(
        val output: PcmOutput,
        val rate: Int,
    ) {
        /** Serializes writers. [AndroidPcmPlayer.stop] must never acquire this. */
        val writeLock = Any()
        var writers: Int = 0
        var stopRequested: Boolean = false
        var interrupted: Boolean = false
        var released: Boolean = false
    }
}

private class AndroidPcmOutput(sampleRate: Int) : PcmOutput {
    private val track: AudioTrack

    init {
        val min = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(sampleRate)
        track = AudioTrack.Builder()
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
    }

    override fun write(pcm: ShortArray, offset: Int, size: Int): Int = track.write(pcm, offset, size)

    override fun play() = track.play()

    override fun pause() = track.pause()

    override fun flush() = track.flush()

    override fun release() = track.release()

    override fun playState(): Int = track.playState
}
