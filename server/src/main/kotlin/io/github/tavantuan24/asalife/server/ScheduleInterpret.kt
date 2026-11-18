package io.github.tavantuan24.asalife.server

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class ScheduleInterpretRequest(
    val installId: String,
    val text: String,
)

@Serializable
data class ScheduleEventWire(
    val title: String,
    val category: String,
    val weekdays: List<String> = emptyList(),
    val date: String? = null,
    val start: String,
    val end: String,
    val ambiguous: Boolean = false,
)

@Serializable
data class ScheduleInterpretResponse(
    val events: List<ScheduleEventWire>,
    val note: String? = null,
)

sealed interface ScheduleOutcome {
    data class Ok(val body: ScheduleInterpretResponse) : ScheduleOutcome

    data class Rejected(val status: Int, val error: ErrorResponse) : ScheduleOutcome
}

class ScheduleHandler(
    private val limiter: RateLimiter,
    private val provider: LlmProvider,
    private val config: ServerConfig,
) {
    suspend fun interpret(request: ScheduleInterpretRequest?, ip: String): ScheduleOutcome {
        val parsed = request ?: return bad(400, "body")
        if (!validInstallId(parsed.installId)) return bad(400, "installId")
        val text = parsed.text.replace("\u0000", "").trim()
        if (text.isEmpty() || text.length > SCHEDULE_TEXT_MAX) return bad(400, "text")
        when (val decision = limiter.acquire(parsed.installId, ip)) {
            is RateDecision.Blocked -> return ScheduleOutcome.Rejected(
                429,
                ErrorResponse(error = "rate_limited", scope = decision.scope),
            )
            RateDecision.Allowed -> Unit
        }
        val model = if (!config.providerConfigured) {
            null
        } else {
            try {
                provider.complete(
                    listOf(
                        LlmTurn("system", SCHEDULE_PROMPT),
                        LlmTurn("user", text),
                    ),
                    maxTokens = SCHEDULE_MAX_TOKENS,
                )
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                null
            }
        }
        return when (val resolved = resolveSchedule(text, model)) {
            is ResolvedSchedule.Ready -> ScheduleOutcome.Ok(resolved.response)
            ResolvedSchedule.Invalid -> bad(422, "schedule")
        }
    }

    private fun bad(status: Int, detail: String) =
        ScheduleOutcome.Rejected(status, ErrorResponse(error = "invalid_request", detail = detail))
}

private const val SCHEDULE_PROMPT =
    "Return JSON only. Interpret 'to Nh' as clock hour N, using the afternoon when that hour is not after the start. " +
        "Do not treat Nh as a duration. Split work around an explicit lunch. " +
        "Never add alternate readings such as 08:30-14:30 or 12:45-14:45. " +
        "Merge blocks with the same title and times on several days into one event listing all those weekdays."

const val SCHEDULE_TEXT_MAX = 1000

// A whole-week draft (up to 32 events) does not fit the 256-token chat cap.
const val SCHEDULE_MAX_TOKENS = 2048

internal sealed interface ResolvedSchedule {
    data class Ready(val response: ScheduleInterpretResponse) : ResolvedSchedule

    data object Invalid : ResolvedSchedule
}

private val strictJson = Json { ignoreUnknownKeys = false; isLenient = false }

internal fun resolveSchedule(text: String, modelJson: String?): ResolvedSchedule {
    val phrase = parsePhrase(text)
    if (phrase != null) {
        return ResolvedSchedule.Ready(ScheduleInterpretResponse(events = splitMeals(phrase), note = null))
    }
    val decoded = modelJson?.let { raw ->
        val json = raw.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        runCatching { strictJson.decodeFromString<ScheduleInterpretResponse>(json) }.getOrNull()
    } ?: return ResolvedSchedule.Invalid
    val split = splitMeals(decoded.events)
    if (!validEvents(split)) return ResolvedSchedule.Invalid
    return ResolvedSchedule.Ready(decoded.copy(events = split))
}

internal fun splitMeals(events: List<ScheduleEventWire>): List<ScheduleEventWire> {
    val grouped = events.groupBy { it.date ?: it.weekdays.sorted().joinToString(",") }
    return events.map { it.date ?: it.weekdays.sorted().joinToString(",") }.distinct().flatMap { key ->
        splitGroup(grouped.getValue(key))
    }
}

private fun splitGroup(group: List<ScheduleEventWire>): List<ScheduleEventWire> {
    val pending = group.toMutableList()
    group.filter { it.category == "MEAL" }.forEach { meal ->
        val mealStart = minutes(meal.start) ?: return@forEach
        val mealEnd = minutes(meal.end) ?: return@forEach
        if (mealEnd <= mealStart) return@forEach
        val index = pending.indexOfFirst { work ->
            val start = minutes(work.start) ?: return@indexOfFirst false
            val end = minutes(work.end) ?: return@indexOfFirst false
            work.category == "WORK" && end > start && start <= mealStart && end >= mealEnd && end - start > mealEnd - mealStart
        }
        if (index < 0) return@forEach
        val work = pending.removeAt(index)
        val pieces = buildList {
            if (mealStart > (minutes(work.start) ?: 0)) add(work.copy(start = clock(minutes(work.start)!!), end = clock(mealStart)))
            if ((minutes(work.end) ?: 0) > mealEnd) add(work.copy(start = clock(mealEnd), end = work.end))
        }
        pending.addAll(index, pieces)
    }
    return pending.sortedBy { minutes(it.start) ?: 0 }
}

private fun validEvents(events: List<ScheduleEventWire>): Boolean {
    if (events.isEmpty() || events.size > 32) return false
    return events.all { event ->
        event.title.isNotBlank() && event.title.length <= 40 &&
            event.category in CATEGORIES &&
            minutes(event.start) != null && minutes(event.end) != null &&
            minutes(event.start) != minutes(event.end) &&
            (event.weekdays.isNotEmpty() xor (event.date != null)) &&
            event.weekdays.all { it in WEEKDAYS }
    }
}

private val CATEGORIES = setOf("WORK", "STUDY", "HEALTH", "MEAL", "MEETING", "REST")
private val WEEKDAYS = listOf("MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY", "SUNDAY")

private fun parsePhrase(text: String): List<ScheduleEventWire>? {
    val clauses = text.split(Regex("""\s*(?:,|;|\band\b|\bvà\b)\s*""", RegexOption.IGNORE_CASE))
        .map { it.trim() }
        .filter { it.isNotEmpty() }
    if (clauses.isEmpty()) return null
    var days: List<String>? = null
    val events = mutableListOf<ScheduleEventWire>()
    clauses.forEach { clause ->
        val foundDays = weekdaysIn(clause)
        if (foundDays != null) days = foundDays
        val category = categoryIn(clause) ?: return null
        val range = timeRange(clause) ?: return null
        val activeDays = days ?: return null
        events += ScheduleEventWire(
            title = titleFor(category),
            category = category,
            weekdays = activeDays,
            start = range.first,
            end = range.second,
            ambiguous = false,
        )
    }
    return events
}

private fun categoryIn(clause: String): String? {
    val lower = clause.lowercase()
    return when {
        Regex("""lunch|ăn trưa|bữa trưa|meal""").containsMatchIn(lower) -> "MEAL"
        Regex("""học|study""").containsMatchIn(lower) -> "STUDY"
        Regex("""họp|meeting""").containsMatchIn(lower) -> "MEETING"
        Regex("""khỏe|gym|health""").containsMatchIn(lower) -> "HEALTH"
        Regex("""nghỉ|rest""").containsMatchIn(lower) -> "REST"
        Regex("""work|công việc|làm việc""").containsMatchIn(lower) -> "WORK"
        else -> null
    }
}

private fun titleFor(category: String): String = when (category) {
    "MEAL" -> "Ăn trưa"
    "STUDY" -> "Học tập"
    "MEETING" -> "Cuộc họp"
    "HEALTH" -> "Sức khỏe"
    "REST" -> "Nghỉ ngơi"
    else -> "Công việc"
}

private fun weekdaysIn(clause: String): List<String>? {
    val lower = clause.lowercase()
    val range = Regex(
        """(mon(?:day)?|thứ\s*2|thứ\s*hai|t2)\s*(?:-|–|to|đến)\s*(fri(?:day)?|thứ\s*6|thứ\s*sáu|t6)""",
    ).containsMatchIn(lower)
    if (range) return WEEKDAYS.take(5)
    val singles = DAY_TOKENS.mapNotNull { (token, name) -> if (lower.contains(token)) name else null }.distinct()
    return singles.takeIf { it.isNotEmpty() }
}

private val DAY_TOKENS = listOf(
    "monday" to "MONDAY",
    "mon" to "MONDAY",
    "thứ 2" to "MONDAY",
    "thứ hai" to "MONDAY",
    "tuesday" to "TUESDAY",
    "tue" to "TUESDAY",
    "thứ 3" to "TUESDAY",
    "wednesday" to "WEDNESDAY",
    "wed" to "WEDNESDAY",
    "thứ 4" to "WEDNESDAY",
    "thursday" to "THURSDAY",
    "thu" to "THURSDAY",
    "thứ 5" to "THURSDAY",
    "friday" to "FRIDAY",
    "fri" to "FRIDAY",
    "thứ 6" to "FRIDAY",
    "saturday" to "SATURDAY",
    "sat" to "SATURDAY",
    "thứ 7" to "SATURDAY",
    "sunday" to "SUNDAY",
    "sun" to "SUNDAY",
    "chủ nhật" to "SUNDAY",
)

private fun timeRange(clause: String): Pair<String, String>? {
    val matches = TIME.findAll(clause).toList()
    if (matches.size < 2) return null
    val start = readTime(matches[0], endAfter = null) ?: return null
    val end = readTime(matches[1], endAfter = start) ?: return null
    return clock(start) to clock(end)
}

private val TIME = Regex("""(\d{1,2}):(\d{2})|(\d{1,2})h(\d{2})|(\d{1,2})h\b|(\d{1,2})\s*giờ""")

private fun readTime(match: MatchResult, endAfter: Int?): Int? {
    val hour: Int
    val minute: Int
    val hourOnly: Boolean
    when {
        match.groupValues[1].isNotEmpty() -> {
            hour = match.groupValues[1].toInt()
            minute = match.groupValues[2].toInt()
            hourOnly = false
        }
        match.groupValues[3].isNotEmpty() -> {
            hour = match.groupValues[3].toInt()
            minute = match.groupValues[4].toInt()
            hourOnly = false
        }
        match.groupValues[5].isNotEmpty() -> {
            hour = match.groupValues[5].toInt()
            minute = 0
            hourOnly = true
        }
        else -> {
            hour = match.groupValues[6].toInt()
            minute = 0
            hourOnly = true
        }
    }
    if (minute !in 0..59 || hour !in 0..23) return null
    var resolved = hour
    if (hourOnly && endAfter != null && hour < 12 && hour * 60 + minute <= endAfter) resolved += 12
    if (resolved !in 0..23) return null
    return resolved * 60 + minute
}

private fun minutes(text: String): Int? {
    val match = Regex("""^(\d{2}):(\d{2})$""").matchEntire(text) ?: return null
    val hour = match.groupValues[1].toInt()
    val minute = match.groupValues[2].toInt()
    if (hour !in 0..23 || minute !in 0..59) return null
    return hour * 60 + minute
}

private fun clock(minute: Int): String =
    (minute / 60).toString().padStart(2, '0') + ":" + (minute % 60).toString().padStart(2, '0')
