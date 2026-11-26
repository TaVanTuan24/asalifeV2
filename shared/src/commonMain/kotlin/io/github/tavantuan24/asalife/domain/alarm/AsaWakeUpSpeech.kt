package io.github.tavantuan24.asalife.domain.alarm

import io.github.tavantuan24.asalife.domain.schedule.ScheduleInterval
import io.github.tavantuan24.asalife.domain.schedule.segmentsOn
import kotlinx.datetime.LocalDate

fun asaWakeUpSchedule(date: LocalDate, rules: List<ScheduleInterval>): String {
    val today = segmentsOn(date, rules).sortedWith(
        compareBy({ it.startMinute }, { -it.endMinute }, { it.intervalId }),
    )
    if (today.isEmpty()) return "Hôm nay lịch của bạn đang trống."
    return buildString {
        append("Lịch hôm nay của bạn đây.")
        for (item in today.take(3)) {
            val title = item.title.replace(Regex("[<>\\p{Cntrl}]"), " ")
                .trim().take(65).trimEnd().ifBlank { "một mục lịch" }
            val whenText = when {
                item.startMinute == 0 && item.endMinute == 1440 -> "Cả ngày"
                item.overnightTail -> "Từ tối qua"
                else -> {
                    val hour = item.startMinute / 60
                    val minute = item.startMinute % 60
                    "$hour giờ" + if (minute == 0) "" else " $minute phút"
                }
            }
            append(" $whenText, bạn có $title.")
        }
        if (today.size > 3) append(" Bạn còn ${today.size - 3} mục lịch nữa.")
    }
}

fun asaWakeUpWeather(city: String, code: Int?, low: Int?, high: Int?, rainPercent: Int?): String? {
    val sky = when (code ?: -1) {
        0, 1 -> "trời khá quang"
        2, 3 -> "trời có mây"
        45, 48 -> "có sương mù"
        in 51..57 -> "có mưa phùn"
        in 61..67, in 80..82 -> "có mưa"
        in 71..77, 85, 86 -> "có tuyết"
        in 95..99 -> "có thể có giông"
        else -> null
    }
    val temperature = if (low != null && high != null) "Nhiệt độ khoảng $low đến $high độ." else null
    val rain = rainPercent?.takeIf { it in 0..100 }?.let { "Khả năng mưa khoảng $it phần trăm." }
    val details = listOfNotNull(sky, temperature, rain)
    if (details.isEmpty()) return null
    val forecast = sky?.let { "Hôm nay ở $city, $it." } ?: "Dự báo hôm nay ở $city."
    return listOfNotNull(forecast, temperature, rain).joinToString(" ")
}
