package io.github.tavantuan24.asalife.domain.schedule

interface ScheduleInterpreter {
    suspend fun interpret(text: String): InterpretOutcome
}

sealed interface InterpretOutcome {
    data class Draft(val events: List<ScheduleInterval>, val note: String?) : InterpretOutcome

    data class Failed(val reason: String) : InterpretOutcome
}
