package io.github.tavantuan24.asalife.nudge

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import io.github.tavantuan24.asalife.MainActivity
import io.github.tavantuan24.asalife.domain.nudge.NudgeDrafts
import io.github.tavantuan24.asalife.domain.nudge.NudgeKind

object NudgeIntents {
    const val EXTRA_OPEN_CHAT = "io.github.tavantuan24.asalife.extra.OPEN_CHAT"
    const val EXTRA_CHAT_DRAFT = "io.github.tavantuan24.asalife.extra.CHAT_DRAFT"
    const val CHANNEL_ID = "asa_nudges"

    fun viewIntent(context: Context, kind: NudgeKind): Intent {
        val draft = NudgeDrafts.forKind(kind)
        return Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            if (draft != null) {
                putExtra(EXTRA_OPEN_CHAT, true)
                putExtra(EXTRA_CHAT_DRAFT, draft)
            }
        }
    }

    fun contentPending(context: Context, kind: NudgeKind): PendingIntent =
        PendingIntent.getActivity(
            context,
            8_200 + kind.ordinal,
            viewIntent(context, kind),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
}
