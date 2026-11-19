package io.github.tavantuan24.asalife.feature.focus

import io.github.tavantuan24.asalife.domain.focus.FocusPolicy
import io.github.tavantuan24.asalife.domain.focus.FocusSession
import io.github.tavantuan24.asalife.domain.repository.ProfileRepository
import io.github.tavantuan24.asalife.domain.repository.QuestRepository
import io.github.tavantuan24.asalife.domain.repository.SettingsRepository
import io.github.tavantuan24.asalife.domain.time.TimeEnvironment
import io.github.tavantuan24.asalife.platform.FocusScheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Start, pause, resume and cancel the 25-minute session, and claim the focus task once it is done.
 * The only code that completes the focus task; the generic "Hoàn thành" button never does.
 */
class FocusController(
    private val profiles: ProfileRepository,
    private val settings: SettingsRepository,
    private val quests: QuestRepository,
    private val time: TimeEnvironment,
    private val scheduler: FocusScheduler,
) {
    private val lock = Mutex()

    fun now(): Long = time.snapshot().instant.toEpochMilliseconds()

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun observe(): Flow<FocusSession?> =
        flow { emit(profiles.initialize().id) }.flatMapLatest { settings.observeFocusSession(it) }

    suspend fun start() = update { _, now ->
        FocusPolicy.start(now).also { scheduler.schedule(FocusPolicy.DURATION_MILLIS) }
    }

    suspend fun pause() = update { session, now ->
        session?.let { FocusPolicy.pause(it, now) }.also { scheduler.cancel() }
    }

    suspend fun resume() = update { session, now ->
        session?.let { FocusPolicy.resume(it, now) }?.also { scheduler.schedule(FocusPolicy.remaining(it, now)) }
    }

    suspend fun cancel() = update { _, _ ->
        scheduler.cancel()
        null
    }

    /** Sets the end alarm again for a running session, e.g. after a reboot or a clock change. */
    suspend fun reschedule() = lock.withLock {
        val session = settings.focusSession(profiles.initialize().id)
        if (session?.running == true) scheduler.schedule(FocusPolicy.remaining(session, now())) else scheduler.cancel()
    }

    /** True when this call finished a session. The reward is claimed for today, at most once. */
    suspend fun settle(): Boolean = lock.withLock {
        val userId = profiles.initialize().id
        val session = settings.focusSession(userId) ?: return@withLock false
        if (!FocusPolicy.done(session, now())) return@withLock false
        val today = quests.prepareDay(userId).localDate
        val quest = quests.observeDay(userId, today).first().firstOrNull { it.definition.id == FocusPolicy.QUEST_ID }
        if (quest != null && quest.canComplete) {
            quests.complete(userId, FocusPolicy.QUEST_ID, today, quest.attempt.id)
        }
        settings.setFocusSession(userId, null)
        true
    }

    private suspend fun update(change: (FocusSession?, Long) -> FocusSession?) = lock.withLock {
        val userId = profiles.initialize().id
        settings.setFocusSession(userId, change(settings.focusSession(userId), now()))
    }
}
