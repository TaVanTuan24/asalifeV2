package io.github.tavantuan24.asalife.domain.alarm

import io.github.tavantuan24.asalife.domain.schedule.ScheduleInterval
import io.github.tavantuan24.asalife.domain.schedule.segmentsOn
import kotlinx.datetime.LocalDate

/*
 * What Asa says when an alarm rings: warm, short sentences with "nè" and "nha".
 * The Ami voice reads digits, so times and temperatures stay as numbers.
 */

/** The name Asa calls out, or null for "bạn". Only a name the user typed counts. */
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
    val morning = hour in 4..10
    val call = name?.let { "$it ơi" }
    return when (date.toEpochDays().mod(3L)) {
        0L -> {
            val hello = if (morning) "chào buổi sáng nè" else "dậy thôi nè"
            "${call?.let { "$it, $hello" } ?: hello.replaceFirstChar(Char::uppercase)}! Asa đây. " +
                "Bây giờ là $clock rồi đó."
        }
        1L -> "Dậy thôi ${name ?: "nào"}! Asa gọi nè. Bây giờ là $clock rồi nha."
        else -> "Asa đây! ${call?.let { "$it, bây" } ?: "Bây"} giờ là $clock rồi, mình dậy thôi nha."
    }
}

/** A snoozed ring says the time again, a little more insistent. */
fun asaSnoozeGreeting(hour: Int, minute: Int, name: String?): String =
    "${name?.let { "$it ơi, " } ?: ""}Asa gọi lần nữa nè. Bây giờ là ${asaSpokenClock(hour, minute)} rồi, dậy thôi nha!"

/** Before the first unlock: no name, no time, nothing from the schedule. */
const val ASA_WAKE_UP_GENERIC = "Dậy thôi nè! Asa đây, tới giờ rồi đó. Mình từ từ bắt đầu ngày mới nha."
const val ASA_SNOOZE_GENERIC = "Asa gọi lần nữa nè. Mình dậy thôi nha!"

fun asaWakeUpSchedule(date: LocalDate, rules: List<ScheduleInterval>): String {
    val today = segmentsOn(date, rules).sortedWith(
        compareBy({ it.startMinute }, { -it.endMinute }, { it.intervalId }),
    )
    if (today.isEmpty()) return "Hôm nay lịch của mình trống trơn, thong thả một chút nha."
    return buildString {
        append(if (today.size == 1) "Hôm nay mình có một việc nè." else "Hôm nay mình có ${today.size} việc nè.")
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
        if (today.size > 3) append(" Còn ${today.size - 3} việc nữa, mình xem trong Lịch nha.")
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
        low != null && low < 15 -> "Trời lạnh lắm đó, mặc áo ấm thật dày, quàng thêm khăn nữa nha."
        low != null && low < 20 -> "Sáng hơi se lạnh, nhớ khoác thêm áo khoác nha."
        high != null && high >= 33 -> "Trưa nắng nóng lắm, mặc đồ thoáng mát và uống nhiều nước nha."
        low != null && high != null -> "Thời tiết dễ chịu, mặc đồ thoải mái là xinh rồi nè."
        else -> null
    }
    val storm = code in 95..99
    val wet = storm || (rainPercent ?: 0) >= 50 || code in 61..67 || code in 80..82
    val extra = when {
        storm -> "Có giông đó, mang áo mưa và hạn chế ra ngoài lâu nha."
        wet -> "Nhớ mang ô hoặc áo mưa theo nha."
        (rainPercent ?: 0) >= 30 -> "Có thể mưa, bỏ thêm cái ô vào túi cho chắc nè."
        (uvIndex ?: 0) >= 8 -> "Nắng gắt lắm, nhớ bôi kem chống nắng với đội mũ nha."
        else -> null
    }
    return listOfNotNull(clothes, extra).joinToString(" ").ifEmpty { null }
}

private fun degrees(value: Int): String = if (value < 0) "âm ${-value}" else value.toString()
