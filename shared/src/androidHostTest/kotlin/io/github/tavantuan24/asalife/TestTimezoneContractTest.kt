package io.github.tavantuan24.asalife

import io.github.tavantuan24.asalife.domain.time.AndroidTimeZoneProvider
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import org.junit.Test

class TestTimezoneContractTest {
    @Test
    fun testProcess_honorsRequestedTimezone() {
        val requested = System.getProperty("asalife.expectedTestTz")
        assertNotNull(requested)
        assertEquals(requested, System.getProperty("user.timezone"))
        assertTrue(sameZone(requested, java.util.TimeZone.getDefault().id))
    }

    @Test
    fun productionProvider_tracksProcessTimezone() {
        val requested = System.getProperty("asalife.expectedTestTz")
        assertNotNull(requested)
        assertEquals(requested, System.getProperty("user.timezone"))
        val zone = AndroidTimeZoneProvider.current()
        val instant = LocalDateTime(2024, 6, 15, 12, 0).toInstant(TimeZone.UTC)
        assertEquals(
            instant.toLocalDateTime(TimeZone.of(requested)).date,
            instant.toLocalDateTime(zone).date,
        )
        assertTrue(sameZone(requested, zone.id))
    }
}

internal fun sameZone(requested: String, actual: String): Boolean {
    if (requested == actual) return true
    val left = TimeZone.of(requested)
    val right = TimeZone.of(actual)
    val samples = listOf(
        Instant.fromEpochSeconds(0),
        Instant.fromEpochSeconds(1_700_000_000),
        Instant.fromEpochSeconds(1_717_000_000),
    )
    return samples.all { sample -> sample.toLocalDateTime(left) == sample.toLocalDateTime(right) }
}
