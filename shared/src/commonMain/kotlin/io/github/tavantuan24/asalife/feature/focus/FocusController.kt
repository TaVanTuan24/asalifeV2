package io.github.tavantuan24.asalife.feature.focus

import io.github.tavantuan24.asalife.domain.focus.FocusPolicy
import io.github.tavantuan24.asalife.domain.focus.FocusSession
import io.github.tavantuan24.asalife.domain.repository.ProfileRepository
import io.github.tavantuan24.asalife.domain.repository.QuestRepository
import io.github.tavantuan24.asalife.domain.repository.SettingsRepository
import io.github.tavantuan24.asalife.domain.time.TimeEnvironment
import io.github.tavantuan24.asalife.platform.FocusNotice
import io.github.tavantuan24.asalife.platform.FocusScheduler
import io.github.tavantuan24.asalife.platform.NoOpFocusNotice
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** A session this call finished; [paidXu] is 0 when today's focus xu was already claimed. */
data class FocusSettled(val paidXu: Long)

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
    private val notice: FocusNotice = NoOpFocusNotice,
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

    /** Sets the end alarm and the notice again, e.g. after a reboot or a clock change. */
    suspend fun reschedule() = lock.withLock {
        val session = settings.focusSession(profiles.initialize().id)
        if (session?.running == true) scheduler.schedule(FocusPolicy.remaining(session, now())) else scheduler.cancel()
        // No session: leave the notice alone, it may be the done notice.
        session?.let { notice.show(it, now()) }
    }

    /** Posts the notice again with the current progress; the minute tick calls this. */
    suspend fun refreshNotice() = lock.withLock {
        settings.focusSession(profiles.initialize().id)?.let { notice.show(it, now()) }
    }

    /** Non-null when this call finished a session. The reward is claimed for today, at most once. */
    suspend fun settle(): FocusSettled? = lock.withLock {
        val userId = profiles.initialize().id
        val session = settings.focusSession(userId) ?: return@withLock null
        if (!FocusPolicy.done(session, now())) return@withLock null
        val today = quests.prepareDay(userId).localDate
        val quest = quests.observeDay(userId, today).first().firstOrNull { it.definition.id == FocusPolicy.QUEST_ID }
        val paid = if (quest != null && quest.canComplete) {
            quests.complete(userId, FocusPolicy.QUEST_ID, today, quest.attempt.id)
            quest.definition.rewardAmount
        } else {
            0L
        }
        settings.setFocusSession(userId, null)
        notice.clear()
        FocusSettled(paid)
    }

    private suspend fun update(change: (FocusSession?, Long) -> FocusSession?) = lock.withLock {
        val userId = profiles.initialize().id
        val session = change(settings.focusSession(userId), now())
        settings.setFocusSession(userId, session)
        showOrClear(session)
    }

    private fun showOrClear(session: FocusSession?) {
        if (session == null) notice.clear() else notice.show(session, now())
    }
}
