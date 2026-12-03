package io.github.tavantuan24.asalife.domain.alarm

import io.github.tavantuan24.asalife.domain.schedule.ScheduleInterval
import io.github.tavantuan24.asalife.domain.schedule.segmentsOn
import kotlinx.datetime.LocalDate

/*
 * What Asa says when an alarm rings: warm, short sentences with "nè" and "nha".
 * Asa talks like a close friend: she is "tớ", the user is "cậu".
 * The Ami voice reads digits, so times and temperatures stay as numbers.
 */

/** The name Asa calls out, or null for "cậu". Only a name the user typed counts. */
fun asaWakeUpCallName(displayName: String, nameProvided: Boolean): String? {
    if (!nameProvided) return null
    return displayName.replace(Regex("[<>\\p{Cntrl}]"), " ").trim().take(20).trimEnd().ifBlank { null }
}

/** "6 giờ 30 sáng", "2 giờ chiều", "12 giờ trưa". */
fun asaSpokenClock(hour: Int, minute: Int): String {
    val part = when (hour) {
        in 4..10 -> "sáng"
        11, 12 -> "trưa"
        in 13..17 -> "chiều"
        in 18..21 -> "tối"
        else -> "đêm"
    }
    val twelve = (hour % 12).let { if (it == 0) 12 else it }
    return if (minute == 0) "$twelve giờ $part" else "$twelve giờ $minute $part"
}

/** First ring: hello, the time, and the user's name when known. The date picks one of three openings. */
fun asaWakeUpGreeting(hour: Int, minute: Int, date: LocalDate, name: String?): String {
    val clock = asaSpokenClock(hour, minute)
    val hello = if (hour in 4..10) "chào buổi sáng nè" else "dậy thôi nè"
    val call = "${name ?: "Cậu"} ơi"
    return when (date.toEpochDays().mod(3L)) {
        0L -> "$call, $hello! Bây giờ là $clock rồi, tớ gọi cậu dậy nè."
        1L -> "Dậy thôi ${name ?: "cậu"} ơi! Tớ gọi nè. Bây giờ là $clock rồi nha."
        else -> "$call, tớ đây! Bây giờ là $clock rồi, dậy với tớ nha."
    }
}

/** A snoozed ring says the time again, a little more insistent. */
fun asaSnoozeGreeting(hour: Int, minute: Int, name: String?): String =
    "${name ?: "Cậu"} ơi, tớ gọi lần nữa nè. Bây giờ là ${asaSpokenClock(hour, minute)} rồi, cậu dậy đi mà!"

/** Before the first unlock: no name, no time, nothing from the schedule. */
const val ASA_WAKE_UP_GENERIC = "Dậy thôi cậu ơi! Tới giờ rồi đó. Tụi mình từ từ bắt đầu ngày mới nha."
const val ASA_SNOOZE_GENERIC = "Tớ gọi lần nữa nè. Cậu dậy thôi nha!"

/** "thứ Năm, ngày 3 tháng 12", "Chủ nhật, ngày 6 tháng 12". */
fun asaSpokenDate(date: LocalDate): String {
    val weekday = listOf("thứ Hai", "thứ Ba", "thứ Tư", "thứ Năm", "thứ Sáu", "thứ Bảy", "Chủ nhật")[date.dayOfWeek.ordinal]
    return "$weekday, ngày ${date.day} tháng ${date.monthNumber}"
}

fun asaWakeUpSchedule(date: LocalDate, rules: List<ScheduleInterval>): String {
    val today = segmentsOn(date, rules).sortedWith(
        compareBy({ it.startMinute }, { -it.endMinute }, { it.intervalId }),
    )
    val day = "Hôm nay là ${asaSpokenDate(date)} nè."
    if (today.isEmpty()) return "$day Lịch của cậu trống trơn, cứ thong thả nha."
    return buildString {
        append(day)
        append(if (today.size == 1) " Cậu có một việc nè." else " Cậu có ${today.size} việc nè.")
        for (item in today.take(3)) {
            val title = item.title.replace(Regex("[<>\\p{Cntrl}]"), " ")
                .trim().take(65).trimEnd().ifBlank { "một mục lịch" }
            val whenText = when {
                item.startMinute == 0 && item.endMinute == 1440 -> "Cả ngày"
                item.overnightTail -> "Từ tối qua"
                else -> "Lúc ${asaSpokenClock(item.startMinute / 60, item.startMinute % 60)}"
            }
            append(" $whenText, $title.")
        }
        if (today.size > 3) append(" Còn ${today.size - 3} việc nữa, cậu xem trong Lịch nha.")
    }
}

/** Forecast plus what to wear; null when the forecast has nothing to say. */
fun asaWakeUpWeather(
    city: String,
    code: Int?,
    low: Int?,
    high: Int?,
    rainPercent: Int?,
    uvIndex: Int? = null,
): String? {
    val sky = when (code ?: -1) {
        0, 1 -> "trời nắng đẹp"
        2, 3 -> "trời nhiều mây"
        45, 48 -> "có sương mù"
        in 51..57 -> "có mưa phùn"
        in 61..67, in 80..82 -> "có mưa"
        in 71..77, 85, 86 -> "có tuyết"
        in 95..99 -> "có thể có giông"
        else -> null
    }
    val rain = rainPercent?.takeIf { it in 0..100 }
    val temperature = if (low != null && high != null) "khoảng ${degrees(low)} đến ${degrees(high)} độ" else null
    val forecast = listOfNotNull(sky, temperature, rain?.let { "khả năng mưa $it phần trăm" })
    val outfit = asaWakeUpOutfit(code, low, high, rain, uvIndex)
    if (forecast.isEmpty() && outfit == null) return null
    val opening = if (forecast.isEmpty()) null else "Hôm nay ở $city ${forecast.joinToString(", ")}."
    return listOfNotNull(opening, outfit).joinToString(" ")
}

/** Clothes from the morning low and midday high, then an umbrella or sunscreen when needed. */
fun asaWakeUpOutfit(code: Int?, low: Int?, high: Int?, rainPercent: Int?, uvIndex: Int?): String? {
    val clothes = when {
        low != null && low < 15 -> "Trời lạnh lắm đó, cậu mặc áo ấm thật dày, quàng thêm khăn nữa nha."
        low != null && low < 20 -> "Sáng hơi se lạnh, cậu nhớ khoác thêm áo nha."
        high != null && high >= 33 -> "Trưa nắng nóng lắm, cậu mặc đồ thoáng mát và uống nhiều nước nha."
        low != null && high != null -> "Thời tiết dễ chịu, cậu mặc gì thoải mái là xinh rồi nè."
        else -> null
    }
    val storm = code in 95..99
    val wet = storm || (rainPercent ?: 0) >= 50 || code in 61..67 || code in 80..82
    val extra = when {
        storm -> "Có giông đó, cậu mang áo mưa và đừng ra ngoài lâu nha."
        wet -> "Cậu nhớ mang ô hoặc áo mưa theo nha."
        (rainPercent ?: 0) >= 30 -> "Có thể mưa, cậu bỏ thêm cái ô vào túi cho chắc nè."
        (uvIndex ?: 0) >= 8 -> "Nắng gắt lắm, cậu nhớ bôi kem chống nắng với đội mũ nha."
        else -> null
    }
    return listOfNotNull(clothes, extra).joinToString(" ").ifEmpty { null }
}

private fun degrees(value: Int): String = if (value < 0) "âm ${-value}" else value.toString()
