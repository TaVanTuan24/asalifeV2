package io.github.tavantuan24.asalife.asahome.life

import kotlinx.datetime.DatePeriod
import kotlin.time.Instant
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

/**
 * Wave 3 (home review t282): gentle "come home" invites. Pure policy so it is testable on the host;
 * the Android worker only supplies the facts. Rules: opt-in only (flag `invites`), notification
 * permission granted, at most [MAX_PER_DAY] per local day, at least [MIN_GAP_MS] apart, never in quiet
 * hours ([QUIET_FROM]..[QUIET_TO] local), and never when the user already visited the room today.
 * Copy is warm and never guilt-tripping (no "you forgot", no streak loss).
 */
object AsaHomeInvites {
    const val MAX_PER_DAY = 2
    const val MIN_GAP_MS = 5L * 60 * 60 * 1000
    const val QUIET_FROM = 22
    const val QUIET_TO = 8

    data class Facts(
        val enabled: Boolean,
        val permission: Boolean,
        val localHour: Int,
        val sentToday: Int,
        val lastSentMs: Long,
        val nowMs: Long,
        val visitedToday: Boolean,
    )

    enum class Decision { SEND, OFF, NO_PERMISSION, QUIET, DAILY_CAP, TOO_SOON, VISITED }

    fun quiet(hour: Int): Boolean = hour >= QUIET_FROM || hour < QUIET_TO

    fun decide(f: Facts): Decision = when {
        !f.enabled -> Decision.OFF
        !f.permission -> Decision.NO_PERMISSION
        quiet(f.localHour) -> Decision.QUIET
        f.visitedToday -> Decision.VISITED
        f.sentToday >= MAX_PER_DAY -> Decision.DAILY_CAP
        f.lastSentMs > 0 && f.nowMs - f.lastSentMs < MIN_GAP_MS -> Decision.TOO_SOON
        else -> Decision.SEND
    }

    /** Review r4: never sooner than this after a run, so a failed post cannot spin. */
    const val MIN_RETRY_MS = 15L * 60 * 1000

    /**
     * Review r4: the one-time job is aimed at the next moment [decide] could say SEND, instead of
     * waking every 3 h. After the 5 h gap; out of quiet hours (22-08 local); the next morning when
     * today is used up (2 sent or already visited). Always at least [MIN_RETRY_MS] from now.
     */
    fun nextAttemptMs(nowMs: Long, zone: TimeZone, sentToday: Int, lastSentMs: Long, visitedToday: Boolean): Long {
        val now = Instant.fromEpochMilliseconds(nowMs)
        val today = now.toLocalDateTime(zone).date
        fun morning(d: kotlinx.datetime.LocalDate) = LocalDateTime(d, LocalTime(QUIET_TO, 0)).toInstant(zone).toEpochMilliseconds()
        var at = nowMs
        if (lastSentMs > 0) at = maxOf(at, lastSentMs + MIN_GAP_MS)
        if (sentToday >= MAX_PER_DAY || visitedToday) at = maxOf(at, morning(today.plus(DatePeriod(days = 1))))
        val local = Instant.fromEpochMilliseconds(at).toLocalDateTime(zone)
        if (local.hour >= QUIET_FROM) at = morning(local.date.plus(DatePeriod(days = 1)))
        else if (local.hour < QUIET_TO) at = morning(local.date)
        return maxOf(at, nowMs + MIN_RETRY_MS)
    }

    /**
     * (title, body) pairs that claim nothing about the room. No em-dashes, no guilt.
     * Review round E: no made-up events (the old "new leaf" line is gone); every fact a line states
     * comes from real state, see [copyFor].
     */
    val COPY_VI: List<Pair<String, String>> = listOf(
        "Asa đang ở nhà" to "Ghé chơi một chút nha, Asa pha trà chờ bạn.",
        "Nhà Asa yên tĩnh lắm" to "Ghé nghỉ một chút cũng vui, lúc nào rảnh cũng được.",
        "Asa nhớ bạn rồi" to "Rảnh thì ghé nhà Asa một lát nha.",
    )

    /** Tied to the room weather (AsaHomeLifeExtras.weatherFor, the same roll the room uses). */
    val RAIN_COPY: Pair<String, String> = "Nhà Asa hôm nay mưa" to "Asa đang ngồi nghe mưa bên cửa sổ, ghé chơi nha."
    val SUN_COPY: Pair<String, String> = "Nhà Asa hôm nay nắng đẹp" to "Asa mở cửa sổ đón nắng rồi, ghé chơi một chút nha."
    val EVENING_COPY: Pair<String, String> = "Trời tối rồi" to "Asa bật đèn ấm trong nhà, ghé ngồi cùng một lát nha."

    /** Only when a chapter can really be read now (AsaHomeLife.canReadChapter). */
    val STORY_COPY: Pair<String, String> = "Asa để dành một chương truyện" to "Chương mới đang chờ bạn đọc cùng."

    /** Only when a cat visit really waits (AsaHomeLife glance, same deterministic roll as the room). */
    val CAT_COPY: Pair<String, String> = "Có bé mèo ghé chơi" to "Bé mèo đang ghé nhà Asa đó. Ghé xem không?"

    /**
     * Review round E: honest copy. [catVisiting] and [storyReady] come from AsaHomeLife.glance (the
     * worker computes away visits with the room's roll), [raining] from the room weather.
     */
    fun copyFor(
        dayIndex: Long, sentToday: Int, catVisiting: Boolean = false,
        storyReady: Boolean = false, raining: Boolean? = null, hour: Int = 12,
    ): Pair<String, String> {
        if (catVisiting) return CAT_COPY
        if (storyReady && sentToday == 0) return STORY_COPY
        val pool = buildList {
            addAll(COPY_VI)
            when {
                hour >= 17 -> add(EVENING_COPY)
                raining == true -> add(RAIN_COPY)
                raining == false -> add(SUN_COPY)
            }
            if (raining == true && hour >= 17) add(RAIN_COPY)
            if (storyReady) add(STORY_COPY)
        }
        val i = ((dayIndex * 2 + sentToday) % pool.size).toInt().let { if (it < 0) it + pool.size else it }
        return pool[i]
    }
}
