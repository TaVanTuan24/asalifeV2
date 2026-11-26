package io.github.tavantuan24.asalife.asahome.w3

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import io.github.tavantuan24.asalife.AsaLifeApplication
import io.github.tavantuan24.asalife.R
import io.github.tavantuan24.asalife.asahome.life.LifeGlance
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Wave 3 home-screen widget: plain RemoteViews, main process. Reads the Kotlin life summary and the
 * coin balance (read-only) and opens the AsaHome hub in MainActivity on tap. It never starts the
 * `:asahome` engine process and never writes app data.
 */
class AsaHomeWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val pending = goAsync()
        scope.launch {
            try {
                val (glance, coins) = withTimeoutOrNull(8_000) { read(context) } ?: (null to null)
                val views = views(context, glance, coins)
                ids.forEach { manager.updateAppWidget(it, views) }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        private suspend fun read(context: Context): Pair<LifeGlance?, Long?> {
            val app = context.applicationContext as? AsaLifeApplication ?: return null to null
            if (app.realContainerOrNull() == null) return null to null
            val feature = app.appContainer.asaHome ?: return null to null
            return runCatching { feature.glance() }.getOrNull() to runCatching { feature.coinBalance() }.getOrNull()
        }

        fun statusText(glance: LifeGlance?, coins: Long?): String {
            if (glance == null) return "Chạm để ghé nhà Asa"
            val parts = mutableListOf("Việc nhỏ hôm nay ${glance.tasksDone}/${glance.tasksTotal}")
            if (coins != null) parts += "$coins xu"
            val line = when {
                glance.storyReady -> "Có chương truyện mới chờ bạn"
                glance.tasksDone >= glance.tasksTotal && glance.tasksTotal > 0 -> "Hôm nay xong hết rồi, giỏi quá"
                glance.visitedToday -> "Asa vui vì bạn đã ghé hôm nay"
                else -> "Asa đang ở nhà, ghé chơi nha"
            }
            return parts.joinToString(" · ") + "\n" + line
        }

        fun views(context: Context, glance: LifeGlance?, coins: Long?): RemoteViews =
            RemoteViews(context.packageName, R.layout.asahome_widget).apply {
                setTextViewText(R.id.asahome_widget_status, statusText(glance, coins))
                setOnClickPendingIntent(R.id.asahome_widget_root, AsaHomeInviteWorker.openIntent(context, 8_302))
            }

        /** Called after life / coin changes; a no-op when no widget is placed. */
        fun refresh(context: Context) {
            val app = context.applicationContext
            val manager = AppWidgetManager.getInstance(app) ?: return
            val ids = runCatching { manager.getAppWidgetIds(ComponentName(app, AsaHomeWidgetProvider::class.java)) }.getOrNull()
            if (ids == null || ids.isEmpty()) return
            app.sendBroadcast(
                Intent(app, AsaHomeWidgetProvider::class.java)
                    .setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids),
            )
        }
    }
}
