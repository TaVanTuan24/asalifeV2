package io.github.tavantuan24.asalife.platform

import io.github.tavantuan24.asalife.domain.overlay.FloatingAsaPhase
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

class UnsupportedPlatformAdaptersTest {
    @Test
    fun alarm_returnsUnsupportedAndCancelIsSafe() = runBlocking {
        UnsupportedReason.entries.forEach { reason ->
            val scheduler = UnsupportedAlarmScheduler(reason)
            val result = scheduler.schedule(AlarmRule("alarm-1", 7, 0, 31, true, "asa.speech.v1"))
            assertTrue(result is ScheduleResult.Unsupported)
            assertEquals(reason, (result as ScheduleResult.Unsupported).reason)
            val capability = scheduler.capability()
            assertTrue(capability is AlarmCapability.Unavailable)
            assertEquals(reason, (capability as AlarmCapability.Unavailable).reason)
            val snooze = scheduler.scheduleSnooze("alarm-1", 0L, 0L)
            assertTrue(snooze is ScheduleResult.Unsupported)
            scheduler.cancel("alarm-1")
        }
    }

    @Test
    fun overlay_isUnavailableAndDisableIsSafe() = runBlocking {
        UnsupportedReason.entries.forEach { reason ->
            val overlay = UnsupportedOverlayController(reason)
            assertFalse(overlay.isAvailable())
            val result = overlay.enable()
            assertTrue(result is OverlayResult.Unsupported)
            assertEquals(reason, (result as OverlayResult.Unsupported).reason)
            overlay.disable()
            assertEquals(FloatingAsaPhase.OFF, overlay.state().first().phase)
        }
    }

    @Test
    fun speech_returnsUnsupportedAndStopIsSafe() = runBlocking {
        UnsupportedReason.entries.forEach { reason ->
            val speech = UnsupportedSpeechEngine(reason)
            val result = speech.speak("Xin chào")
            assertTrue(result is SpeechResult.Unsupported)
            assertEquals(reason, (result as SpeechResult.Unsupported).reason)
            speech.stop()
        }
    }

    @Test
    fun chat_returnsUnsupportedWithoutNetwork() = runBlocking {
        UnsupportedReason.entries.forEach { reason ->
            val chat = UnsupportedCompanionChatGateway(reason)
            val result = chat.reply(
                messages = listOf(ChatMessage("m1", "user", "Chào Asa", 0L)),
                context = CompanionContext("Bạn", 50L, null, "Chưa có nhiệm vụ"),
            )
            assertTrue(result is ChatResult.Unsupported)
            assertEquals(reason, (result as ChatResult.Unsupported).reason)
        }
    }

    @Test
    fun live2d_factoryIsUnavailable() {
        val factory = UnavailableCharacterRendererFactory()
        assertFalse(factory.isAvailable())
        assertNull(factory.modelInfo())
        assertNull(factory.preferredModel())
    }
}
