package io.github.tavantuan24.asalife.widget

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import io.github.tavantuan24.asalife.MainActivity
import io.github.tavantuan24.asalife.domain.overlay.BubbleRoutes

object WidgetIntents {
    const val EXTRA_OPEN_CHAT = "io.github.tavantuan24.asalife.extra.WIDGET_OPEN_CHAT"

    fun openAlarms(context: Context): PendingIntent =
        PendingIntent.getActivity(
            context,
            8_351,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(BubbleRoutes.EXTRA, BubbleRoutes.ALARMS)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    /** Opens the app with the chat sheet up and an empty draft. */
    fun openChat(context: Context): PendingIntent =
        PendingIntent.getActivity(
            context,
            8_350, // 8_300 is the focus-done notice; sharing it would swap extras
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(EXTRA_OPEN_CHAT, true)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
}
