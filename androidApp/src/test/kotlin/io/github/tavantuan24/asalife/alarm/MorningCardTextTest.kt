package io.github.tavantuan24.asalife.alarm

import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import kotlin.test.assertEquals
import kotlin.test.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestAsaLifeApplication::class)
class MorningCardTextTest {
    private val app get() = RuntimeEnvironment.getApplication()

    @Test
    fun hello_followsWidgetDayParts() {
        assertEquals(MorningHello.MORNING, morningHello(6))
        assertEquals(MorningHello.AFTERNOON, morningHello(14))
        assertEquals(MorningHello.EVENING, morningHello(19))
        assertNull(morningHello(23))
        assertNull(morningHello(3))
        assertEquals("Chào buổi sáng!", morningHeading(app, MorningHello.MORNING))
        assertEquals("Chiều vui nha!", morningHeading(app, MorningHello.AFTERNOON))
        assertEquals("Tối rồi nè!", morningHeading(app, MorningHello.EVENING))
    }

    @Test
    fun bubble_full() {
        assertEquals(
            "Dậy đúng giờ rồi, +30 xu nè. Hôm nay mình có 4 việc nhỏ, lịch đầu tiên lúc 08:00.",
            morningBubble(app, MorningCardState(MorningHello.MORNING, 30, 1, 4, 480)),
        )
    }

    @Test
    fun bubble_omitsWhatIsMissing() {
        assertEquals("Hôm nay mình có 4 việc nhỏ.", morningBubble(app, MorningCardState(MorningHello.MORNING, 0, 1, 4, null)))
        assertEquals("Lịch đầu tiên hôm nay lúc 08:00.", morningBubble(app, MorningCardState(MorningHello.MORNING, firstBlockMinute = 480)))
        assertEquals("Dậy đúng giờ rồi, +30 xu nè.", morningBubble(app, MorningCardState(MorningHello.MORNING, paidXu = 30)))
        assertEquals("", morningBubble(app, MorningCardState(MorningHello.EVENING)))
    }

    @Test
    fun chips() {
        assertEquals(listOf("Việc nhỏ 1/4", "Lịch 08:00"), morningChips(app, MorningCardState(MorningHello.MORNING, 30, 1, 4, 480)))
        assertEquals(emptyList(), morningChips(app, MorningCardState(MorningHello.MORNING)))
    }
}
