package io.github.tavantuan24.asalife.tts

import android.speech.tts.TextToSpeech
import io.github.tavantuan24.asalife.feature.settings.AmiVoiceChoice
import io.github.tavantuan24.asalife.platform.SpeechEngine
import io.github.tavantuan24.asalife.platform.SpeechResult
import io.github.tavantuan24.asalife.tts.ami.PcmPlayer
import io.github.tavantuan24.asalife.tts.ami.SelectingSpeechEngine
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowTextToSpeech

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class AndroidSpeechEngineTest {
    @Before
    fun vietnameseVoice() {
        ShadowTextToSpeech.addLanguageAvailability(Locale("vi", "VN"))
    }

    @After
    fun resetSpeech() {
        ShadowTextToSpeech.reset()
    }

    @Test
    fun stop_duringInit_doesNotEnqueueDirectSpeech() {
        val held = HeldSystemSpeech()
        held.assertStoppedThenSpeaksAgain(held.engine)
    }

    @Test
    fun stop_duringInit_doesNotEnqueueSystemVoice() {
        val held = HeldSystemSpeech()
        val selector = held.selector(ami = false)
        held.assertStoppedThenSpeaksAgain(selector)
    }

    @Test
    fun stop_duringInit_doesNotEnqueueAmiFallback() {
        val held = HeldSystemSpeech()
        val selector = held.selector(ami = true)
        held.assertStoppedThenSpeaksAgain(selector)
    }

    @Test
    fun stop_duringSystemVoiceHandoff_doesNotEnqueue() {
        assertStopDuringHandoffDropsUtterance(ami = false)
    }

    @Test
    fun stop_duringFallbackHandoff_doesNotEnqueue() {
        assertStopDuringHandoffDropsUtterance(ami = true)
    }

    @Test
    fun rejectedRetiredSpeech_doesNotSuppressReplacement() {
        val retiredEntered = CountDownLatch(1)
        val releaseRetired = CountDownLatch(1)
        val opened = CountDownLatch(1)
        val context = RuntimeEnvironment.getApplication()
        val tts = TextToSpeech(context, TextToSpeech.OnInitListener { })
        lateinit var listener: TextToSpeech.OnInitListener
        val engine = AndroidSpeechEngine(context) { _, ready ->
            listener = ready
            opened.countDown()
            tts
        }
        val system = object : SpeechEngine {
            override suspend fun speak(text: String): SpeechResult {
                if (text == "Xin chào") {
                    retiredEntered.countDown()
                    if (!releaseRetired.await(3, TimeUnit.SECONDS)) error("retired handoff not released")
                }
                return engine.speak(text)
            }

            override fun stop() {
                engine.stop()
            }
        }
        val selector = SelectingSpeechEngine(
            system = system,
            player = object : PcmPlayer {
                override fun write(samples: FloatArray, sampleRate: Int) = Unit
                override fun stop() = Unit
            },
            voice = { AmiVoiceChoice.AMI },
            packReady = { true },
            synthesize = { _, _ -> error("onnx") },
        )
        try {
            runBlocking {
                var retiredResult: SpeechResult? = null
                val retired = launch(Dispatchers.Default) {
                    retiredResult = selector.speak("Xin chào")
                }
                assertTrue(retiredEntered.await(3, TimeUnit.SECONDS), "retired speech did not reach the handoff")
                selector.stop()
                var replacementResult: SpeechResult? = null
                val replacement = launch(Dispatchers.Default) {
                    replacementResult = selector.speak("Tiếp")
                }
                assertTrue(opened.await(3, TimeUnit.SECONDS), "replacement did not reach pending init")
                releaseRetired.countDown()
                val retiredFinished = withTimeoutOrNull(3_000) { retired.join() }
                listener.onInit(TextToSpeech.SUCCESS)
                if (retiredFinished == null) retired.join()
                replacement.join()
                assertEquals(SpeechResult.Success, retiredResult)
                assertEquals(SpeechResult.Success, replacementResult)
                assertEquals(listOf("Tiếp"), shadowOf(tts).spokenTextList)
            }
        } finally {
            releaseRetired.countDown()
        }
    }

    private fun assertStopDuringHandoffDropsUtterance(ami: Boolean) {
        val entered = CountDownLatch(1)
        val proceed = CountDownLatch(1)
        val context = RuntimeEnvironment.getApplication()
        val tts = TextToSpeech(context, TextToSpeech.OnInitListener { })
        val engine = AndroidSpeechEngine(context) { _, ready ->
            ready.onInit(TextToSpeech.SUCCESS)
            tts
        }
        val system = object : SpeechEngine {
            override suspend fun speak(text: String): SpeechResult {
                entered.countDown()
                if (!proceed.await(3, TimeUnit.SECONDS)) error("handoff not released")
                return engine.speak(text)
            }

            override fun stop() {
                engine.stop()
            }
        }
        val selector = SelectingSpeechEngine(
            system = system,
            player = object : PcmPlayer {
                override fun write(samples: FloatArray, sampleRate: Int) = Unit
                override fun stop() = Unit
            },
            voice = { if (ami) AmiVoiceChoice.AMI else AmiVoiceChoice.SYSTEM },
            packReady = { ami },
            synthesize = { _, _ -> error("onnx") },
        )
        try {
            runBlocking {
                var stopped: SpeechResult? = null
                val job = launch(Dispatchers.Default) {
                    stopped = selector.speak("Xin chào")
                }
                assertTrue(entered.await(3, TimeUnit.SECONDS), "speech did not reach the system handoff")
                selector.stop()
                assertEquals(emptyList(), shadowOf(tts).spokenTextList)
                proceed.countDown()
                job.join()
                assertEquals(SpeechResult.Success, stopped)
                assertEquals(emptyList(), shadowOf(tts).spokenTextList)
                val again = selector.speak("Tiếp")
                assertEquals(SpeechResult.Success, again)
                assertEquals(listOf("Tiếp"), shadowOf(tts).spokenTextList)
            }
        } finally {
            proceed.countDown()
        }
    }

    private class HeldSystemSpeech {
        val opened = CountDownLatch(1)
        lateinit var listener: TextToSpeech.OnInitListener
        private val context = RuntimeEnvironment.getApplication()
        val tts: TextToSpeech = TextToSpeech(context, TextToSpeech.OnInitListener { })
        val engine: AndroidSpeechEngine = AndroidSpeechEngine(context) { _, ready ->
            listener = ready
            opened.countDown()
            tts
        }

        fun selector(ami: Boolean): SelectingSpeechEngine = SelectingSpeechEngine(
            system = engine,
            player = object : PcmPlayer {
                override fun write(samples: FloatArray, sampleRate: Int) = Unit
                override fun stop() = Unit
            },
            voice = { if (ami) AmiVoiceChoice.AMI else AmiVoiceChoice.SYSTEM },
            packReady = { ami },
            synthesize = { _, _ -> error("onnx") },
        )

        fun assertStoppedThenSpeaksAgain(speaker: SpeechEngine) {
            val stopped = stopDuringInit(speaker, "Xin chào")
            assertEquals(SpeechResult.Success, stopped)
            assertEquals(emptyList(), shadowOf(tts).spokenTextList)
            val again = runBlocking { speaker.speak("Tiếp") }
            assertEquals(SpeechResult.Success, again)
            assertEquals(listOf("Tiếp"), shadowOf(tts).spokenTextList)
        }

        private fun stopDuringInit(speaker: SpeechEngine, text: String): SpeechResult = runBlocking {
            var result: SpeechResult? = null
            val job = launch(Dispatchers.Default) {
                result = speaker.speak(text)
            }
            assertTrue(opened.await(3, TimeUnit.SECONDS), "speech did not reach initialization")
            speaker.stop()
            assertNull(shadowOf(tts).lastSpokenText)
            listener.onInit(TextToSpeech.SUCCESS)
            job.join()
            result ?: error("speak did not return")
        }
    }
}
