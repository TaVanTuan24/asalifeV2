package io.github.tavantuan24.asalife.tts

import android.content.Context
import android.speech.tts.TextToSpeech
import io.github.tavantuan24.asalife.platform.SpeechEngine
import io.github.tavantuan24.asalife.platform.SpeechResult
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Cancellation for the utterance about to enter [AndroidSpeechEngine.speak].
 * Posted on the calling thread and taken before the first suspend, then checked at enqueue.
 * A delegating [io.github.tavantuan24.asalife.platform.SpeechEngine] can block on that same
 * thread until [AndroidSpeechEngine.stop] has returned; the fresh epoch must not admit it.
 */
internal object SpeechAdmission {
    private val pending = ThreadLocal<(() -> Boolean)?>()

    fun prepare(stillAdmitted: () -> Boolean) {
        pending.set(stillAdmitted)
    }

    fun take(): () -> Boolean {
        val admitted = pending.get()
        pending.remove()
        return admitted ?: { true }
    }

    fun clear(expected: () -> Boolean) {
        if (pending.get() === expected) pending.remove()
    }
}

class AndroidSpeechEngine internal constructor(
    context: Context,
    private val openEngine: (Context, TextToSpeech.OnInitListener) -> TextToSpeech,
) : SpeechEngine {
    constructor(context: Context) : this(
        context,
        { appContext, listener -> TextToSpeech(appContext, listener) },
    )

    private val appContext = context.applicationContext
    private val lock = Any()
    private val ready = CompletableDeferred<Int>()
    private var engine: TextToSpeech? = null
    private val utterances = AtomicInteger()
    /** Retired by [stop] so a speak still waiting on the engine cannot enqueue later. */
    private var speechEpoch = 0L

    override suspend fun speak(text: String): SpeechResult {
        val spoken = text.trim()
        if (spoken.isEmpty()) return SpeechResult.Failure("empty")
        val stillAdmitted = SpeechAdmission.take()
        // Claim an epoch only if this utterance is still admitted. A rejected handoff must not
        // retire the replacement that already claimed the current epoch while init is pending.
        val mine = synchronized(lock) {
            if (stillAdmitted()) ++speechEpoch else null
        } ?: return SpeechResult.Success
        val tts = engine()
        val status = try {
            withTimeoutOrNull(4_000) { ready.await() }
        } catch (cancelled: CancellationException) {
            throw cancelled
        }
        // Same lock as stop: a stop that wins this section cannot be followed by an enqueue.
        return synchronized(lock) {
            if (mine != speechEpoch || !stillAdmitted()) {
                SpeechResult.Success
            } else if (status != TextToSpeech.SUCCESS) {
                SpeechResult.Failure("no_vi_voice")
            } else {
                val language = tts.setLanguage(Locale("vi", "VN"))
                if (language == TextToSpeech.LANG_MISSING_DATA || language == TextToSpeech.LANG_NOT_SUPPORTED) {
                    SpeechResult.Failure("no_vi_voice")
                } else {
                    val code = tts.speak(
                        spoken,
                        TextToSpeech.QUEUE_FLUSH,
                        null,
                        "asa-" + utterances.incrementAndGet(),
                    )
                    if (code == TextToSpeech.SUCCESS) SpeechResult.Success else SpeechResult.Failure("speak_failed")
                }
            }
        }
    }

    override fun stop() {
        synchronized(lock) {
            speechEpoch++
            engine?.stop()
        }
        SpeechMouth.systemStopped()
    }

    fun shutdown() {
        val current = synchronized(lock) {
            speechEpoch++
            val current = engine
            engine = null
            current
        }
        current?.stop()
        current?.shutdown()
        SpeechMouth.systemStopped()
    }

    private fun engine(): TextToSpeech {
        synchronized(lock) {
            engine?.let { return it }
            val created = openEngine(appContext) { status ->
                if (!ready.isCompleted) ready.complete(status)
            }
            created.setOnUtteranceProgressListener(SpeechMouth.systemListener)
            engine = created
            return created
        }
    }
}
