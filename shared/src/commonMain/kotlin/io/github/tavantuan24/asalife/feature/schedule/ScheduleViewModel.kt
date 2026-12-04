package io.github.tavantuan24.asalife.feature.schedule

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.tavantuan24.asalife.app.rememberedScheduleView
import io.github.tavantuan24.asalife.domain.schedule.InterpretOutcome
import io.github.tavantuan24.asalife.domain.schedule.ScheduleInterpreter
import io.github.tavantuan24.asalife.domain.chat.ChatScheduleAction
import io.github.tavantuan24.asalife.domain.repository.ScheduleRepository
import io.github.tavantuan24.asalife.domain.repository.ScheduleWriteResult
import io.github.tavantuan24.asalife.domain.repository.SettingsRepository
import io.github.tavantuan24.asalife.domain.schedule.SCHEDULE_PHRASE_MAX
import io.github.tavantuan24.asalife.domain.schedule.formatMinute
import kotlinx.datetime.toLocalDateTime
import io.github.tavantuan24.asalife.domain.schedule.SCHEDULE_TITLE_MAX
import io.github.tavantuan24.asalife.domain.schedule.ScheduleCategory
import io.github.tavantuan24.asalife.domain.schedule.ScheduleInterval
import io.github.tavantuan24.asalife.domain.schedule.ScheduleWeekday
import io.github.tavantuan24.asalife.domain.schedule.TEMPLATE_END_MINUTE
import io.github.tavantuan24.asalife.domain.schedule.TEMPLATE_START_MINUTE
import io.github.tavantuan24.asalife.domain.schedule.conflictingIds
import io.github.tavantuan24.asalife.domain.schedule.fitsTemplateWindow
import io.github.tavantuan24.asalife.domain.schedule.parseMinute
import io.github.tavantuan24.asalife.domain.schedule.templateBlockReason
import io.github.tavantuan24.asalife.domain.schedule.validateInterval
import io.github.tavantuan24.asalife.domain.time.TimeEnvironment
import io.github.tavantuan24.asalife.platform.ChatIds
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

enum class ScheduleView { Day, Week }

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
    val creating: Boolean = true,
    val baselineTitle: String = title,
    val baselineStart: String = start,
    val baselineEnd: String = end,
    val baselineMask: Int = weekdaysMask,
    val baselineCategory: ScheduleCategory = category,
)

data class SchedulePreview(
    val events: List<ScheduleInterval>,
    val conflicts: Set<String>,
    val note: String?,
    val confirmedAmbiguities: Set<Int> = emptySet(),
    val replacementSnapshot: List<ScheduleInterval> = emptyList(),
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
    val view: ScheduleView = ScheduleView.Day,
    val selectedDay: ScheduleWeekday = ScheduleWeekday.MONDAY,
    val loadError: Boolean = false,
    val saving: Boolean = false,
    val deleting: Boolean = false,
    val interpretationAvailable: Boolean = false,
    val phraseConsentOpen: Boolean = false,
    val replaceConfirmationOpen: Boolean = false,
    val preferenceWarning: Boolean = false,
    /** Minute of day when the screen opened, used to scroll the grid to now. */
    val nowMinute: Int? = null,
)

class ScheduleViewModel(
    private val userId: suspend () -> String,
    private val repository: ScheduleRepository,
    private val interpreter: ScheduleInterpreter,
    private val time: TimeEnvironment,
    private val settings: SettingsRepository? = null,
    private val timeChanges: Flow<Unit> = kotlinx.coroutines.flow.emptyFlow(),
    interpretationAvailable: Boolean = false,
    private val savedStateHandle: SavedStateHandle = SavedStateHandle(),
) : ViewModel() {
    private val viewWrites = Mutex()
    private var observeJob: Job? = null
    private var interpretJob: Job? = null
    private var generation: Int = 0
    private var editorEpoch: Int = 0
    private var capturedPhrase: String? = null
    private val _state = MutableStateFlow(initialState(interpretationAvailable))
    val state: StateFlow<ScheduleUiState> = _state.asStateFlow()

    init {
        startObserving()
        viewModelScope.launch {
            val repository = settings ?: return@launch
            if (savedStateHandle.contains(KEY_VIEW)) return@launch
            val id = currentUser() ?: return@launch
            val raw = try {
                repository.observeScheduleView(id).first()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                _state.update { it.copy(preferenceWarning = true) }
                return@launch
            }
            if (savedStateHandle.contains(KEY_VIEW)) return@launch
            val view = if (rememberedScheduleView(raw) == "Week") ScheduleView.Week else ScheduleView.Day
            _state.update { if (savedStateHandle.contains(KEY_VIEW)) it else it.copy(view = view) }
        }
        viewModelScope.launch {
            timeChanges.collect { refreshTime() }
        }
    }

    // shortcut: Day/Week view left in the VM after the grid replaced it; drop with the stored preference in a settings cleanup.
    fun setView(view: ScheduleView) {
        savedStateHandle[KEY_VIEW] = view.name
        _state.update { it.copy(view = view) }
        val latest = view
        viewModelScope.launch {
            viewWrites.withLock {
                val chosen = savedStateHandle.get<String>(KEY_VIEW)
                if (chosen != latest.name) return@withLock
                val id = currentUser() ?: return@withLock
                try {
                    settings?.setScheduleView(id, latest.name)
                    _state.update { it.copy(preferenceWarning = false) }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Throwable) {
                    _state.update { it.copy(preferenceWarning = true) }
                }
            }
        }
    }

    fun selectDay(day: ScheduleWeekday) {
        savedStateHandle[KEY_FOLLOW] = false
        savedStateHandle[KEY_DAY] = day.name
        _state.update { it.copy(selectedDay = day) }
    }

    fun retry() {
        _state.update { it.copy(loadError = false) }
        startObserving()
    }

    fun refreshTime() {
        if (savedStateHandle.get<Boolean>(KEY_FOLLOW) == false) return
        val day = scheduleDayFor(time.snapshot().localDate)
        savedStateHandle[KEY_DAY] = day.name
        _state.update { it.copy(selectedDay = day) }
    }

    fun beginAdd(day: ScheduleWeekday? = null, startMinute: Int? = null, endMinute: Int? = null) {
        if (editorBusy()) return
        invalidateNetwork()
        val blank = ScheduleEditor(id = ChatIds.new(), creating = true)
        val editor = if (day == null || startMinute == null || endMinute == null) {
            blank
        } else {
            ScheduleEditor(
                id = blank.id,
                weekdaysMask = day.bit,
                start = formatMinute(startMinute),
                end = formatMinute(endMinute),
            )
        }
        persistEditor(editor)
        _state.update {
            it.copy(
                editor = editor,
                sheetOpen = false,
                phraseConsentOpen = false,
                preview = null,
                replaceConfirmationOpen = false,
                message = null,
            )
        }
    }

    fun beginEdit(id: String) {
        if (editorBusy()) return
        val rule = _state.value.rules.firstOrNull { it.id == id } ?: return
        val editor = ScheduleEditor(
            id = rule.id,
            title = rule.title,
            category = rule.category,
            weekdaysMask = rule.weekdaysMask,
            legacyDate = rule.localDate,
            originalStart = rule.startMinute,
            originalEnd = rule.endMinute,
            start = formatMinute(rule.startMinute),
            end = formatMinute(rule.endMinute),
            creating = false,
        )
        persistEditor(editor)
        _state.update { it.copy(editor = editor, message = null) }
    }

    /** Opens the editor, unsaved, on a change Asa offered in chat so the user can adjust it. */
    fun editFromChat(action: ChatScheduleAction) {
        val block = when (action) {
            is ChatScheduleAction.Add -> {
                beginAdd()
                action.block
            }
            is ChatScheduleAction.Update -> {
                beginEdit(action.target.interval.id)
                action.block
            }
            is ChatScheduleAction.Delete -> return beginEdit(action.target.interval.id)
            is ChatScheduleAction.Skip -> return beginEdit(action.target.interval.id)
        }
        val editor = _state.value.editor ?: return
        val opened = if (action is ChatScheduleAction.Add) editor.creating else editor.id == block.id
        if (!opened) return
        edit(
            editor.copy(
                title = block.title,
                category = block.category,
                weekdaysMask = block.weekdaysMask,
                start = formatMinute(block.startMinute),
                end = formatMinute(block.endMinute),
            ),
        )
    }

    fun edit(editor: ScheduleEditor) {
        if (editorBusy()) return
        val next = editor.copy(error = null)
        persistEditor(next)
        _state.update { it.copy(editor = next, message = null) }
    }

    fun dismissEditor() {
        if (editorBusy()) return
        clearEditor()
        _state.update { it.copy(editor = null) }
    }

    fun saveEditor() {
        val editor = _state.value.editor ?: return
        if (editorBusy()) return
        val failure = editorFailure(editor)
        if (failure != null) {
            _state.update { it.copy(editor = editor.copy(error = failure), message = null) }
            return
        }
        val epoch = ++editorEpoch
        val submitted = editor
        _state.update { it.copy(saving = true, editor = editor.copy(error = null), message = null) }
        fun settle(block: (ScheduleUiState) -> ScheduleUiState) {
            if (editorCurrent(epoch, submitted)) {
                _state.update(block)
            } else if (epoch == editorEpoch) {
                _state.update { it.copy(saving = false) }
            }
        }
        viewModelScope.launch {
            val id = currentUser()
            if (id == null) {
                settle { it.copy(saving = false, editor = submitted, message = "save_failed") }
                return@launch
            }
            val interval = try {
                intervalForSave(id, submitted)
            } catch (cancelled: CancellationException) {
                if (epoch == editorEpoch) _state.update { it.copy(saving = false) }
                throw cancelled
            }
            if (interval == null) {
                settle { it.copy(saving = false, editor = submitted.copy(error = "missing")) }
                return@launch
            }
            try {
                when (val result = repository.save(id, interval)) {
                    ScheduleWriteResult.Saved -> {
                        if (editorCurrent(epoch, submitted)) {
                            clearEditor()
                            _state.update { it.copy(saving = false, editor = null, message = null) }
                        } else if (epoch == editorEpoch) {
                            _state.update { it.copy(saving = false) }
                        }
                    }
                    is ScheduleWriteResult.Rejected -> settle {
                        it.copy(saving = false, editor = submitted.copy(error = result.reason))
                    }
                    is ScheduleWriteResult.Failed -> settle {
                        it.copy(saving = false, editor = submitted, message = "save_failed")
                    }
                }
            } catch (cancelled: CancellationException) {
                if (epoch == editorEpoch) _state.update { it.copy(saving = false) }
                throw cancelled
            } catch (_: Throwable) {
                settle { it.copy(saving = false, editor = submitted, message = "save_failed") }
            }
        }
    }

    private fun editorBusy(): Boolean = _state.value.saving || _state.value.deleting

    private fun editorCurrent(epoch: Int, submitted: ScheduleEditor): Boolean {
        if (epoch != editorEpoch) return false
        val current = _state.value.editor ?: return false
        return current.id == submitted.id &&
            current.title == submitted.title &&
            current.start == submitted.start &&
            current.end == submitted.end &&
            current.weekdaysMask == submitted.weekdaysMask &&
            current.category == submitted.category &&
            current.legacyDate == submitted.legacyDate
    }

    fun delete(id: String) {
        if (_state.value.deleting || _state.value.saving) return
        val editor = _state.value.editor
        _state.update { it.copy(deleting = true) }
        viewModelScope.launch {
            val user = currentUser()
            if (user == null) {
                _state.update { it.copy(deleting = false, message = "save_failed") }
                return@launch
            }
            try {
                when (repository.delete(user, id)) {
                    ScheduleWriteResult.Saved -> {
                        if (_state.value.editor == null || _state.value.editor?.id == id) {
                            clearEditor()
                            _state.update { it.copy(deleting = false, editor = null, message = null) }
                        } else {
                            _state.update { it.copy(deleting = false) }
                        }
                    }
                    else -> _state.update {
                        val same = it.editor?.id == editor?.id
                        it.copy(deleting = false, editor = if (same) editor else it.editor, message = "save_failed")
                    }
                }
            } catch (cancelled: CancellationException) {
                _state.update { it.copy(deleting = false) }
                throw cancelled
            } catch (_: Throwable) {
                _state.update { it.copy(deleting = false, editor = editor, message = "save_failed") }
            }
        }
    }

    fun openAi() {
        if (!_state.value.interpretationAvailable) return
        _state.update { it.copy(sheetOpen = true, message = null, asking = false) }
    }

    fun closeAi() {
        invalidateNetwork()
        _state.update { it.copy(sheetOpen = false, phraseConsentOpen = false, asking = false) }
    }

    fun setPhrase(value: String) {
        invalidateNetwork()
        val phrase = value.take(SCHEDULE_PHRASE_MAX)
        savedStateHandle[KEY_PHRASE] = phrase
        _state.update { it.copy(phrase = phrase, message = null, phraseConsentOpen = false, asking = false) }
    }

    fun interpret() {
        if (!_state.value.interpretationAvailable) return
        val phrase = _state.value.phrase.trim()
        if (phrase.isEmpty() || _state.value.asking) return
        capturedPhrase = phrase
        _state.update { it.copy(phraseConsentOpen = true, message = null) }
    }

    fun acceptPhraseConsent() {
        if (!_state.value.interpretationAvailable) {
            _state.update { it.copy(phraseConsentOpen = false, asking = false) }
            return
        }
        val phrase = capturedPhrase
        if (phrase.isNullOrBlank() || phrase != _state.value.phrase.trim()) {
            capturedPhrase = null
            _state.update { it.copy(phraseConsentOpen = false) }
            return
        }
        capturedPhrase = null
        val gen = ++generation
        _state.update { it.copy(phraseConsentOpen = false, asking = true, message = null, preview = null) }
        interpretJob = viewModelScope.launch {
            val outcome = try {
                interpreter.interpret(phrase)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                InterpretOutcome.Failed("offline")
            }
            if (gen != generation) return@launch
            when (outcome) {
                is InterpretOutcome.Failed -> _state.update {
                    it.copy(asking = false, preview = null, sheetOpen = true, phraseConsentOpen = false, message = outcome.reason)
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

    fun declinePhraseConsent() {
        capturedPhrase = null
        invalidateNetwork()
        _state.update { it.copy(phraseConsentOpen = false, asking = false, sheetOpen = true) }
    }

    fun confirmAmbiguity(index: Int) {
        val preview = _state.value.preview ?: return
        _state.update {
            it.copy(preview = preview.copy(confirmedAmbiguities = preview.confirmedAmbiguities + index))
        }
    }

    fun editPreview(index: Int, event: ScheduleInterval) {
        val preview = _state.value.preview ?: return
        val events = preview.events.toMutableList()
        if (index !in events.indices) return
        events[index] = event.copy(ambiguous = false)
        val confirmed = preview.confirmedAmbiguities + index
        _state.update {
            it.copy(
                preview = preview.copy(
                    events = events,
                    conflicts = conflictingIds(it.rules, events),
                    confirmedAmbiguities = confirmed,
                ),
                message = null,
                replaceConfirmationOpen = false,
            )
        }
    }

    fun cancelPreview() {
        invalidateNetwork()
        _state.update { it.copy(preview = null, asking = false, message = null, replaceConfirmationOpen = false) }
    }

    fun requestReplace() {
        val preview = _state.value.preview ?: return
        if (preview.events.firstNotNullOfOrNull(::templateBlockReason) != null) return
        if (!ambiguitiesResolved(preview)) return
        val affected = affectedRules(_state.value.rules, preview.events)
        _state.update {
            it.copy(
                replaceConfirmationOpen = true,
                preview = preview.copy(conflicts = affected.map { rule -> rule.id }.toSet(), replacementSnapshot = affected),
            )
        }
    }

    fun cancelReplace() {
        _state.update { it.copy(replaceConfirmationOpen = false) }
    }

    fun confirmPreview(replaceConflicts: Boolean) {
        val preview = _state.value.preview ?: return
        if (_state.value.saving) return
        val blocked = preview.events.firstNotNullOfOrNull(::templateBlockReason)
        if (blocked != null) {
            _state.update { it.copy(message = blocked) }
            return
        }
        if (!ambiguitiesResolved(preview)) return
        if (replaceConflicts && !_state.value.replaceConfirmationOpen) return
        if (replaceConflicts) {
            val affected = affectedRules(_state.value.rules, preview.events)
            if (affected != preview.replacementSnapshot) {
                _state.update {
                    it.copy(
                        replaceConfirmationOpen = false,
                        preview = preview.copy(conflicts = affected.map { rule -> rule.id }.toSet(), replacementSnapshot = affected),
                    )
                }
                return
            }
        }
        _state.update { it.copy(saving = true) }
        viewModelScope.launch {
            val id = currentUser()
            if (id == null) {
                _state.update { it.copy(saving = false, message = "save_failed") }
                return@launch
            }
            val latest = _state.value
            val latestPreview = latest.preview
            if (latestPreview == null || latestPreview.events != preview.events) {
                _state.update { it.copy(saving = false) }
                return@launch
            }
            val replace = if (replaceConflicts) {
                val affected = affectedRules(latest.rules, latestPreview.events)
                if (!latest.replaceConfirmationOpen || affected != preview.replacementSnapshot) {
                    _state.update {
                        it.copy(
                            saving = false,
                            replaceConfirmationOpen = false,
                            preview = latestPreview.copy(
                                conflicts = affected.map { rule -> rule.id }.toSet(),
                                replacementSnapshot = affected,
                            ),
                        )
                    }
                    return@launch
                }
                affected.map { rule -> rule.id }.toSet()
            } else {
                emptySet()
            }
            try {
                when (val result = repository.confirm(id, latestPreview.events, replace)) {
                    ScheduleWriteResult.Saved -> {
                        savedStateHandle[KEY_PHRASE] = ""
                        _state.update {
                            it.copy(
                                saving = false,
                                preview = null,
                                phrase = "",
                                message = null,
                                sheetOpen = false,
                                replaceConfirmationOpen = false,
                            )
                        }
                    }
                    is ScheduleWriteResult.Rejected -> _state.update { it.copy(saving = false, message = result.reason) }
                    is ScheduleWriteResult.Failed -> _state.update { it.copy(saving = false, message = "save_failed") }
                }
            } catch (cancelled: CancellationException) {
                _state.update { it.copy(saving = false) }
                throw cancelled
            } catch (_: Throwable) {
                _state.update { it.copy(saving = false, message = "save_failed") }
            }
        }
    }

    private fun startObserving() {
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            val id = try {
                userId()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                _state.update { it.copy(loadError = true) }
                return@launch
            }
            try {
                repository.observe(id).collect { rules ->
                    _state.update { applyRules(it, rules) }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                _state.update { it.copy(loadError = true) }
            }
        }
    }

    private fun applyRules(state: ScheduleUiState, rules: List<ScheduleInterval>): ScheduleUiState {
        val preview = state.preview ?: return state.copy(rules = rules, ready = true, loadError = false)
        val affected = affectedRules(rules, preview.events)
        val changed = state.replaceConfirmationOpen && affected != preview.replacementSnapshot
        return state.copy(
            rules = rules,
            ready = true,
            loadError = false,
            replaceConfirmationOpen = state.replaceConfirmationOpen && !changed,
            preview = preview.copy(
                conflicts = affected.map { it.id }.toSet(),
                replacementSnapshot = if (changed) affected else preview.replacementSnapshot,
            ),
        )
    }

    private fun invalidateNetwork() {
        generation += 1
        interpretJob?.cancel()
        interpretJob = null
        capturedPhrase = null
    }

    private fun ambiguitiesResolved(preview: SchedulePreview): Boolean =
        preview.events.withIndex().all { (index, event) ->
            !event.ambiguous || index in preview.confirmedAmbiguities
        }

    private fun affectedRules(rules: List<ScheduleInterval>, events: List<ScheduleInterval>): List<ScheduleInterval> =
        rules.filter { it.id in conflictingIds(rules, events) }.sortedBy { it.id }

    private fun editorFailure(editor: ScheduleEditor): String? {
        val title = editor.title.trim()
        if (title.isEmpty() || title.length > SCHEDULE_TITLE_MAX) return "title"
        val start = parseMinute(editor.start)
        val end = parseMinute(editor.end)
        if (start == null || end == null) return "time"
        val sameTimes = !editor.creating && editor.originalStart == start && editor.originalEnd == end
        if (!sameTimes) {
            if (end <= start && inWindow(start) && inWindow(end)) return "reversed"
            if (!fitsTemplateWindow(start, end)) return "window"
        }
        val legacy = editor.legacyDate?.takeIf { it.isNotBlank() }
        if (legacy == null && ScheduleWeekday.fromMask(editor.weekdaysMask).isEmpty()) return "when"
        return editorInterval(editor)?.let { validateInterval(it) }
    }

    private suspend fun intervalForSave(userId: String, editor: ScheduleEditor): ScheduleInterval? {
        val draft = editorInterval(editor) ?: return null
        if (editor.creating) return draft.copy(exceptionDates = emptySet())
        val persisted = try {
            repository.list(userId).firstOrNull { it.id == editor.id }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Throwable) {
            return null
        } ?: return null
        return persisted.copy(
            title = draft.title,
            category = draft.category,
            weekdaysMask = draft.weekdaysMask,
            startMinute = draft.startMinute,
            endMinute = draft.endMinute,
            localDate = draft.localDate,
            ambiguous = false,
        )
    }

    private fun editorInterval(editor: ScheduleEditor): ScheduleInterval? {
        val start = parseMinute(editor.start) ?: return null
        val end = parseMinute(editor.end) ?: return null
        val legacy = editor.legacyDate?.takeIf { it.isNotBlank() }
        val existing = _state.value.rules.firstOrNull { it.id == editor.id }
        return ScheduleInterval(
            id = editor.id,
            title = editor.title,
            category = editor.category,
            weekdaysMask = if (legacy == null) editor.weekdaysMask else 0,
            startMinute = start,
            endMinute = end,
            localDate = legacy,
            exceptionDates = existing?.exceptionDates ?: emptySet(),
        )
    }

    private fun inWindow(minute: Int): Boolean = minute in TEMPLATE_START_MINUTE..TEMPLATE_END_MINUTE

    private fun initialState(interpretationAvailable: Boolean): ScheduleUiState {
        val follow = savedStateHandle.get<Boolean>(KEY_FOLLOW)
        val savedDay = savedStateHandle.get<String>(KEY_DAY)?.let { runCatching { ScheduleWeekday.valueOf(it) }.getOrNull() }
        val snapshot = time.snapshot()
        val today = scheduleDayFor(snapshot.localDate)
        val clock = snapshot.instant.toLocalDateTime(snapshot.zone)
        val day = if (follow == false && savedDay != null) savedDay else today
        val view = savedStateHandle.get<String>(KEY_VIEW)?.let { runCatching { ScheduleView.valueOf(it) }.getOrNull() } ?: ScheduleView.Day
        if (follow != false) savedStateHandle[KEY_DAY] = day.name
        return ScheduleUiState(
            editor = restoreEditor(),
            phrase = savedStateHandle.get<String>(KEY_PHRASE).orEmpty(),
            view = view,
            selectedDay = day,
            interpretationAvailable = interpretationAvailable,
            nowMinute = clock.hour * 60 + clock.minute,
        )
    }

    private fun persistEditor(editor: ScheduleEditor) {
        savedStateHandle[KEY_EDITOR] = true
        savedStateHandle[KEY_EDITOR_ID] = editor.id
        savedStateHandle[KEY_EDITOR_CREATING] = editor.creating
        savedStateHandle[KEY_EDITOR_TITLE] = editor.title
        savedStateHandle[KEY_EDITOR_CATEGORY] = editor.category.name
        savedStateHandle[KEY_EDITOR_MASK] = editor.weekdaysMask
        savedStateHandle[KEY_EDITOR_LEGACY] = editor.legacyDate.orEmpty()
        savedStateHandle[KEY_EDITOR_ORIGINAL_START] = editor.originalStart ?: -1
        savedStateHandle[KEY_EDITOR_ORIGINAL_END] = editor.originalEnd ?: -1
        savedStateHandle[KEY_EDITOR_START] = editor.start
        savedStateHandle[KEY_EDITOR_END] = editor.end
        savedStateHandle[KEY_EDITOR_BASE_TITLE] = editor.baselineTitle
        savedStateHandle[KEY_EDITOR_BASE_START] = editor.baselineStart
        savedStateHandle[KEY_EDITOR_BASE_END] = editor.baselineEnd
        savedStateHandle[KEY_EDITOR_BASE_MASK] = editor.baselineMask
        savedStateHandle[KEY_EDITOR_BASE_CATEGORY] = editor.baselineCategory.name
    }

    private fun clearEditor() {
        savedStateHandle[KEY_EDITOR] = false
    }

    private fun restoreEditor(): ScheduleEditor? {
        if (savedStateHandle.get<Boolean>(KEY_EDITOR) != true) return null
        val category = savedStateHandle.get<String>(KEY_EDITOR_CATEGORY)?.let { runCatching { ScheduleCategory.valueOf(it) }.getOrNull() }
            ?: ScheduleCategory.WORK
        val baseCategory = savedStateHandle.get<String>(KEY_EDITOR_BASE_CATEGORY)?.let { runCatching { ScheduleCategory.valueOf(it) }.getOrNull() }
            ?: category
        val legacy = savedStateHandle.get<String>(KEY_EDITOR_LEGACY).orEmpty()
        val originalStart = savedStateHandle.get<Int>(KEY_EDITOR_ORIGINAL_START) ?: -1
        val originalEnd = savedStateHandle.get<Int>(KEY_EDITOR_ORIGINAL_END) ?: -1
        return ScheduleEditor(
            id = savedStateHandle.get<String>(KEY_EDITOR_ID).orEmpty(),
            title = savedStateHandle.get<String>(KEY_EDITOR_TITLE).orEmpty(),
            category = category,
            weekdaysMask = savedStateHandle.get<Int>(KEY_EDITOR_MASK) ?: 0,
            legacyDate = legacy.ifBlank { null },
            originalStart = originalStart.takeIf { it >= 0 },
            originalEnd = originalEnd.takeIf { it >= 0 },
            start = savedStateHandle.get<String>(KEY_EDITOR_START) ?: "08:30",
            end = savedStateHandle.get<String>(KEY_EDITOR_END) ?: "12:00",
            creating = savedStateHandle.get<Boolean>(KEY_EDITOR_CREATING) ?: true,
            baselineTitle = savedStateHandle.get<String>(KEY_EDITOR_BASE_TITLE).orEmpty(),
            baselineStart = savedStateHandle.get<String>(KEY_EDITOR_BASE_START).orEmpty(),
            baselineEnd = savedStateHandle.get<String>(KEY_EDITOR_BASE_END).orEmpty(),
            baselineMask = savedStateHandle.get<Int>(KEY_EDITOR_BASE_MASK) ?: 0,
            baselineCategory = baseCategory,
        )
    }

    private suspend fun currentUser(): String? = try {
        userId()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Throwable) {
        null
    }

    private companion object {
        const val KEY_VIEW = "wp4.schedule.view"
        const val KEY_DAY = "wp4.schedule.day"
        const val KEY_FOLLOW = "wp4.schedule.followToday"
        const val KEY_PHRASE = "wp4.schedule.phrase"
        const val KEY_EDITOR = "wp4.schedule.editor"
        const val KEY_EDITOR_ID = "wp4.schedule.editor.id"
        const val KEY_EDITOR_CREATING = "wp4.schedule.editor.creating"
        const val KEY_EDITOR_TITLE = "wp4.schedule.editor.title"
        const val KEY_EDITOR_CATEGORY = "wp4.schedule.editor.category"
        const val KEY_EDITOR_MASK = "wp4.schedule.editor.mask"
        const val KEY_EDITOR_LEGACY = "wp4.schedule.editor.legacy"
        const val KEY_EDITOR_ORIGINAL_START = "wp4.schedule.editor.originalStart"
        const val KEY_EDITOR_ORIGINAL_END = "wp4.schedule.editor.originalEnd"
        const val KEY_EDITOR_START = "wp4.schedule.editor.start"
        const val KEY_EDITOR_END = "wp4.schedule.editor.end"
        const val KEY_EDITOR_BASE_TITLE = "wp4.schedule.editor.baseTitle"
        const val KEY_EDITOR_BASE_START = "wp4.schedule.editor.baseStart"
        const val KEY_EDITOR_BASE_END = "wp4.schedule.editor.baseEnd"
        const val KEY_EDITOR_BASE_MASK = "wp4.schedule.editor.baseMask"
        const val KEY_EDITOR_BASE_CATEGORY = "wp4.schedule.editor.baseCategory"
    }
}
