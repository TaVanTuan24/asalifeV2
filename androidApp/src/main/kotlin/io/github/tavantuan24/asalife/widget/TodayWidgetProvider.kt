package io.github.tavantuan24.asalife.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.DrawableRes
import io.github.tavantuan24.asalife.AsaLifeApplication
import io.github.tavantuan24.asalife.MainActivity
import io.github.tavantuan24.asalife.R
import io.github.tavantuan24.asalife.alarm.deviceUserUnlocked
import io.github.tavantuan24.asalife.domain.alarm.formatClock
import io.github.tavantuan24.asalife.feature.home.TodayGlance
import io.github.tavantuan24.asalife.feature.home.loadTodayGlance
import io.github.tavantuan24.asalife.feature.home.vietnameseWeekday
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime

/**
 * "Asa hôm nay" on the launcher: Asa (pose follows the moment), a greeting, tasks done today
 * and the next alarm time. Tapping opens the app. Refreshed every 30 minutes, when the app
 * leaves the screen, and after every alarm reschedule.
 */
class TodayWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                render(context, manager, appWidgetIds)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        /** Cheap when no widget is placed: it returns before touching the database. */
        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(context, TodayWidgetProvider::class.java))
            if (ids.isEmpty()) return
            CoroutineScope(Dispatchers.IO).launch { runCatching { render(context, manager, ids) } }
        }

        private suspend fun render(context: Context, manager: AppWidgetManager, ids: IntArray) {
            // Before the first unlock the database is unreadable; keep the "open the app" text.
            val glance = if (context.deviceUserUnlocked()) {
                val app = context.applicationContext as? AsaLifeApplication
                app?.realContainerOrNull()?.let { runCatching { loadTodayGlance(it.container) }.getOrNull() }
            } else {
                null
            }
            val views = views(context, glance)
            ids.forEach { manager.updateAppWidget(it, views) }
        }

        internal fun views(context: Context, glance: TodayGlance?): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_today)
            val open = PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_root, open)
            views.setOnClickPendingIntent(R.id.widget_asa_tile, WidgetIntents.openChat(context))
            val pose = widgetPose(glance)
            views.setImageViewResource(R.id.widget_asa, poseDrawable(pose))
            val tile = if (pose == AsaPose.CELEBRATE) R.drawable.widget_tile_done else R.drawable.widget_tile
            views.setInt(R.id.widget_asa_tile, "setBackgroundResource", tile)
            if (glance == null) {
                views.setTextViewText(R.id.widget_bubble, context.getString(R.string.widget_open_app))
                views.setTextViewText(R.id.widget_tasks_count, "")
                views.setTextViewText(R.id.widget_alarm, "")
                views.setViewVisibility(R.id.widget_progress, View.GONE)
                views.setViewVisibility(R.id.widget_progress_done, View.GONE)
                return views
            }
            val done = glance.tasksTotal > 0 && glance.tasksDone >= glance.tasksTotal
            views.setTextViewText(R.id.widget_bubble, greetingText(context, glance))
            views.setTextViewText(R.id.widget_tasks_count, tasksText(context, glance))
            views.setTextViewText(R.id.widget_alarm, alarmText(context, glance))
            views.setViewVisibility(R.id.widget_progress, if (done) View.GONE else View.VISIBLE)
            views.setViewVisibility(R.id.widget_progress_done, if (done) View.VISIBLE else View.GONE)
            views.setProgressBar(R.id.widget_progress, glance.tasksTotal.coerceAtLeast(1), glance.tasksDone, false)
            return views
        }

        @DrawableRes
        internal fun poseDrawable(pose: AsaPose): Int = when (pose) {
            AsaPose.WAVE -> R.drawable.widget_asa_wave
            AsaPose.CELEBRATE -> R.drawable.widget_asa_celebrate
            AsaPose.SLEEP -> R.drawable.widget_asa_sleep
            AsaPose.IDLE -> R.drawable.widget_asa_idle
        }

        internal fun tasksText(context: Context, glance: TodayGlance): String =
            context.getString(R.string.widget_tasks_count, glance.tasksDone, glance.tasksTotal)

        internal fun alarmText(context: Context, glance: TodayGlance): String {
            val at = glance.nextAlarmAt ?: return context.getString(R.string.widget_alarm_none)
            val local = at.toLocalDateTime(glance.zone)
            val clock = formatClock(local.hour, local.minute)
            return when (local.date) {
                glance.today -> context.getString(R.string.widget_alarm_today, clock)
                glance.today.plus(1, DateTimeUnit.DAY) -> context.getString(R.string.widget_alarm_tomorrow, clock)
                else -> context.getString(R.string.widget_alarm_later, clock, vietnameseWeekday(local.date.dayOfWeek))
            }
        }
    }
}
