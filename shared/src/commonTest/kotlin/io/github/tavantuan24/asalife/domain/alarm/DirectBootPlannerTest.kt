package io.github.tavantuan24.asalife.domain.alarm

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.datetime.TimeZone

class DirectBootPlannerTest {
    private val zone = TimeZone.UTC
    private val now = Instant.parse("2026-06-15T07:05:00Z")

    @Test
    fun codec_roundTripsLabelsAndEvents() {
        val schedule = DirectBootSchedule(
            alarms = listOf(alarm().copy(label = "a|b%c")),
            events = listOf(
                DirectBootEvent("k", "alarm-1", 10L, DirectBootEventKind.DISMISSED, 11L, 1, null),
            ),
        )
        val decoded = DirectBootCodec.decode(DirectBootCodec.encode(schedule))
        assertEquals("a|b%c", decoded.alarms.single().label)
        assertEquals(DirectBootEventKind.DISMISSED, decoded.events.single().kind)
        assertEquals(1, decoded.events.single().snoozeCount)
    }

    @Test
    fun lockedBoot_journalsAMissAndArmsTheNextDay() {
        val past = Instant.parse("2026-06-15T07:00:00Z")
        val plan = DirectBootPlanner.plan(
            DirectBootSchedule(listOf(alarm().copy(triggerEpochMillis = past.toEpochMilliseconds())), emptyList()),
            now,
            zone,
        )
        assertEquals(past, plan.misses.single().scheduledAt)
        assertEquals(16, Instant.fromEpochMilliseconds(plan.arm.single().triggerEpochMillis!!).toString().let {
            it.substring(8, 10).toInt()
        })
        val again = DirectBootPlanner.plan(plan.schedule, now, zone)
        assertTrue(again.misses.isEmpty())
    }

    @Test
    fun fireThenDismiss_isIdempotentAndAdvancesARepeatingAlarm() {
        val start = DirectBootSchedule(listOf(alarm()), emptyList())
        val fired = DirectBootMutations.fire(start, "alarm-1", 10L, now, zone, resume = false)
        val again = DirectBootMutations.fire(fired, "alarm-1", 10L, now, zone, resume = false)
        assertEquals(1, again.events.count { it.kind == DirectBootEventKind.FIRED })
        assertEquals(16, Instant.fromEpochMilliseconds(again.alarms.single().triggerEpochMillis!!).toString().substring(8, 10).toInt())
        val dismissed = DirectBootMutations.dismiss(again, "alarm-1", 10L, now + 1.minutes)
        assertEquals(DirectBootEventKind.DISMISSED, dismissed.events.last().kind)
        assertEquals(dismissed.events.size, DirectBootMutations.dismiss(dismissed, "alarm-1", 10L, now + 1.minutes).events.size)
    }

    @Test
    fun earlySnoozeResume_doesNotAppendAnotherFire() {
        val snoozing = alarm().copy(
            snoozeCount = 1,
            snoozeUntilEpochMillis = (now + 5.minutes).toEpochMilliseconds(),
            snoozeOriginEpochMillis = 10L,
        )
        val schedule = DirectBootSchedule(listOf(snoozing), emptyList())
        val unchanged = DirectBootMutations.fire(schedule, "alarm-1", 10L, now, zone, resume = true)
        assertTrue(unchanged.events.isEmpty())
        assertFalse(unchanged.alarms.single().enabled.not())
    }

    @Test
    fun challengeAndAsaFlagsRoundTrip_andOlderRowsDefaultMissingFlagsToOff() {
        val withOptions = alarm().copy(dismissChallenge = true, asaWakeUp = true)
        val encoded = DirectBootCodec.encode(DirectBootSchedule(listOf(withOptions), emptyList()))
        assertEquals(withOptions, DirectBootCodec.decode(encoded).alarms.single())

        val beforeAsa = encoded.lines().joinToString("\n") {
            if (it.startsWith("A|")) it.substringBeforeLast('|') else it
        }
        val withChallengeOnly = DirectBootCodec.decode(beforeAsa).alarms.single()
        assertTrue(withChallengeOnly.dismissChallenge)
        assertFalse(withChallengeOnly.asaWakeUp)

        val legacy = beforeAsa.lines().joinToString("\n") {
            if (it.startsWith("A|")) it.substringBeforeLast('|') else it
        }
        val decoded = DirectBootCodec.decode(legacy).alarms.single()
        assertFalse(decoded.dismissChallenge)
        assertFalse(decoded.asaWakeUp)
        assertEquals(alarm().snoozeCount, decoded.snoozeCount)
    }

    private fun alarm() = DirectBootAlarm(
        id = "alarm-1",
        label = "Báo thức",
        hour = 7,
        minute = 0,
        weekdays = 127,
        enabled = true,
        triggerEpochMillis = Instant.parse("2026-06-16T07:00:00Z").toEpochMilliseconds(),
        speechAssetKey = "voice_wakeup_greeting",
        editedEpochMillis = 0L,
        snoozeUntilEpochMillis = null,
        snoozeOriginEpochMillis = null,
        snoozeCount = 0,
    )
}
