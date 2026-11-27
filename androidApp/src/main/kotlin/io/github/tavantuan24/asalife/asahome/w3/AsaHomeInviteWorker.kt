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
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import io.github.tavantuan24.asalife.AsaLifeApplication
import io.github.tavantuan24.asalife.MainActivity
import io.github.tavantuan24.asalife.asahome.life.AsaHomeInvites
import io.github.tavantuan24.asalife.domain.overlay.BubbleRoutes
import kotlinx.datetime.toLocalDateTime
import java.util.concurrent.TimeUnit

/**
 * Wave 3: gentle visit invites. Runs in the main process on an inexact WorkManager period
 * (3 h, 1 h flex). [AsaHomeInvites.decide] holds every rule (opt-in, permission, quiet hours
 * 22-08, at most 2 a day, 5 h apart, not after a visit today). Tapping opens the AsaHome hub in
 * MainActivity; nothing here starts the `:asahome` engine.
 */
class AsaHomeInviteWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as? AsaLifeApplication ?: return Result.success()
        val feature = app.realContainerOrNull()?.let { app.appContainer.asaHome } ?: return Result.success()
        val glance = runCatching { feature.glance() }
            .onFailure { if (it is kotlinx.coroutines.CancellationException) throw it }
            .getOrNull() ?: return Result.success()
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
        if (AsaHomeInvites.decide(facts) != AsaHomeInvites.Decision.SEND || isStopped) return Result.success()
        // No live guest state outside the room, so never the cat line here (catVisiting = false).
        val (title, body) = AsaHomeInvites.copyFor(local.date.toEpochDays().toLong(), sentToday, catVisiting = false)
        if (post(applicationContext, title, body)) {
            prefs.edit().putString(K_DAY, day).putInt(K_COUNT, sentToday + 1).putLong(K_LAST, facts.nowMs).apply()
        }
        return Result.success()
    }

    companion object {
        const val CHANNEL_ID = "asahome_invites"
        const val WORK = "asahome_invites"
        private const val NOTIFICATION_ID = 8_300
        private const val PREFS = "asahome_invites"
        private const val K_DAY = "day"
        private const val K_COUNT = "count"
        private const val K_LAST = "last"

        fun canNotify(context: Context): Boolean {
            if (Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) return false
            return NotificationManagerCompat.from(context).areNotificationsEnabled()
        }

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
        }

        fun setEnabled(context: Context, enabled: Boolean) {
            val wm = runCatching { WorkManager.getInstance(context) }.getOrNull() ?: return
            if (!enabled || !canNotify(context)) {
                wm.cancelUniqueWork(WORK)
                NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
                return
            }
            ensureChannel(context)
            val req = PeriodicWorkRequestBuilder<AsaHomeInviteWorker>(3, TimeUnit.HOURS, 1, TimeUnit.HOURS).build()
            wm.enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, req)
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
