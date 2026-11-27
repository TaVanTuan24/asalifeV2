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
    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        scheduleMidnight(context)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        runCatching { androidx.work.WorkManager.getInstance(context).cancelUniqueWork(MIDNIGHT_WORK) }
    }

    /** Review r4: the clock or the zone changed: re-aim the midnight job and redraw now. */
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action in CLOCK_ACTIONS) {
            scheduleMidnight(context)
            refresh(context)
            return
        }
        super.onReceive(context, intent)
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val pending = goAsync()
        scope.launch {
            try {
                val (glance, coins) = withTimeoutOrNull(8_000) { read(context) } ?: (null to null)
                // r2: no data (cold container, timeout): keep whatever the widget shows now rather
                // than flashing back to the generic text. Only the very first draw uses the fallback.
                if (glance == null && hasDrawn(context)) return@launch
                val views = views(context, glance, coins)
                ids.forEach { manager.updateAppWidget(it, views) }
                if (glance != null) markDrawn(context)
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
            return readSafely { feature.glance() } to readSafely { feature.coinBalance() }
        }

        /** Like runCatching, but a cancelled read stays cancelled (r2). */
        internal suspend fun <T> readSafely(block: suspend () -> T): T? = try {
            block()
        } catch (e: kotlin.coroutines.cancellation.CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }

        private const val PREFS = "asahome_widget"
        private fun hasDrawn(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("drawn", false)
        private fun markDrawn(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("drawn", true).apply()

        const val MIDNIGHT_WORK = "asahome_widget_midnight"
        val CLOCK_ACTIONS = setOf(Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED)

        /**
         * Review r4: unlock (USER_PRESENT cannot be a manifest receiver on 8+), registered once in the
         * main process. App open refreshes from MainActivity.onStart.
         */
        @Volatile private var unlockWatch: android.content.BroadcastReceiver? = null
        fun watchUnlock(context: Context): Boolean {
            if (unlockWatch != null) return false
            val app = context.applicationContext
            val r = object : android.content.BroadcastReceiver() {
                override fun onReceive(c: Context, i: Intent) {
                    if (i.action == Intent.ACTION_USER_PRESENT) refresh(app)
                }
            }
            unlockWatch = r
            runCatching {
                androidx.core.content.ContextCompat.registerReceiver(
                    app, r, android.content.IntentFilter(Intent.ACTION_USER_PRESENT), androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED,
                )
            }
            return true
        }

        /** Millis until the next local midnight (+1 min so the date has surely changed). */
        fun millisToMidnight(nowMs: Long, zone: java.time.ZoneId): Long {
            val now = java.time.Instant.ofEpochMilli(nowMs).atZone(zone)
            val next = now.toLocalDate().plusDays(1).atStartOfDay(zone).plusMinutes(1)
            return java.time.Duration.between(now, next).toMillis().coerceAtLeast(60_000L)
        }

        /** r2: one-shot WorkManager job at local midnight; the job redraws and schedules the next. */
        /** Review r4: aimed with the app's time source (debug clock and zone), not the system clock. */
        fun scheduleMidnight(
            context: Context,
            policy: androidx.work.ExistingWorkPolicy = androidx.work.ExistingWorkPolicy.REPLACE,
            source: Pair<Long, kotlinx.datetime.TimeZone> = AsaHomeInviteWorker.timeSource(context),
        ): Long? {
            val wm = runCatching { androidx.work.WorkManager.getInstance(context) }.getOrNull() ?: return null
            val delay = millisToMidnight(source.first, java.time.ZoneId.of(source.second.id))
            val req = androidx.work.OneTimeWorkRequestBuilder<AsaHomeWidgetMidnightWorker>()
                .setInitialDelay(delay, java.util.concurrent.TimeUnit.MILLISECONDS)
                .build()
            wm.enqueueUniqueWork(MIDNIGHT_WORK, policy, req)
            return delay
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
            scheduleMidnight(app, policy = androidx.work.ExistingWorkPolicy.KEEP)
            app.sendBroadcast(
                Intent(app, AsaHomeWidgetProvider::class.java)
                    .setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids),
            )
        }
    }
}

/** r2: redraws the widget just after local midnight and re-arms itself. */
class AsaHomeWidgetMidnightWorker(context: Context, params: androidx.work.WorkerParameters) :
    androidx.work.CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        AsaHomeWidgetProvider.scheduleMidnight(applicationContext, policy = androidx.work.ExistingWorkPolicy.APPEND_OR_REPLACE)
        AsaHomeWidgetProvider.refresh(applicationContext)
        return Result.success()
    }
}
