package io.github.tavantuan24.asalife.feature.schedule

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.tavantuan24.asalife.data.remote.InterpretOutcome
import io.github.tavantuan24.asalife.data.remote.ScheduleInterpreter
import io.github.tavantuan24.asalife.domain.repository.ScheduleRepository
import io.github.tavantuan24.asalife.domain.repository.ScheduleWriteResult
import io.github.tavantuan24.asalife.domain.schedule.ScheduleCategory
import io.github.tavantuan24.asalife.domain.schedule.ScheduleInterval
import io.github.tavantuan24.asalife.domain.schedule.ScheduleWeekday
import io.github.tavantuan24.asalife.domain.schedule.conflictingIds
import io.github.tavantuan24.asalife.domain.schedule.fitsTemplateWindow
import io.github.tavantuan24.asalife.domain.schedule.formatMinute
import io.github.tavantuan24.asalife.domain.schedule.parseMinute
import io.github.tavantuan24.asalife.domain.schedule.templateBlockReason
import io.github.tavantuan24.asalife.domain.schedule.validateInterval
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ScheduleEditor(
    val id: String = "",
    val title: String = "",
    val category: ScheduleCategory = ScheduleCategory.WORK,
    val weekdaysMask: Int = ScheduleWeekday.MONDAY.bit or ScheduleWeekday.TUESDAY.bit or
        ScheduleWeekday.WEDNESDAY.bit or ScheduleWeekday.THURSDAY.bit or ScheduleWeekday.FRIDAY.bit,
    val legacyDate: String? = null,
    val originalStart: Int? = null,
    val originalEnd: Int? = null,
    val start: String = "08:30",
    val end: String = "12:00",
    val error: String? = null,
)

data class SchedulePreview(
    val events: List<ScheduleInterval>,
    val conflicts: Set<String>,
    val note: String?,
)

data class ScheduleUiState(
    val rules: List<ScheduleInterval> = emptyList(),
    val editor: ScheduleEditor? = null,
    val phrase: String = "",
    val sheetOpen: Boolean = false,
    val asking: Boolean = false,
    val preview: SchedulePreview? = null,
    val message: String? = null,
    val ready: Boolean = false,
)

class ScheduleViewModel(
    private val userId: suspend () -> String,
    private val repository: ScheduleRepository,
    private val interpreter: ScheduleInterpreter,
) : ViewModel() {
    private val _state = MutableStateFlow(ScheduleUiState())
    val state: StateFlow<ScheduleUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val id = runCatching { userId() }.getOrNull() ?: return@launch
            repository.observe(id).collect { rules ->
                _state.update { it.copy(rules = rules, ready = true) }
            }
        }
    }

    fun beginAdd() {
        _state.update { it.copy(editor = ScheduleEditor(), message = null) }
    }

    fun beginEdit(id: String) {
        val rule = _state.value.rules.firstOrNull { it.id == id } ?: return
        _state.update {
            it.copy(
                editor = ScheduleEditor(
                    id = rule.id,
                    title = rule.title,
                    category = rule.category,
                    weekdaysMask = rule.weekdaysMask,
                    legacyDate = rule.localDate,
                    originalStart = rule.startMinute,
                    originalEnd = rule.endMinute,
                    start = formatMinute(rule.startMinute),
                    end = formatMinute(rule.endMinute),
                ),
                message = null,
            )
        }
    }

    fun edit(editor: ScheduleEditor) {
        _state.update { it.copy(editor = editor.copy(error = null)) }
    }

    fun dismissEditor() {
        _state.update { it.copy(editor = null) }
    }

    fun saveEditor() {
        val editor = _state.value.editor ?: return
        val start = parseMinute(editor.start)
        val end = parseMinute(editor.end)
        if (start == null || end == null) {
            _state.update { it.copy(editor = editor.copy(error = "time")) }
            return
        }
        val existing = _state.value.rules.firstOrNull { it.id == editor.id }
        val sameTimes = editor.id.isNotBlank() && editor.originalStart == start && editor.originalEnd == end
        val legacyDate = editor.legacyDate?.takeIf { it.isNotBlank() }
        if (legacyDate == null && ScheduleWeekday.fromMask(editor.weekdaysMask).isEmpty()) {
            _state.update { it.copy(editor = editor.copy(error = "when")) }
            return
        }
        if (!sameTimes && !fitsTemplateWindow(start, end)) {
            _state.update { it.copy(editor = editor.copy(error = "window")) }
            return
        }
        val interval = ScheduleInterval(
            id = editor.id,
            title = editor.title,
            category = editor.category,
            weekdaysMask = if (legacyDate == null) editor.weekdaysMask else 0,
            startMinute = start,
            endMinute = end,
            localDate = legacyDate,
            exceptionDates = existing?.exceptionDates ?: emptySet(),
        )
        validateInterval(interval)?.let { reason ->
            _state.update { it.copy(editor = editor.copy(error = reason)) }
            return
        }
        viewModelScope.launch {
            when (val result = repository.save(currentUser() ?: return@launch, interval)) {
                ScheduleWriteResult.Saved -> _state.update { it.copy(editor = null, message = null) }
                is ScheduleWriteResult.Rejected -> _state.update { it.copy(editor = editor.copy(error = result.reason)) }
                is ScheduleWriteResult.Failed -> _state.update { it.copy(message = "save_failed") }
            }
        }
    }

    fun delete(id: String) {
        viewModelScope.launch {
            when (repository.delete(currentUser() ?: return@launch, id)) {
                ScheduleWriteResult.Saved -> _state.update { it.copy(editor = null) }
                else -> _state.update { it.copy(message = "save_failed") }
            }
        }
    }

    fun openAi() {
        _state.update { it.copy(sheetOpen = true, message = null, asking = false) }
    }

    fun closeAi() {
        _state.update { it.copy(sheetOpen = false, asking = false) }
    }

    fun setPhrase(value: String) {
        _state.update { it.copy(phrase = value.take(500), message = null) }
    }

    fun interpret() {
        val phrase = _state.value.phrase.trim()
        if (phrase.isEmpty() || _state.value.asking) return
        _state.update { it.copy(asking = true, message = null, preview = null) }
        viewModelScope.launch {
            val outcome = try {
                interpreter.interpret(phrase)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                InterpretOutcome.Failed("offline")
            }
            when (outcome) {
                is InterpretOutcome.Failed -> _state.update {
                    it.copy(asking = false, preview = null, sheetOpen = true, message = outcome.reason)
                }
                is InterpretOutcome.Draft -> _state.update {
                    it.copy(
                        asking = false,
                        sheetOpen = false,
                        preview = SchedulePreview(
                            events = outcome.events,
                            conflicts = conflictingIds(it.rules, outcome.events),
                            note = outcome.note,
                        ),
                    )
                }
            }
        }
    }

    fun editPreview(index: Int, event: ScheduleInterval) {
        val preview = _state.value.preview ?: return
        val events = preview.events.toMutableList()
        if (index !in events.indices) return
        events[index] = event.copy(ambiguous = false)
        _state.update {
            it.copy(
                preview = preview.copy(events = events, conflicts = conflictingIds(it.rules, events)),
                message = null,
            )
        }
    }

    fun cancelPreview() {
        _state.update { it.copy(preview = null, asking = false, message = null) }
    }

    fun confirmPreview(replaceConflicts: Boolean) {
        val preview = _state.value.preview ?: return
        val blocked = preview.events.firstNotNullOfOrNull(::templateBlockReason)
        if (blocked != null) {
            _state.update { it.copy(message = blocked) }
            return
        }
        viewModelScope.launch {
            val id = currentUser() ?: return@launch
            val replace = if (replaceConflicts) preview.conflicts else emptySet()
            when (val result = repository.confirm(id, preview.events, replace)) {
                ScheduleWriteResult.Saved -> _state.update {
                    it.copy(preview = null, phrase = "", message = null, sheetOpen = false)
                }
                is ScheduleWriteResult.Rejected -> _state.update { it.copy(message = result.reason) }
                is ScheduleWriteResult.Failed -> _state.update { it.copy(message = "save_failed") }
            }
        }
    }

    private suspend fun currentUser(): String? = runCatching { userId() }.getOrNull()
}
