package io.github.tavantuan24.asalife.feature.alarm

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.tavantuan24.asalife.domain.alarm.NextTriggerCalculator
import io.github.tavantuan24.asalife.domain.alarm.WeekdayMask
import io.github.tavantuan24.asalife.domain.alarm.formatClock
import io.github.tavantuan24.asalife.domain.chat.ChatAlarmAction
import io.github.tavantuan24.asalife.domain.alarm.formatNextTrigger
import io.github.tavantuan24.asalife.domain.model.Alarm
import io.github.tavantuan24.asalife.domain.model.AlarmDraft
import io.github.tavantuan24.asalife.domain.model.AsaWakeUp
import io.github.tavantuan24.asalife.domain.model.SaveAlarmResult
import io.github.tavantuan24.asalife.domain.repository.AlarmRepository
import io.github.tavantuan24.asalife.domain.time.TimeEnvironment
import io.github.tavantuan24.asalife.domain.usecase.RescheduleAllAlarmsUseCase
import io.github.tavantuan24.asalife.platform.AlarmPermissionMonitor
import io.github.tavantuan24.asalife.platform.AlarmScheduler
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Instant
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Duration.Companion.minutes

class AlarmsViewModel(
    private val alarms: AlarmRepository,
    private val reschedule: RescheduleAllAlarmsUseCase,
    private val permissions: AlarmPermissionMonitor,
    private val time: TimeEnvironment,
    private val scheduler: AlarmScheduler,
    private val timeChanges: Flow<Unit> = kotlinx.coroutines.flow.emptyFlow(),
    private val savedStateHandle: SavedStateHandle = SavedStateHandle(),
) : ViewModel() {
    private val _state = MutableStateFlow(restore())
    val state: StateFlow<AlarmsUiState> = _state.asStateFlow()
    private var loaded: List<Alarm> = emptyList()
    private var sawRows = false
    private var observeJob: kotlinx.coroutines.Job? = null
    private var writeEpoch = 0

    init {
        startObserving()
        viewModelScope.launch { timeChanges.collect { refreshProjections() } }
    }

    fun refreshPermissions() = onResume()

    fun onResume() {
        val perms = permissions.current()
        val current = _state.value
        if (current.awaitingSystemReturn) {
            val page = when {
                perms.exactGranted && current.consentOrigin == AlarmConsentOrigin.Editor -> AlarmPage.EDIT
                perms.exactGranted -> AlarmPage.LIST
                current.consentOrigin == AlarmConsentOrigin.Editor && current.page == AlarmPage.EXACT_CONSENT -> AlarmPage.EXACT_CONSENT
                else -> AlarmPage.LIST
            }
            _state.value = current.copy(permissions = perms, awaitingSystemReturn = false, page = page)
        } else {
            _state.value = current.copy(permissions = perms)
        }
        refreshProjections()
        persist()
    }

    fun retry() {
        if (!_state.value.supported && _state.value.loadError.not() && loaded.isEmpty() && !sawRows) return
        _state.value = _state.value.copy(loadError = false, loading = true)
        startObserving()
    }

    private fun startObserving() {
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            try {
                alarms.observe().collect { rows ->
                    loaded = rows
                    sawRows = true
                    publish(rows)
                    _state.value = _state.value.copy(loadError = false)
                    reconcile()
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                val unsupported = error is UnsupportedOperationException
                _state.value = _state.value.copy(
                    loading = false,
                    loadError = !unsupported,
                    supported = if (unsupported) false else _state.value.supported,
                )
            }
        }
    }

    @OptIn(ExperimentalUuidApi::class)
    fun startCreate() = openCreate(label = "", hour = 7, minute = 0)

    /**
     * Opens the editor on a one-time alarm about two minutes ahead, so the user
     * can hear the real ring path. Saving goes through the same consent and
     * limit checks as any alarm; nothing is saved until they tap Lưu.
     */
    fun startTrial() {
        val snapshot = time.snapshot()
        val local = (snapshot.instant + TRIAL_LEAD).toLocalDateTime(snapshot.zone)
        openCreate(label = TRIAL_LABEL, hour = local.hour, minute = local.minute)
    }

    private fun openCreate(label: String, hour: Int, minute: Int) {
        if (busy()) return
        if (!_state.value.supported) return
        if (_state.value.atLimit) {
            _state.value = _state.value.copy(message = "limit")
            return
        }
        val id = Uuid.random().toString()
        val draft = AlarmDraft(id = id, label = label, hour = hour, minute = minute, weekdays = 0, enabled = true)
        val input = AlarmTimeInput(hour.toString().padStart(2, '0'), minute.toString().padStart(2, '0'))
        _state.value = _state.value.copy(
            page = AlarmPage.EDIT,
            draft = draft,
            creating = true,
            timeInput = input,
            message = null,
            inexactAcknowledged = false,
            draftNextTrigger = nextText(draft, input),
            baselineHour = input.hourText,
            baselineMinute = input.minuteText,
            baselineLabel = draft.label,
            baselineMask = draft.weekdays,
            baselineChallenge = false,
            baselineAsaWakeUp = draft.asaWakeUp,
            deleteConfirmationOpen = false,
            discardConfirmationOpen = false,
        )
        persist()
    }

    fun startEdit(id: String) {
        if (busy()) return
        val alarm = loaded.firstOrNull { it.id == id } ?: return
        val input = AlarmTimeInput(alarm.hour.toString().padStart(2, '0'), alarm.minute.toString().padStart(2, '0'))
        val draft = AlarmDraft(
            id = alarm.id,
            label = alarm.label,
            hour = alarm.hour,
            minute = alarm.minute,
            weekdays = alarm.weekdays,
            enabled = alarm.enabled,
            dismissChallenge = alarm.dismissChallenge,
            asaWakeUp = alarm.asaWakeUp,
        )
        _state.value = _state.value.copy(
            page = AlarmPage.EDIT,
            draft = draft,
            creating = false,
            timeInput = input,
            message = null,
            inexactAcknowledged = true,
            draftNextTrigger = nextText(draft, input),
            baselineHour = input.hourText,
            baselineMinute = input.minuteText,
            baselineLabel = draft.label,
            baselineMask = draft.weekdays,
            baselineChallenge = draft.dismissChallenge,
            baselineAsaWakeUp = draft.asaWakeUp,
        )
        persist()
    }

    /** Opens the editor, unsaved, on a change Asa offered in chat so the user can adjust it. */
    fun editFromChat(action: ChatAlarmAction) {
        when (action) {
            is ChatAlarmAction.Create -> {
                openCreate(action.label, action.hour, action.minute)
                if (_state.value.page == AlarmPage.EDIT) updateDraft(_state.value.draft.copy(weekdays = action.weekdays))
            }
            is ChatAlarmAction.Update -> {
                startEdit(action.target.alarmId)
                if (_state.value.page != AlarmPage.EDIT || _state.value.draft.id != action.target.alarmId) return
                updateTimeInput(AlarmTimeInput(action.hour.toString().padStart(2, '0'), action.minute.toString().padStart(2, '0')))
                updateDraft(_state.value.draft.copy(label = action.label, weekdays = action.weekdays))
            }
            is ChatAlarmAction.Delete -> startEdit(action.target.alarmId)
        }
    }

    fun updateDraft(draft: AlarmDraft) {
        if (busy()) return
        val current = _state.value
        val next = draft.copy(id = current.draft.id, hour = current.draft.hour, minute = current.draft.minute, enabled = current.draft.enabled)
        _state.value = current.copy(draft = next, draftNextTrigger = nextText(next, current.timeInput), message = null)
        persist()
    }

    fun updateTimeInput(value: AlarmTimeInput) {
        if (busy()) return
        val hour = parseAlarmHour(value.hourText)
        val minute = parseAlarmMinute(value.minuteText)
        val draft = if (hour != null && minute != null) _state.value.draft.copy(hour = hour, minute = minute) else _state.value.draft
        _state.value = _state.value.copy(
            timeInput = value,
            draft = draft,
            draftNextTrigger = if (hour != null && minute != null) nextText(draft, value) else null,
            message = null,
        )
        persist()
    }

    fun requestBack() {
        if (busy()) return
        val current = _state.value
        when (current.page) {
            AlarmPage.EXACT_CONSENT -> _state.value = current.copy(
                page = if (current.consentOrigin == AlarmConsentOrigin.Editor) AlarmPage.EDIT else AlarmPage.LIST,
            )
            AlarmPage.FULL_SCREEN_CONSENT -> _state.value = current.copy(page = AlarmPage.LIST)
            AlarmPage.EDIT -> {
                if (dirty(current)) _state.value = current.copy(discardConfirmationOpen = true)
                else leaveEditor()
            }
            AlarmPage.LIST -> Unit
        }
        persist()
    }

    fun discardDraft() {
        if (busy()) return
        _state.value = _state.value.copy(discardConfirmationOpen = false)
        leaveEditor()
    }

    fun keepEditing() {
        _state.value = _state.value.copy(discardConfirmationOpen = false)
    }

    fun returnFromConsent() = requestBack()

    fun backToList() {
        if (busy()) return
        leaveEditor()
    }

    fun openExactConsent() {
        if (busy()) return
        _state.value = _state.value.copy(page = AlarmPage.EXACT_CONSENT, consentOrigin = AlarmConsentOrigin.List)
        persist()
    }

    fun openFullScreenConsent() {
        if (busy()) return
        _state.value = _state.value.copy(page = AlarmPage.FULL_SCREEN_CONSENT, consentOrigin = AlarmConsentOrigin.List)
        persist()
    }

    fun allowExact() {
        permissions.openExactAlarmSettings()
        _state.value = _state.value.copy(awaitingSystemReturn = true)
        persist()
    }

    fun declineExact() {
        val perms = permissions.current()
        _state.value = if (_state.value.consentOrigin == AlarmConsentOrigin.Editor) {
            _state.value.copy(page = AlarmPage.EDIT, inexactAcknowledged = true, permissions = perms)
        } else {
            _state.value.copy(page = AlarmPage.LIST, permissions = perms)
        }
        persist()
    }

    fun allowFullScreen() {
        permissions.openFullScreenIntentSettings()
        _state.value = _state.value.copy(awaitingSystemReturn = true, consentOrigin = AlarmConsentOrigin.List)
        persist()
    }

    fun declineFullScreen() {
        _state.value = _state.value.copy(page = AlarmPage.LIST, permissions = permissions.current())
        persist()
    }

    fun openNotificationSettings() {
        if (!_state.value.permissions.notificationsEnabled) permissions.requestNotifications()
        permissions.openNotificationSettings()
    }

    fun openBatterySettings() {
        permissions.openBatterySettings()
    }

    fun save() {
        val current = _state.value
        if (!current.supported || current.saving || current.deleting) return
        val hour = parseAlarmHour(current.timeInput.hourText)
        val minute = parseAlarmMinute(current.timeInput.minuteText)
        if (hour == null || minute == null) {
            _state.value = current.copy(message = "invalid_time", draftNextTrigger = null)
            return
        }
        if (current.draft.label.length > 40) {
            _state.value = current.copy(message = "label")
            return
        }
        val draft = current.draft.copy(hour = hour, minute = minute)
        if (draft.enabled && !current.permissions.exactGranted && !current.inexactAcknowledged) {
            _state.value = current.copy(draft = draft, page = AlarmPage.EXACT_CONSENT, consentOrigin = AlarmConsentOrigin.Editor, message = null)
            persist()
            return
        }
        // Saved anyway; the system prompt is the quickest way back to an alarm that can ring.
        if (draft.enabled && !current.permissions.notificationsEnabled) permissions.requestNotifications()
        val epoch = ++writeEpoch
        val submittedInput = current.timeInput
        _state.value = current.copy(saving = true, draft = draft, message = null)
        persist()
        viewModelScope.launch {
            try {
                if (!current.creating) {
                    val existing = draft.id?.let { alarms.find(it) }
                    if (existing == null) {
                        settle(epoch, submittedInput, draft) {
                            it.copy(saving = false, page = AlarmPage.LIST, message = "deleted", creating = true)
                        }
                        return@launch
                    }
                }
                when (val result = alarms.upsert(draft)) {
                    is SaveAlarmResult.Saved -> {
                        val saved = result.alarm
                        if (!owns(epoch, submittedInput, draft)) {
                            if (epoch == writeEpoch) _state.value = _state.value.copy(saving = false)
                            persist()
                            return@launch
                        }
                        _state.value = _state.value.copy(draft = draft.copy(id = saved.id), creating = false)
                        persist()
                        try {
                            reschedule.invoke()
                            settle(epoch, submittedInput, draft) {
                                it.copy(saving = false, page = AlarmPage.LIST, message = null, inexactAcknowledged = false)
                            }
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Throwable) {
                            settle(epoch, submittedInput, draft) {
                                it.copy(
                                    saving = false,
                                    page = AlarmPage.EDIT,
                                    creating = false,
                                    message = "schedule_failed",
                                    draft = draft.copy(id = saved.id),
                                )
                            }
                        }
                    }
                    SaveAlarmResult.LimitReached -> settle(epoch, submittedInput, draft) {
                        it.copy(saving = false, message = "limit", draft = draft)
                    }
                    SaveAlarmResult.Invalid, SaveAlarmResult.MissingProfile -> settle(epoch, submittedInput, draft) {
                        it.copy(saving = false, message = "invalid", draft = draft)
                    }
                }
            } catch (cancelled: CancellationException) {
                if (epoch == writeEpoch) _state.value = _state.value.copy(saving = false)
                throw cancelled
            } catch (_: Throwable) {
                settle(epoch, submittedInput, draft) {
                    it.copy(saving = false, message = "save_failed", draft = draft)
                }
            }
        }
    }

    private fun busy(): Boolean = _state.value.saving || _state.value.deleting

    private fun owns(epoch: Int, input: AlarmTimeInput, draft: AlarmDraft): Boolean {
        if (epoch != writeEpoch) return false
        val state = _state.value
        return state.timeInput.hourText == input.hourText &&
            state.timeInput.minuteText == input.minuteText &&
            state.draft.label == draft.label &&
            state.draft.weekdays == draft.weekdays &&
            state.draft.dismissChallenge == draft.dismissChallenge &&
            state.draft.asaWakeUp == draft.asaWakeUp
    }

    private fun settle(
        epoch: Int,
        input: AlarmTimeInput,
        draft: AlarmDraft,
        block: (AlarmsUiState) -> AlarmsUiState,
    ) {
        if (owns(epoch, input, draft)) {
            _state.value = block(_state.value)
        } else if (epoch == writeEpoch) {
            _state.value = _state.value.copy(saving = false)
        }
        persist()
    }

    fun toggle(id: String, enabled: Boolean) {
        if (!_state.value.supported || id in _state.value.busyAlarmIds) return
        _state.value = _state.value.copy(busyAlarmIds = _state.value.busyAlarmIds + id, message = null)
        viewModelScope.launch {
            try {
                val updated = alarms.setEnabled(id, enabled)
                if (updated == null) {
                    _state.value = _state.value.copy(message = "save_failed")
                    publish(loaded)
                } else {
                    loaded = loaded.map { row -> if (row.id == updated.id) updated else row }
                    if (loaded.none { it.id == updated.id }) loaded = loaded + updated
                    publish(loaded)
                    try {
                        reschedule.invoke()
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Throwable) {
                        _state.value = _state.value.copy(message = "schedule_failed")
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                _state.value = _state.value.copy(message = "save_failed")
                publish(loaded)
            } finally {
                _state.update { it.copy(busyAlarmIds = it.busyAlarmIds - id) }
            }
        }
    }

    fun delete(id: String) = requestDelete()

    fun requestDelete() {
        if (busy()) return
        val current = _state.value
        if (current.creating || current.draft.id == null || loaded.none { it.id == current.draft.id }) return
        _state.value = current.copy(deleteConfirmationOpen = true)
    }

    fun cancelDelete() {
        _state.value = _state.value.copy(deleteConfirmationOpen = false)
    }

    fun confirmDelete() {
        val id = _state.value.draft.id ?: return
        if (busy()) return
        _state.value = _state.value.copy(deleting = true)
        viewModelScope.launch {
            try {
                alarms.delete(id)
                scheduler.cancel(id)
                reschedule.invoke()
                _state.value = _state.value.copy(deleting = false, deleteConfirmationOpen = false, page = AlarmPage.LIST, creating = true, message = null)
            } catch (cancelled: CancellationException) {
                _state.value = _state.value.copy(deleting = false)
                throw cancelled
            } catch (_: Throwable) {
                _state.value = _state.value.copy(deleting = false, message = "save_failed")
            }
        }
    }

    private fun leaveEditor() {
        _state.value = _state.value.copy(page = AlarmPage.LIST, message = null, discardConfirmationOpen = false, deleteConfirmationOpen = false)
        persist()
    }

    private fun dirty(state: AlarmsUiState): Boolean =
        state.timeInput.hourText != state.baselineHour ||
            state.timeInput.minuteText != state.baselineMinute ||
            state.draft.label != state.baselineLabel ||
            state.draft.weekdays != state.baselineMask ||
            state.draft.dismissChallenge != state.baselineChallenge ||
            state.draft.asaWakeUp != state.baselineAsaWakeUp

    private fun reconcile() {
        val state = _state.value
        val id = state.draft.id
        if (sawRows && !state.creating && state.page == AlarmPage.EDIT && id != null && loaded.none { it.id == id }) {
            _state.value = state.copy(page = AlarmPage.LIST, message = "deleted", creating = true)
        }
    }

    private fun refreshProjections() {
        if (loaded.isNotEmpty() || sawRows) publish(loaded) else {
            _state.value = _state.value.copy(draftNextTrigger = nextText(_state.value.draft, _state.value.timeInput))
        }
    }

    private fun publish(rows: List<Alarm>) {
        val snapshot = time.snapshot()
        val permission = permissions.current()
        val nextId = rows.filter { it.enabled }.mapNotNull { alarm ->
            val instant = trigger(alarm.hour, alarm.minute, alarm.weekdays, true, snapshot)
            instant?.let { alarm.id to it }
        }.minWithOrNull(compareBy<Pair<String, Instant>>({ it.second }, { it.first }))?.first
        val current = _state.value
        _state.value = current.copy(
            loading = false,
            atLimit = rows.size >= 10,
            permissions = permission,
            nextAlarmId = nextId,
            draftNextTrigger = nextText(current.draft, current.timeInput),
            alarms = rows.map { alarm ->
                val next = trigger(alarm.hour, alarm.minute, alarm.weekdays, alarm.enabled, snapshot)
                AlarmRowUi(
                    id = alarm.id,
                    label = alarm.label,
                    clock = formatClock(alarm.hour, alarm.minute),
                    repeat = WeekdayMask.shortLabel(alarm.weekdays),
                    enabled = alarm.enabled,
                    nextTrigger = next?.let { formatNextTrigger(it, snapshot.zone) },
                    weekdays = alarm.weekdays,
                )
            },
        )
    }

    private fun nextText(draft: AlarmDraft, input: AlarmTimeInput): String? {
        val hour = parseAlarmHour(input.hourText) ?: return null
        val minute = parseAlarmMinute(input.minuteText) ?: return null
        val snapshot = time.snapshot()
        val next = trigger(hour, minute, draft.weekdays, true, snapshot) ?: return null
        return formatNextTrigger(next, snapshot.zone)
    }

    private fun trigger(hour: Int, minute: Int, weekdays: Int, enabled: Boolean, snapshot: io.github.tavantuan24.asalife.domain.time.TimeSnapshot): Instant? =
        NextTriggerCalculator.nextTrigger(hour, minute, weekdays, enabled, snapshot.instant, snapshot.zone)

    private fun restore(): AlarmsUiState {
        val page = savedStateHandle.get<String>(KEY_PAGE)?.let { runCatching { AlarmPage.valueOf(it) }.getOrNull() } ?: AlarmPage.LIST
        val input = AlarmTimeInput(
            savedStateHandle.get<String>(KEY_HOUR) ?: "07",
            savedStateHandle.get<String>(KEY_MINUTE) ?: "00",
        )
        val hour = parseAlarmHour(input.hourText) ?: 7
        val minute = parseAlarmMinute(input.minuteText) ?: 0
        val draft = AlarmDraft(
            id = savedStateHandle.get<String>(KEY_ID),
            label = savedStateHandle.get<String>(KEY_LABEL) ?: "",
            hour = hour,
            minute = minute,
            weekdays = savedStateHandle.get<Int>(KEY_MASK) ?: 0,
            enabled = savedStateHandle.get<Boolean>(KEY_ENABLED) ?: true,
            dismissChallenge = savedStateHandle.get<Boolean>(KEY_CHALLENGE) ?: false,
            asaWakeUp = AsaWakeUp(
                enabled = savedStateHandle.get<Boolean>(KEY_WAKE_UP) ?: false,
                weatherCity = savedStateHandle.get<String>(KEY_WEATHER_CITY).orEmpty(),
            ),
        )
        val origin = savedStateHandle.get<String>(KEY_ORIGIN)?.let { runCatching { AlarmConsentOrigin.valueOf(it) }.getOrNull() } ?: AlarmConsentOrigin.List
        return AlarmsUiState(
            loading = true,
            page = page,
            draft = draft,
            creating = savedStateHandle.get<Boolean>(KEY_CREATING) ?: true,
            timeInput = input,
            consentOrigin = origin,
            inexactAcknowledged = savedStateHandle.get<Boolean>(KEY_INEXACT) ?: false,
            // Survives process death while the user is in system settings, so onResume still routes the return.
            awaitingSystemReturn = savedStateHandle.get<Boolean>(KEY_AWAITING) ?: false,
            baselineHour = savedStateHandle.get<String>(KEY_BASE_HOUR) ?: input.hourText,
            baselineMinute = savedStateHandle.get<String>(KEY_BASE_MINUTE) ?: input.minuteText,
            baselineLabel = savedStateHandle.get<String>(KEY_BASE_LABEL) ?: draft.label,
            baselineMask = savedStateHandle.get<Int>(KEY_BASE_MASK) ?: draft.weekdays,
            baselineChallenge = savedStateHandle.get<Boolean>(KEY_BASE_CHALLENGE) ?: draft.dismissChallenge,
            baselineAsaWakeUp = AsaWakeUp(
                enabled = savedStateHandle.get<Boolean>(KEY_BASE_WAKE_UP) ?: draft.asaWakeUp.enabled,
                weatherCity = savedStateHandle.get<String>(KEY_BASE_WEATHER_CITY) ?: draft.asaWakeUp.weatherCity,
            ),
            supported = true,
        )
    }

    private fun persist() {
        val state = _state.value
        savedStateHandle[KEY_PAGE] = state.page.name
        savedStateHandle[KEY_ID] = state.draft.id.orEmpty()
        savedStateHandle[KEY_LABEL] = state.draft.label
        savedStateHandle[KEY_HOUR] = state.timeInput.hourText
        savedStateHandle[KEY_MINUTE] = state.timeInput.minuteText
        savedStateHandle[KEY_MASK] = state.draft.weekdays
        savedStateHandle[KEY_ENABLED] = state.draft.enabled
        savedStateHandle[KEY_CREATING] = state.creating
        savedStateHandle[KEY_ORIGIN] = state.consentOrigin.name
        savedStateHandle[KEY_INEXACT] = state.inexactAcknowledged
        savedStateHandle[KEY_AWAITING] = state.awaitingSystemReturn
        savedStateHandle[KEY_BASE_HOUR] = state.baselineHour
        savedStateHandle[KEY_BASE_MINUTE] = state.baselineMinute
        savedStateHandle[KEY_BASE_LABEL] = state.baselineLabel
        savedStateHandle[KEY_BASE_MASK] = state.baselineMask
        savedStateHandle[KEY_CHALLENGE] = state.draft.dismissChallenge
        savedStateHandle[KEY_BASE_CHALLENGE] = state.baselineChallenge
        savedStateHandle[KEY_WAKE_UP] = state.draft.asaWakeUp.enabled
        savedStateHandle[KEY_WEATHER_CITY] = state.draft.asaWakeUp.weatherCity
        savedStateHandle[KEY_BASE_WAKE_UP] = state.baselineAsaWakeUp.enabled
        savedStateHandle[KEY_BASE_WEATHER_CITY] = state.baselineAsaWakeUp.weatherCity
    }

    internal companion object {
        const val TRIAL_LABEL = "Báo thức thử"

        /** Rounded down to the minute, so the ring comes 1 to 2 minutes later. */
        val TRIAL_LEAD = 2.minutes

        private const val KEY_PAGE = "wp4.alarm.page"
        private const val KEY_ID = "wp4.alarm.id"
        private const val KEY_LABEL = "wp4.alarm.label"
        private const val KEY_HOUR = "wp4.alarm.hour"
        private const val KEY_MINUTE = "wp4.alarm.minute"
        private const val KEY_MASK = "wp4.alarm.mask"
        private const val KEY_ENABLED = "wp4.alarm.enabled"
        private const val KEY_CREATING = "wp4.alarm.creating"
        private const val KEY_ORIGIN = "wp4.alarm.origin"
        private const val KEY_INEXACT = "wp4.alarm.inexact"
        private const val KEY_AWAITING = "wp4.alarm.awaitingReturn"
        private const val KEY_BASE_HOUR = "wp4.alarm.baseHour"
        private const val KEY_BASE_MINUTE = "wp4.alarm.baseMinute"
        private const val KEY_BASE_LABEL = "wp4.alarm.baseLabel"
        private const val KEY_BASE_MASK = "wp4.alarm.baseMask"
        private const val KEY_CHALLENGE = "alarm.challenge"
        private const val KEY_BASE_CHALLENGE = "alarm.baseChallenge"
        private const val KEY_WAKE_UP = "alarm.asaWakeUp"
        private const val KEY_WEATHER_CITY = "alarm.weatherCity"
        private const val KEY_BASE_WAKE_UP = "alarm.baseAsaWakeUp"
        private const val KEY_BASE_WEATHER_CITY = "alarm.baseWeatherCity"
    }
}
