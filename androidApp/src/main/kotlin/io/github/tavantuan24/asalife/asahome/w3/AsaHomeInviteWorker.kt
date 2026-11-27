package io.github.tavantuan24.asalife.asahome.w3

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import io.github.tavantuan24.asalife.AsaLifeApplication
import io.github.tavantuan24.asalife.MainActivity
import io.github.tavantuan24.asalife.asahome.life.AsaHomeInvites
import io.github.tavantuan24.asalife.domain.overlay.BubbleRoutes
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import java.util.concurrent.TimeUnit

/**
 * Wave 3: gentle visit invites. Runs in the main process as a one-time WorkManager job aimed at
 * the next allowed window ([AsaHomeInvites.nextAttemptMs], review r4; it was a 3 h period). [AsaHomeInvites.decide] holds every rule (opt-in, permission, quiet hours
 * 22-08, at most 2 a day, 5 h apart, not after a visit today). Tapping opens the AsaHome hub in
 * MainActivity; nothing here starts the `:asahome` engine.
 */
class AsaHomeInviteWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as? AsaLifeApplication ?: return Result.success()
        val feature = app.realContainerOrNull()?.let { app.appContainer.asaHome } ?: return Result.success()
        val glance = runCatching { feature.glance() }
            .onFailure { if (it is kotlinx.coroutines.CancellationException) throw it }
            .getOrNull() ?: run {
            // Review r4: one-time chain: a failed read tries again later instead of ending the chain.
            if (!isStopped) schedule(applicationContext, RETRY_MS, ExistingWorkPolicy.APPEND_OR_REPLACE)
            return Result.success()
        }
        // Review r3: WorkManager stopped us (constraints, cancel, app update): do nothing more.
        if (isStopped) return Result.success()
        val time = app.ownedContainer.timeEnvironment
        val now = time.clock.now()
        val local = now.toLocalDateTime(time.timeZoneProvider.current())
        val prefs = applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val day = local.date.toString()
        val sentToday = if (prefs.getString(K_DAY, "") == day) prefs.getInt(K_COUNT, 0) else 0
        val facts = AsaHomeInvites.Facts(
            enabled = glance.invites,
            permission = canNotify(applicationContext),
            localHour = local.hour,
            sentToday = sentToday,
            lastSentMs = prefs.getLong(K_LAST, 0L),
            nowMs = now.toEpochMilliseconds(),
            visitedToday = glance.visitedToday,
        )
        // r2: the user (or the system) blocked notifications. Stop the periodic work instead of
        // waking up every 3 h for nothing; the settings in the room show the blocked state, and
        // turning invites on again re-schedules it.
        if (glance.invites && !facts.permission) {
            stop(applicationContext)
            return Result.success()
        }
        if (!glance.invites) return Result.success()
        var sent = sentToday
        var last = facts.lastSentMs
        if (AsaHomeInvites.decide(facts) == AsaHomeInvites.Decision.SEND && !isStopped) {
            // Review round E: honest copy. The cat line only when the room's own roll says a cat visits
            // today, the story line only when a chapter is readable, weather from the room weather.
            val (title, body) = AsaHomeInvites.copyFor(
                local.date.toEpochDays().toLong(), sentToday, catVisiting = glance.catVisiting,
                storyReady = glance.storyReady, raining = glance.raining, hour = local.hour,
            )
            if (post(applicationContext, title, body)) {
                sent = sentToday + 1
                last = facts.nowMs
                // Review r4: commit(), not apply(): the process may die right after this job and a
                // lost count would allow a third invite today.
                recordSent(prefs, day, sent, last)
            }
        }
        if (!isStopped) {
            val at = AsaHomeInvites.nextAttemptMs(facts.nowMs, time.timeZoneProvider.current(), sent, last, glance.visitedToday)
            // Inside the running job: append so this run finishes before the next one is armed.
            schedule(applicationContext, at - facts.nowMs, ExistingWorkPolicy.APPEND_OR_REPLACE)
        }
        return Result.success()
    }

    companion object {
        const val CHANNEL_ID = "asahome_invites"
        /** Review r4: one-time job name (the old 3 h periodic job is [LEGACY_PERIODIC], cancelled). */
        const val WORK = "asahome_invites_next"
        const val LEGACY_PERIODIC = "asahome_invites"
        private const val RETRY_MS = 60L * 60 * 1000
        private const val NOTIFICATION_ID = 8_300
        private const val PREFS = "asahome_invites"
        private const val K_DAY = "day"
        private const val K_COUNT = "count"
        private const val K_LAST = "last"

        fun canNotify(context: Context): Boolean {
            val nm = NotificationManagerCompat.from(context)
            val granted = Build.VERSION.SDK_INT < 33 ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            // Round F: a blocked "asahome_invites" channel blocks invites too (app-level on is not enough).
            val importance = if (Build.VERSION.SDK_INT >= 26) nm.getNotificationChannelCompat(CHANNEL_ID)?.importance else null
            return notifyAllowed(granted, nm.areNotificationsEnabled(), importance)
        }

        /** Pure rule (unit tested): permission, app notifications on, and our channel not blocked (null = not created yet). */
        fun notifyAllowed(permissionGranted: Boolean, appEnabled: Boolean, channelImportance: Int?): Boolean =
            permissionGranted && appEnabled && channelImportance != NotificationManagerCompat.IMPORTANCE_NONE

        /**
         * Review r3: the worker stops itself when notifications are blocked. When they are
         * allowed again (checked on app start and when the room opens) and invites are still on,
         * schedule it again. KEEP policy: never a second worker.
         */
        fun resync(context: Context, invitesOn: Boolean): Boolean {
            if (!invitesOn || !canNotify(context)) return false
            setEnabled(context, true)
            return true
        }

        /** Review r3: "Mở cài đặt" from the room when notifications are blocked. */
        fun openSettings(context: Context) {
            val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)
            } else {
                Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:" + context.packageName))
            }
            runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }

        fun stop(context: Context) {
            runCatching { WorkManager.getInstance(context).cancelUniqueWork(WORK) }
            runCatching { WorkManager.getInstance(context).cancelUniqueWork(LEGACY_PERIODIC) }
        }

        fun setEnabled(context: Context, enabled: Boolean) {
            val wm = runCatching { WorkManager.getInstance(context) }.getOrNull() ?: return
            if (!enabled || !canNotify(context)) {
                wm.cancelUniqueWork(WORK)
                wm.cancelUniqueWork(LEGACY_PERIODIC)
                NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
                return
            }
            ensureChannel(context)
            wm.cancelUniqueWork(LEGACY_PERIODIC)
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val (nowMs, zone) = timeSource(context)
            val day = kotlin.time.Instant.fromEpochMilliseconds(nowMs).toLocalDateTime(zone).date.toString()
            val sent = if (prefs.getString(K_DAY, "") == day) prefs.getInt(K_COUNT, 0) else 0
            val at = AsaHomeInvites.nextAttemptMs(nowMs, zone, sent, prefs.getLong(K_LAST, 0L), visitedToday = false)
            // KEEP: turning invites on twice, or every app open, never adds a second job.
            schedule(context, at - nowMs, ExistingWorkPolicy.KEEP)
        }

        internal fun schedule(context: Context, delayMs: Long, policy: ExistingWorkPolicy) {
            val wm = runCatching { WorkManager.getInstance(context) }.getOrNull() ?: return
            val req = OneTimeWorkRequestBuilder<AsaHomeInviteWorker>()
                .setInitialDelay(delayMs.coerceAtLeast(AsaHomeInvites.MIN_RETRY_MS), TimeUnit.MILLISECONDS)
                .build()
            wm.enqueueUniqueWork(WORK, policy, req)
        }

        /** Review r4: synchronous write; returns whether it reached disk. */
        internal fun recordSent(prefs: android.content.SharedPreferences, day: String, count: Int, lastMs: Long): Boolean =
            prefs.edit().putString(K_DAY, day).putInt(K_COUNT, count).putLong(K_LAST, lastMs).commit()

        internal fun prefs(context: Context): android.content.SharedPreferences = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

        /** The app's time source (debug clock + zone) when the container is up, else the system's. */
        fun timeSource(context: Context): Pair<Long, TimeZone> {
            val app = context.applicationContext as? AsaLifeApplication
            val env = runCatching { app?.realContainerOrNull()?.timeEnvironment }.getOrNull()
            if (env != null) return env.clock.now().toEpochMilliseconds() to env.timeZoneProvider.current()
            return System.currentTimeMillis() to TimeZone.currentSystemDefault()
        }

        fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            val channel = NotificationChannel(CHANNEL_ID, "Lời mời ghé nhà Asa", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Tối đa 2 lần mỗi ngày, không gửi từ 22 giờ đến 8 giờ sáng"
            }
            manager.createNotificationChannel(channel)
        }

        fun openIntent(context: Context, request: Int): PendingIntent = PendingIntent.getActivity(
            context,
            request,
            Intent(context, MainActivity::class.java)
                .putExtra(BubbleRoutes.EXTRA, BubbleRoutes.ASAHOME)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        private fun post(context: Context, title: String, body: String): Boolean {
            ensureChannel(context)
            val n = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
                .setAutoCancel(true)
                .setContentIntent(openIntent(context, 8_301))
                .build()
            return try {
                NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, n)
                true
            } catch (_: SecurityException) {
                false
            }
        }
    }
}
