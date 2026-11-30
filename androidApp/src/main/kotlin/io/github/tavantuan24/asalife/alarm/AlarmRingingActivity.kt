package io.github.tavantuan24.asalife.alarm

import android.app.KeyguardManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import io.github.tavantuan24.asalife.AsaLifeApplication
import io.github.tavantuan24.asalife.MainActivity
import io.github.tavantuan24.asalife.app.theme.AsaV2Theme
import io.github.tavantuan24.asalife.domain.alarm.AlarmPhase
import io.github.tavantuan24.asalife.domain.alarm.AlarmSessionStateMachine
import io.github.tavantuan24.asalife.domain.alarm.formatClock
import io.github.tavantuan24.asalife.domain.overlay.BubbleRoutes
import io.github.tavantuan24.asalife.domain.time.createAndroidTimeEnvironment
import io.github.tavantuan24.asalife.feature.alarm.AlarmRingingScreen
import io.github.tavantuan24.asalife.feature.alarm.RingingUiState
import kotlin.time.Instant
import kotlinx.coroutines.launch
import kotlinx.datetime.toLocalDateTime

/**
 * Lock-screen UI for a session the service already started. Opening this
 * activity by itself does not create a session and cannot claim a reward.
 */
class AlarmRingingActivity : ComponentActivity() {
    private var occurrence by mutableStateOf(AlarmRingingNow.Ring("", 0L))

    /** Non-null after a stop on this screen: the Asa card (mockup 2B) replaces the ring. */
    private var morning by mutableStateOf<MorningCardState?>(null)

    /** The PIN or pattern screen is up for "Mở khóa"; it may stop this activity without leaving. */
    private var unlocking = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON,
            )
        }
        occurrence = AlarmRingingNow.Ring(
            intent.getStringExtra(AlarmIntents.EXTRA_ALARM_ID).orEmpty(),
            intent.getLongExtra(AlarmIntents.EXTRA_SCHEDULED_AT, 0L),
        )
        setContent {
            AsaV2Theme {
                morning?.let { card ->
                    val speaking by AsaBriefingNow.speaking.collectAsState()
                    MorningCardScreen(
                        card,
                        onUnlock = ::unlockToHome,
                        onLater = ::finish,
                        speaking = speaking,
                        onHush = AsaBriefingNow::hush,
                    )
                    return@AsaV2Theme
                }
                // A new occurrence gets fresh UI state, including challenge taps; the same one keeps its progress.
                key(occurrence) {
                    val (alarmId, scheduledAt) = occurrence
                    var state by remember { mutableStateOf(RingingUiState(null, "", "", 0, false, empty = true)) }
                    LaunchedEffect(Unit) {
                        state = load(alarmId, scheduledAt)
                    }
                    AlarmRingingScreen(
                        state = state,
                        onDismiss = {
                            // Cleared now, not when the service gets the command, so returning to the app does not reopen this screen.
                            clearThisOccurrence(alarmId, scheduledAt)
                            command(AlarmIntents.ACTION_DISMISS, alarmId, scheduledAt)
                            // A reminder during the day ends with its stop; the card is for waking up.
                            if (AsaBriefingNow.isReminder(alarmId, scheduledAt)) finish() else showMorningCard(state.sessionId)
                        },
                        onSnooze = {
                            clearThisOccurrence(alarmId, scheduledAt)
                            command(AlarmIntents.ACTION_SNOOZE, alarmId, scheduledAt)
                            finish()
                        },
                        onClose = { finish() },
                    )
                }
            }
        }
    }

    /** singleInstance: a notification or full-screen intent for another ring reuses this activity. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val alarmId = intent.getStringExtra(AlarmIntents.EXTRA_ALARM_ID)
        val scheduledAt = intent.getLongExtra(AlarmIntents.EXTRA_SCHEDULED_AT, 0L)
        if (alarmId.isNullOrBlank() || scheduledAt <= 0L) return
        setIntent(intent)
        // A new ring wins over the card.
        morning = null
        occurrence = AlarmRingingNow.Ring(alarmId, scheduledAt)
    }

    /** Leaving the card (screen off, home) closes it, so it is not found hours later. */
    override fun onStop() {
        super.onStop()
        if (morning != null && !unlocking) finish()
    }

    /** Sent after the stop command, never before: the card never delays the dismiss. */
    private fun showMorningCard(sessionId: String?) {
        val unlocked = deviceUserUnlocked()
        val container = (application as? AsaLifeApplication)?.takeIf { unlocked }?.appContainer
        val time = container?.timeEnvironment ?: createAndroidTimeEnvironment()
        val now = time.snapshot()
        val hello = morningHello(now.instant.toLocalDateTime(now.zone).hour)
        if (hello == null) {
            finish()
            return
        }
        morning = MorningCardState(hello)
        if (container == null || sessionId == null) return
        val shown = occurrence
        lifecycleScope.launch {
            val loaded = loadMorningCard(container, sessionId, hello)
            if (morning != null && occurrence == shown) morning = loaded
        }
    }

    private fun unlockToHome() {
        val keyguard = getSystemService(KeyguardManager::class.java)
        if (keyguard == null || !keyguard.isKeyguardLocked) {
            openHome()
            return
        }
        unlocking = true
        keyguard.requestDismissKeyguard(
            this,
            object : KeyguardManager.KeyguardDismissCallback() {
                override fun onDismissSucceeded() = openHome()

                override fun onDismissCancelled() {
                    unlocking = false
                }

                override fun onDismissError() {
                    unlocking = false
                }
            },
        )
    }

    private fun openHome() {
        startActivity(
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra(BubbleRoutes.EXTRA, BubbleRoutes.HOME),
        )
        finish()
    }

    private suspend fun load(alarmId: String?, scheduledAt: Long): RingingUiState {
        val empty = RingingUiState(null, "", "", 0, false, empty = true)
        if (alarmId.isNullOrBlank() || scheduledAt <= 0L) return empty
        if (!deviceUserUnlocked()) return lockedRingingUi(this, alarmId, scheduledAt)
        val container = (application as? AsaLifeApplication)?.appContainer ?: return empty
        val origin = Instant.fromEpochMilliseconds(scheduledAt)
        val sessionId = AlarmSessionStateMachine.sessionId(alarmId, origin)
        val session = container.alarmRepository?.findSession(sessionId) ?: return empty
        if (session.phase != AlarmPhase.RINGING) return empty
        val zone = container.timeEnvironment.snapshot().zone
        val local = origin.toLocalDateTime(zone)
        val alarm = container.alarmRepository?.find(alarmId)
        val label = alarm?.label ?: "Báo thức"
        return RingingUiState(
            sessionId = session.sessionId,
            clock = formatClock(local.hour, local.minute),
            label = label,
            snoozeCount = session.snoozeCount,
            snoozeAllowed = AlarmSessionStateMachine.canSnooze(session),
            empty = false,
            challengeTaps = if (alarm?.dismissChallenge == true) CHALLENGE_TAPS else 0,
        )
    }

    internal companion object {
        const val CHALLENGE_TAPS = 3

        /**
         * Lock-screen state before the first unlock. The alarm label stays
         * in credential storage, so this shows the time and a generic title.
         */
        suspend fun lockedRingingUi(context: android.content.Context, alarmId: String, scheduledAt: Long): RingingUiState {
            val zone = createAndroidTimeEnvironment().snapshot().zone
            val local = Instant.fromEpochMilliseconds(scheduledAt).toLocalDateTime(zone)
            val row = runCatching {
                DirectBootStore(context).read().alarms.firstOrNull { it.id == alarmId }
            }.getOrNull()
            val snoozeCount = row?.snoozeCount ?: 0
            return RingingUiState(
                sessionId = null,
                clock = formatClock(local.hour, local.minute),
                label = AlarmActions.GENERIC_TITLE,
                snoozeCount = snoozeCount,
                snoozeAllowed = snoozeCount < AlarmSessionStateMachine.MAX_SNOOZES,
                empty = false,
                challengeTaps = if (row?.dismissChallenge == true) CHALLENGE_TAPS else 0,
            )
        }
    }

    private fun clearThisOccurrence(alarmId: String?, scheduledAt: Long) {
        if (alarmId.isNullOrBlank() || scheduledAt <= 0L) return
        AlarmRingingNow.clear(alarmId, scheduledAt)
    }

    private fun command(action: String, alarmId: String?, scheduledAt: Long) {
        if (alarmId.isNullOrBlank() || scheduledAt <= 0L) return
        startService(
            Intent(this, AlarmRingService::class.java).apply {
                this.action = action
                putExtra(AlarmIntents.EXTRA_ALARM_ID, alarmId)
                putExtra(AlarmIntents.EXTRA_SCHEDULED_AT, scheduledAt)
            },
        )
    }
}
