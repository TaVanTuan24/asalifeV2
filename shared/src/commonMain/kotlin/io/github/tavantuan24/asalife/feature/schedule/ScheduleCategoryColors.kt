package io.github.tavantuan24.asalife.feature.schedule

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import io.github.tavantuan24.asalife.domain.schedule.ScheduleCategory
import io.github.tavantuan24.asalife.domain.schedule.ScheduleWeekday

@Immutable
internal data class ScheduleCategoryColors(val container: Color, val content: Color)

internal fun scheduleCategoryColors(
    category: ScheduleCategory,
    darkTheme: Boolean,
): ScheduleCategoryColors {
    val light = when (category) {
        ScheduleCategory.WORK -> ScheduleCategoryColors(Color(0xFFE6DEFF), Color(0xFF241448))
        ScheduleCategory.STUDY -> ScheduleCategoryColors(Color(0xFFD9ECFF), Color(0xFF102033))
        ScheduleCategory.HEALTH -> ScheduleCategoryColors(Color(0xFFDDF5E4), Color(0xFF10301A))
        ScheduleCategory.MEAL -> ScheduleCategoryColors(Color(0xFFFFE6CC), Color(0xFF3F2410))
        ScheduleCategory.MEETING -> ScheduleCategoryColors(Color(0xFFF3D9FF), Color(0xFF2A1848))
        ScheduleCategory.REST -> ScheduleCategoryColors(Color(0xFFFFF3C4), Color(0xFF3A3010))
    }
    val night = when (category) {
        ScheduleCategory.WORK -> ScheduleCategoryColors(Color(0xFF4C3A7A), Color(0xFFE6DEFF))
        ScheduleCategory.STUDY -> ScheduleCategoryColors(Color(0xFF1E3A5F), Color(0xFFD9ECFF))
        ScheduleCategory.HEALTH -> ScheduleCategoryColors(Color(0xFF1C4A32), Color(0xFFDDF5E4))
        ScheduleCategory.MEAL -> ScheduleCategoryColors(Color(0xFF5C3A1E), Color(0xFFFFE6CC))
        ScheduleCategory.MEETING -> ScheduleCategoryColors(Color(0xFF4A2A62), Color(0xFFF3D9FF))
        ScheduleCategory.REST -> ScheduleCategoryColors(Color(0xFF4A3E16), Color(0xFFFFF3C4))
    }
    return if (darkTheme) night else light
}

@Composable
@ReadOnlyComposable
internal fun scheduleCategoryColors(category: ScheduleCategory): ScheduleCategoryColors =
    scheduleCategoryColors(category, MaterialTheme.colorScheme.background.luminance() < 0.5f)

internal fun scheduleCategoryLabel(category: ScheduleCategory): String = when (category) {
    ScheduleCategory.WORK -> "Công việc"
    ScheduleCategory.STUDY -> "Học tập"
    ScheduleCategory.HEALTH -> "Sức khỏe"
    ScheduleCategory.MEAL -> "Ăn uống"
    ScheduleCategory.MEETING -> "Cuộc họp"
    ScheduleCategory.REST -> "Nghỉ ngơi"
}

internal fun scheduleWeekdayShort(day: ScheduleWeekday): String = when (day) {
    ScheduleWeekday.MONDAY -> "T2"
    ScheduleWeekday.TUESDAY -> "T3"
    ScheduleWeekday.WEDNESDAY -> "T4"
    ScheduleWeekday.THURSDAY -> "T5"
    ScheduleWeekday.FRIDAY -> "T6"
    ScheduleWeekday.SATURDAY -> "T7"
    ScheduleWeekday.SUNDAY -> "CN"
}

internal fun scheduleWeekdayLong(day: ScheduleWeekday): String = when (day) {
    ScheduleWeekday.MONDAY -> "Thứ Hai"
    ScheduleWeekday.TUESDAY -> "Thứ Ba"
    ScheduleWeekday.WEDNESDAY -> "Thứ Tư"
    ScheduleWeekday.THURSDAY -> "Thứ Năm"
    ScheduleWeekday.FRIDAY -> "Thứ Sáu"
    ScheduleWeekday.SATURDAY -> "Thứ Bảy"
    ScheduleWeekday.SUNDAY -> "Chủ nhật"
}
