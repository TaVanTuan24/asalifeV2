package io.github.tavantuan24.asalife.feature.alarm

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.tavantuan24.asalife.app.AppContainer
import io.github.tavantuan24.asalife.app.components.AsaTextButton
import io.github.tavantuan24.asalife.domain.alarm.asaRingPreview
import io.github.tavantuan24.asalife.domain.model.AlarmDraft
import io.github.tavantuan24.asalife.domain.schedule.ScheduleInterval
import io.github.tavantuan24.asalife.app.components.CloseOnBack
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.wp4_cancel
import io.github.tavantuan24.asalife.resources.wp4_delete_alarm
import io.github.tavantuan24.asalife.resources.alarm_delete_confirm_body
import io.github.tavantuan24.asalife.resources.wp4_discard
import io.github.tavantuan24.asalife.resources.wp4_discard_title
import io.github.tavantuan24.asalife.resources.wp4_keep_editing
import kotlinx.coroutines.CancellationException
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.stringResource

@Composable
fun AlarmsRoute(
    container: AppContainer,
    modifier: Modifier = Modifier,
) {
    val alarms = container.alarmRepository
    val reschedule = container.rescheduleAlarms
    if (alarms == null || reschedule == null) {
        AlarmsScreen(
            state = AlarmsUiState(loading = false, supported = false),
            onAdd = {},
            onToggle = { _, _ -> },
            onEdit = {},
            onOpenExactConsent = {},
            onOpenNotificationSettings = {},
            onOpenFullScreenConsent = {},
            onOpenBatterySettings = {},
            modifier = modifier,
        )
        return
    }
    val viewModel = rememberAlarmsViewModel(container) ?: return
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.onResume()
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val chatEdit by container.chatAlarmEdits.collectAsStateWithLifecycle()
    // Waits for the alarms to load, so an edit from chat finds its alarm.
    LaunchedEffect(chatEdit, state.loading) {
        val edit = chatEdit ?: return@LaunchedEffect
        if (state.loading) return@LaunchedEffect
        container.chatAlarmEdits.value = null
        viewModel.editFromChat(edit)
    }
    // The schedule only feeds the editor's hint; it is read once per visit.
    val rules by produceState(emptyList<ScheduleInterval>(), container) {
        value = try {
            container.scheduleRepository.list(container.profileRepository.initialize().id)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            emptyList()
        }
    }
    val ringPreview = remember(rules) {
        { draft: AlarmDraft ->
            val now = container.timeEnvironment.snapshot()
            val clock = now.instant.toLocalDateTime(now.zone)
            asaRingPreview(draft.hour, draft.minute, draft.weekdays, now.localDate, clock.hour * 60 + clock.minute, rules)
        }
    }
    val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    CloseOnBack(
        enabled = state.page != AlarmPage.LIST && !imeVisible && !state.discardConfirmationOpen && !state.deleteConfirmationOpen,
    ) { viewModel.requestBack() }
    val list = @Composable {
        AlarmsScreen(
            state = state,
            onAdd = viewModel::startCreate,
            onTrial = viewModel::startTrial,
            onToggle = viewModel::toggle,
            onEdit = viewModel::startEdit,
            onOpenExactConsent = viewModel::openExactConsent,
            onOpenNotificationSettings = viewModel::openNotificationSettings,
            onOpenFullScreenConsent = viewModel::openFullScreenConsent,
            onOpenBatterySettings = viewModel::openBatterySettings,
            onRetry = viewModel::retry,
            modifier = modifier,
        )
    }
    val editor = @Composable {
        AlarmEditScreen(
            state = state,
            onChange = viewModel::updateDraft,
            onTimeInput = viewModel::updateTimeInput,
            onSave = viewModel::save,
            onBack = viewModel::requestBack,
            onDelete = viewModel::requestDelete,
            modifier = modifier,
            showChallenge = true,
            ringPreview = ringPreview,
            onOpenNotificationSettings = viewModel::openNotificationSettings,
        )
    }
    when (state.page) {
        // One call site per screen, so the screen under the consent sheet keeps its state (an open section, the draft).
        AlarmPage.LIST, AlarmPage.EDIT, AlarmPage.EXACT_CONSENT -> {
            val underEditor = state.page == AlarmPage.EDIT ||
                (state.page == AlarmPage.EXACT_CONSENT && state.consentOrigin == AlarmConsentOrigin.Editor)
            if (underEditor) editor() else list()
        }
        AlarmPage.FULL_SCREEN_CONSENT -> FullScreenIntentConsentScreen(
            onAllow = viewModel::allowFullScreen,
            onDecline = viewModel::declineFullScreen,
            onBack = viewModel::requestBack,
            modifier = modifier,
        )
    }
    if (state.page == AlarmPage.EXACT_CONSENT) {
        ExactAlarmConsentDialog(
            onAllow = viewModel::allowExact,
            onDecline = viewModel::declineExact,
            onBack = viewModel::requestBack,
            notificationsEnabled = state.permissions.notificationsEnabled,
        )
    }
    if (state.discardConfirmationOpen) {
        AlertDialog(
            onDismissRequest = viewModel::keepEditing,
            title = { Text(stringResource(Res.string.wp4_discard_title)) },
            confirmButton = {
                AsaTextButton(
                    stringResource(Res.string.wp4_keep_editing),
                    viewModel::keepEditing,
                    Modifier.testTag("alarm_keep_editing"),
                )
            },
            dismissButton = {
                AsaTextButton(
                    stringResource(Res.string.wp4_discard),
                    viewModel::discardDraft,
                    Modifier.testTag("alarm_discard"),
                )
            },
        )
    }
    if (state.deleteConfirmationOpen) {
        AlertDialog(
            onDismissRequest = viewModel::cancelDelete,
            title = { Text(stringResource(Res.string.wp4_delete_alarm)) },
            text = { Text(stringResource(Res.string.alarm_delete_confirm_body)) },
            confirmButton = {
                AsaTextButton(
                    stringResource(Res.string.wp4_cancel),
                    viewModel::cancelDelete,
                    Modifier.testTag("cancel_delete_alarm"),
                )
            },
            dismissButton = {
                AsaTextButton(
                    stringResource(Res.string.wp4_delete_alarm),
                    viewModel::confirmDelete,
                    Modifier.testTag("confirm_delete_alarm"),
                )
            },
        )
    }
}

/**
 * The planner's one alarms view model: the list and the status button in the planner header share it,
 * because both ask the same nav entry for the same class. Null when this platform has no alarms.
 */
@Composable
internal fun rememberAlarmsViewModel(container: AppContainer): AlarmsViewModel? {
    val alarms = container.alarmRepository ?: return null
    val reschedule = container.rescheduleAlarms ?: return null
    return viewModel {
        AlarmsViewModel(
            alarms = alarms,
            reschedule = reschedule,
            permissions = container.alarmPermissions,
            time = container.timeEnvironment,
            scheduler = container.alarmScheduler,
            timeChanges = container.timeChanges,
            savedStateHandle = createSavedStateHandle(),
        )
    }
}
