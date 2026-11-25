package io.github.tavantuan24.asalife.widget

import android.content.Context
import io.github.tavantuan24.asalife.R
import io.github.tavantuan24.asalife.feature.home.TodayGlance

enum class AsaPose { WAVE, CELEBRATE, SLEEP, IDLE }

enum class DayPart { MORNING, AFTERNOON, EVENING, NIGHT }

fun dayPart(hour: Int): DayPart = when (hour) {
    in 5..10 -> DayPart.MORNING
    in 11..17 -> DayPart.AFTERNOON
    in 18..21 -> DayPart.EVENING
    else -> DayPart.NIGHT
}

private fun TodayGlance.allDone() = tasksTotal > 0 && tasksDone >= tasksTotal

/** Night wins over celebrating: a sleepy Asa at 23:00 even when everything is done. */
fun widgetPose(glance: TodayGlance?): AsaPose = when {
    glance == null -> AsaPose.IDLE
    dayPart(glance.localHour) == DayPart.NIGHT -> AsaPose.SLEEP
    glance.allDone() -> AsaPose.CELEBRATE
    else -> AsaPose.WAVE
}

/** At night Asa only says good night; it never nags about tasks left. */
fun greetingText(context: Context, glance: TodayGlance): String {
    val hello = when (dayPart(glance.localHour)) {
        DayPart.MORNING -> R.string.widget_hello_morning
        DayPart.AFTERNOON -> R.string.widget_hello_afternoon
        DayPart.EVENING -> R.string.widget_hello_evening
        DayPart.NIGHT -> return context.getString(R.string.widget_hello_night)
    }.let(context::getString)
    return when {
        glance.tasksTotal == 0 -> hello
        glance.allDone() -> context.getString(R.string.widget_all_done, hello, glance.tasksTotal)
        else -> context.getString(R.string.widget_left, hello, glance.tasksTotal - glance.tasksDone)
    }
}
