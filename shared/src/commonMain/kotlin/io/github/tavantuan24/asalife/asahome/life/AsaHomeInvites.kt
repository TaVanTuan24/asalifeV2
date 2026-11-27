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

    /** (title, body) pairs. No em-dashes, no guilt. */
    val COPY_VI: List<Pair<String, String>> = listOf(
        "Asa vừa pha trà xong" to "Ghé nhà uống một tách cùng Asa nha, lúc nào rảnh cũng được.",
        "Nhà Asa có chút nắng đẹp" to "Asa đang ngồi bên cửa sổ, ghé chơi một chút nha.",
        "Asa để dành một chương truyện" to "Chương mới của tuần này đang chờ bạn đọc cùng.",
        "Cây trong nhà vừa ra lá mới" to "Asa muốn khoe với bạn nè, rảnh thì ghé nha.",
        "Asa đang nghe nhạc nhẹ" to "Nhà Asa yên tĩnh lắm, ghé nghỉ một chút cũng vui.",
    )

    /** Only when a cat is actually in the room or on its way (never a made-up visitor). */
    val CAT_COPY: Pair<String, String> = "Có bé mèo ghé chơi" to "Bé mèo đang nằm trên thảm nhà Asa đó. Ghé xem không?"

    /**
     * [catVisiting] must come from a real guest state. The background worker has none (guests only
     * visit while the room is open), so it passes false and the cat line never shows there.
     */
    fun copyFor(dayIndex: Long, sentToday: Int, catVisiting: Boolean = false): Pair<String, String> {
        if (catVisiting) return CAT_COPY
        val i = ((dayIndex * 2 + sentToday) % COPY_VI.size).toInt().let { if (it < 0) it + COPY_VI.size else it }
        return COPY_VI[i]
    }
}
