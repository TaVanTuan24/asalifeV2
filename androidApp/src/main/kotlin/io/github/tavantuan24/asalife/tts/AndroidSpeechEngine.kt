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

class AndroidSpeechEngine(
    context: Context,
) : SpeechEngine {
    private val appContext = context.applicationContext
    private val lock = Any()
    private val ready = CompletableDeferred<Int>()
    private var engine: TextToSpeech? = null
    private val utterances = AtomicInteger()

    override suspend fun speak(text: String): SpeechResult {
        val spoken = text.trim()
        if (spoken.isEmpty()) return SpeechResult.Failure("empty")
        val tts = engine()
        val status = try {
            withTimeoutOrNull(4_000) { ready.await() }
        } catch (cancelled: CancellationException) {
            throw cancelled
        }
        if (status != TextToSpeech.SUCCESS) return SpeechResult.Failure("no_vi_voice")
        val language = tts.setLanguage(Locale("vi", "VN"))
        if (language == TextToSpeech.LANG_MISSING_DATA || language == TextToSpeech.LANG_NOT_SUPPORTED) {
            return SpeechResult.Failure("no_vi_voice")
        }
        val code = tts.speak(spoken, TextToSpeech.QUEUE_FLUSH, null, "asa-" + utterances.incrementAndGet())
        return if (code == TextToSpeech.SUCCESS) SpeechResult.Success else SpeechResult.Failure("speak_failed")
    }

    override fun stop() {
        engine?.stop()
    }

    fun shutdown() {
        val current = engine
        engine = null
        current?.shutdown()
    }

    private fun engine(): TextToSpeech {
        synchronized(lock) {
            engine?.let { return it }
            val created = TextToSpeech(appContext) { status ->
                if (!ready.isCompleted) ready.complete(status)
            }
            engine = created
            return created
        }
    }
}
