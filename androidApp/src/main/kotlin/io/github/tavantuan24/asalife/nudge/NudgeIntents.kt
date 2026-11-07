package io.github.tavantuan24.asalife.nudge

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import io.github.tavantuan24.asalife.MainActivity
import io.github.tavantuan24.asalife.domain.nudge.NudgeKind

object NudgeIntents {
    const val EXTRA_KIND = "io.github.tavantuan24.asalife.extra.NUDGE_KIND"
    const val CHANNEL_ID = "asa_nudges"

    fun viewIntent(context: Context, kind: NudgeKind): Intent =
        Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_KIND, kind.name)
        }

    /** Only a known [NudgeKind] name is accepted. Any other extra, including free-text drafts, is ignored. */
    fun kindOf(intent: Intent?): NudgeKind? {
        val raw = intent?.getStringExtra(EXTRA_KIND) ?: return null
        return NudgeKind.entries.firstOrNull { it.name == raw }
    }

    fun contentPending(context: Context, kind: NudgeKind): PendingIntent =
        PendingIntent.getActivity(
            context,
            8_200 + kind.ordinal,
            viewIntent(context, kind),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
}
