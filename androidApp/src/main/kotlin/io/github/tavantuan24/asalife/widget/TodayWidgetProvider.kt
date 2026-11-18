package io.github.tavantuan24.asalife.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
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
 * "Asa hôm nay" on the launcher: tasks done today, the next alarm time and xu.
 * Read-only; a tap opens the app. Refreshed every 30 minutes, when the app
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
            if (glance == null) {
                views.setTextViewText(R.id.widget_tasks, context.getString(R.string.widget_open_app))
                views.setTextViewText(R.id.widget_alarm, "")
                views.setTextViewText(R.id.widget_coins, "")
                return views
            }
            views.setTextViewText(R.id.widget_tasks, tasksText(context, glance))
            views.setTextViewText(R.id.widget_alarm, alarmText(context, glance))
            views.setTextViewText(R.id.widget_coins, context.getString(R.string.widget_coins, glance.coins))
            return views
        }

        internal fun tasksText(context: Context, glance: TodayGlance): String =
            if (glance.tasksTotal > 0 && glance.tasksDone >= glance.tasksTotal) {
                context.getString(R.string.widget_tasks_all_done, glance.tasksTotal)
            } else {
                context.getString(R.string.widget_tasks, glance.tasksDone, glance.tasksTotal)
            }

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
