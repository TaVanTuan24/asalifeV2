package io.github.tavantuan24.asalife.alarm

import android.content.Context
import io.github.tavantuan24.asalife.R
import io.github.tavantuan24.asalife.app.AppContainer
import io.github.tavantuan24.asalife.domain.alarm.AlarmPhase
import io.github.tavantuan24.asalife.domain.alarm.AlarmRewardPolicy
import io.github.tavantuan24.asalife.domain.schedule.formatMinute
import io.github.tavantuan24.asalife.domain.schedule.segmentsOn
import io.github.tavantuan24.asalife.feature.home.loadTodayGlance
import io.github.tavantuan24.asalife.widget.DayPart
import io.github.tavantuan24.asalife.widget.dayPart
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.datetime.toLocalDateTime

/** Greeting part of the card after an alarm stop; there is no card at night. */
enum class MorningHello { MORNING, AFTERNOON, EVENING }

/** What the Asa card after an alarm stop shows. Nulls and zero are left out; no names, ever. */
data class MorningCardState(
    val hello: MorningHello,
    val paidXu: Long = 0,
    val tasksDone: Int? = null,
    val tasksTotal: Int? = null,
    val firstBlockMinute: Int? = null,
)

/** Same day parts as the widget; null at night (22:00–04:59), where the activity just closes. */
internal fun morningHello(localHour: Int): MorningHello? = when (dayPart(localHour)) {
    DayPart.MORNING -> MorningHello.MORNING
    DayPart.AFTERNOON -> MorningHello.AFTERNOON
    DayPart.EVENING -> MorningHello.EVENING
    DayPart.NIGHT -> null
}

internal fun morningHeading(context: Context, hello: MorningHello): String = context.getString(
    when (hello) {
        MorningHello.MORNING -> R.string.morning_hello_morning
        MorningHello.AFTERNOON -> R.string.morning_hello_afternoon
        MorningHello.EVENING -> R.string.morning_hello_evening
    },
)

internal fun morningBubble(context: Context, state: MorningCardState): String {
    val total = state.tasksTotal?.takeIf { it > 0 }
    val block = state.firstBlockMinute?.let(::formatMinute)
    return listOfNotNull(
        state.paidXu.takeIf { it > 0 }?.let { context.getString(R.string.morning_paid, it.toInt()) },
        when {
            total != null && block != null -> context.getString(R.string.morning_tasks_block, total, block)
            total != null -> context.getString(R.string.morning_tasks, total)
            block != null -> context.getString(R.string.morning_block, block)
            else -> null
        },
    ).joinToString(" ")
}

internal fun morningChips(context: Context, state: MorningCardState): List<String> {
    val total = state.tasksTotal?.takeIf { it > 0 }
    return listOfNotNull(
        total?.let { context.getString(R.string.morning_chip_tasks, state.tasksDone ?: 0, it) },
        state.firstBlockMinute?.let { context.getString(R.string.morning_chip_block, formatMinute(it)) },
    )
}

/**
 * Fills the card once the stop is recorded. The service writes the dismiss, so this waits up to
 * [waitMillis] for it; after that the card shows without xu. Each part that fails is left out.
 */
internal suspend fun loadMorningCard(
    container: AppContainer,
    sessionId: String,
    hello: MorningHello,
    waitMillis: Long = 2_000L,
    pollMillis: Long = 100L,
): MorningCardState {
    val paid = safely {
        val repository = container.alarmRepository ?: return@safely 0L
        var waited = 0L
        var session = repository.findSession(sessionId)
        while (session?.phase != AlarmPhase.DISMISSED && waited < waitMillis) {
            delay(pollMillis)
            waited += pollMillis
            session = repository.findSession(sessionId)
        }
        if (session?.phase != AlarmPhase.DISMISSED || !session.rewardClaimed) return@safely 0L
        val userId = container.profileRepository.initialize().id
        val today = container.questRepository.prepareDay(userId).localDate
        container.questRepository.observeDay(userId, today).first()
            .firstOrNull { it.definition.id == AlarmRewardPolicy.WAKE_QUEST_ID }?.definition?.rewardAmount ?: 0L
    } ?: 0L
    val glance = safely { loadTodayGlance(container) }?.takeIf { it.tasksTotal > 0 }
    val firstBlock = safely {
        val userId = container.profileRepository.initialize().id
        val now = container.timeEnvironment.snapshot()
        val local = now.instant.toLocalDateTime(now.zone)
        val minute = local.hour * 60 + local.minute
        segmentsOn(local.date, container.scheduleRepository.list(userId))
            .filter { !it.overnightTail && it.startMinute > minute }
            .minOfOrNull { it.startMinute }
    }
    return MorningCardState(hello, paid, glance?.tasksDone, glance?.tasksTotal, firstBlock)
}

private suspend fun <T> safely(block: suspend () -> T): T? = try {
    block()
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (_: Throwable) {
    null
}
