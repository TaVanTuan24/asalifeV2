package io.github.tavantuan24.asalife.tts.ami

import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.Test

class AmiSpeedTest {
    @Test
    fun replyLead_isZeroForTheLastSentence() {
        assertEquals(0L, amiReplyLeadMs(110.0, emptyList(), 300L))
    }

    @Test
    fun replyLead_paysUpcomingDeficitAndOverheadOnce() {
        // 110 ms/frame -> deficit 41 ms/frame; 24 frames + 300 ms overhead = 1284 ms.
        assertEquals(1284L, amiReplyLeadMs(110.0, listOf(24), 300L))
    }

    @Test
    fun replyLead_isCapped() {
        assertEquals(REPLY_LEAD_CAP_MS, amiReplyLeadMs(150.0, listOf(40, 40, 40), 400L))
    }

    @Test
    fun replyLead_fasterThanRealtimeEarnsTheOverheadBack() {
        // 60 ms/frame -> 14 ms surplus per frame covers a 200 ms start-up within 15 frames.
        assertEquals(0L, amiReplyLeadMs(60.0, listOf(20), 0L))
        assertEquals(0L, amiReplyLeadMs(60.0, listOf(20, 20), 200L))
        assertTrue(amiReplyLeadMs(60.0, listOf(30), 200L) < 200L)
    }

    @Test
    fun textFrames_countsVietnameseWords() {
        assertEquals(0, amiTextFrames("  !? "))
        assertEquals(ceil36(5) + 2, amiTextFrames("Hôm nay bạn thế nào?"))
    }

    @Test
    fun profileChoice_keepsXnnpackUnlessAnotherWinsBy5Percent() {
        assertEquals(AMI_PROFILE_XNNPACK, amiChooseProfile(mapOf(AMI_PROFILE_XNNPACK to 60.0, AMI_PROFILE_CPU to 58.0, AMI_PROFILE_CPU_SPIN to 59.0)))
        assertEquals(AMI_PROFILE_CPU_SPIN, amiChooseProfile(mapOf(AMI_PROFILE_XNNPACK to 60.0, AMI_PROFILE_CPU to 58.0, AMI_PROFILE_CPU_SPIN to 45.0)))
        assertEquals(AMI_PROFILE_CPU, amiChooseProfile(mapOf(AMI_PROFILE_XNNPACK to null, AMI_PROFILE_CPU to 58.0, AMI_PROFILE_CPU_SPIN to null)))
        assertEquals(AMI_PROFILE_XNNPACK, amiChooseProfile(mapOf(AMI_PROFILE_XNNPACK to null, AMI_PROFILE_CPU to null, AMI_PROFILE_CPU_SPIN to null)))
    }

    @Test
    fun profileFrom_mapsToProviderAndSpinning() {
        assertEquals("xnnpack" to false, amiProfileFrom(AMI_PROFILE_XNNPACK))
        assertEquals("cpu" to false, amiProfileFrom(AMI_PROFILE_CPU))
        assertEquals("cpu" to true, amiProfileFrom(AMI_PROFILE_CPU_SPIN))
        assertEquals("xnnpack" to false, amiProfileFrom("unknown"))
    }

    @Test
    fun profileKey_isPerPack() {
        val natural = File("/data/files/ami-voice/installed")
        val fast = File("/data/files/$AMI_FAST_DIR/installed")
        assertFalse(amiProfileKey(natural) == amiProfileKey(fast))
    }

    @Test
    fun releaseScheduler_waitsForGraceAndCancelsOnReturn() {
        val posted = ArrayList<Pair<Runnable, Long>>()
        var released = 0
        val scheduler = AmiReleaseScheduler(
            graceMs = 60_000L,
            post = { task, delay -> posted += task to delay },
            cancel = { task -> posted.removeAll { it.first === task } },
            release = { released += 1 },
        )
        scheduler.onBackground()
        scheduler.onBackground()
        assertEquals(1, posted.size)
        assertEquals(60_000L, posted.single().second)
        scheduler.onForeground()
        assertTrue(posted.isEmpty())
        assertEquals(0, released)
        scheduler.onBackground()
        posted.single().first.run()
        assertEquals(1, released)
        assertFalse(scheduler.pending)
    }

    @Test
    fun releaseScheduler_trimReleasesOnlyUnderPressure() {
        var released = 0
        val scheduler = AmiReleaseScheduler(1L, { _, _ -> }, { }, { released += 1 })
        scheduler.onTrimMemory(20) // UI hidden: keep, the grace period decides.
        scheduler.onTrimMemory(10) // running low: keep.
        assertEquals(0, released)
        scheduler.onTrimMemory(15)
        scheduler.onTrimMemory(40)
        scheduler.onTrimMemory(80)
        assertEquals(3, released)
    }

    @Test
    fun headsGemmAsset_isTheSmallGemmGraph() {
        val asset = listOf(File("src/main/assets/ami/heads_gemm.onnx"), File("androidApp/src/main/assets/ami/heads_gemm.onnx"))
            .first { it.isFile }
        val bytes = asset.readBytes()
        assertTrue(bytes.size in 64..1024)
        val text = String(bytes, Charsets.ISO_8859_1)
        assertTrue("Gemm" in text && "vec" in text && "table" in text && "logits" in text)
    }

    private fun ceil36(words: Int) = kotlin.math.ceil(3.6 * words).toInt()
}
