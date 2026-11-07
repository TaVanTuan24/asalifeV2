package io.github.tavantuan24.asalife.feature.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.domain.model.Gender
import io.github.tavantuan24.asalife.domain.model.ProfileFieldError
import io.github.tavantuan24.asalife.domain.model.ProfileNames
import io.github.tavantuan24.asalife.feature.home.CloseOnBack
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.onboarding_age_heading
import io.github.tavantuan24.asalife.resources.onboarding_age_heading_named
import io.github.tavantuan24.asalife.resources.onboarding_age_hint
import io.github.tavantuan24.asalife.resources.onboarding_back
import io.github.tavantuan24.asalife.resources.onboarding_done
import io.github.tavantuan24.asalife.resources.onboarding_gender_heading
import io.github.tavantuan24.asalife.resources.onboarding_name_heading
import io.github.tavantuan24.asalife.resources.onboarding_name_hint
import io.github.tavantuan24.asalife.resources.onboarding_name_placeholder
import io.github.tavantuan24.asalife.resources.onboarding_next
import io.github.tavantuan24.asalife.resources.onboarding_occupation_heading
import io.github.tavantuan24.asalife.resources.onboarding_occupation_heading_named
import io.github.tavantuan24.asalife.resources.onboarding_occupation_hint
import io.github.tavantuan24.asalife.resources.onboarding_save_error
import io.github.tavantuan24.asalife.resources.onboarding_schedule_heading
import io.github.tavantuan24.asalife.resources.onboarding_schedule_hint
import io.github.tavantuan24.asalife.resources.onboarding_skip
import io.github.tavantuan24.asalife.resources.onboarding_skip_step
import io.github.tavantuan24.asalife.resources.onboarding_step_progress
import io.github.tavantuan24.asalife.resources.onboarding_step_spoken
import org.jetbrains.compose.resources.stringResource

@Composable
fun OnboardingWizardScreen(
    state: WizardUiState,
    onText: (String) -> Unit,
    onGender: (Gender) -> Unit,
    onNext: () -> Unit,
    onSkipStep: () -> Unit,
    onPrevious: () -> Unit,
    onSaveLater: () -> Unit,
    consumesBack: Boolean,
    onSystemBack: () -> WizardBackResult,
    onLeave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val session = state.session
    val reduced = rememberReducedMotion()
    val focusRequester = remember(session?.step) { FocusRequester() }
    val snackbar = remember { SnackbarHostState() }
    val saveError = stringResource(Res.string.onboarding_save_error)
    LaunchedEffect(state.saveFailed, saveError) {
        if (state.saveFailed) snackbar.showSnackbar(saveError)
    }
    CloseOnBack(enabled = consumesBack) {
        when (onSystemBack()) {
            WizardBackResult.LEAVE -> onLeave()
            WizardBackResult.PREVIOUS, WizardBackResult.SAVE_AND_LEAVE, WizardBackResult.CLOSE_APP -> Unit
        }
    }
    Column(
        modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .testTag("onboarding_root"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (session == null) {
            Text(stringResource(Res.string.onboarding_step_progress, "1"))
        } else WizardLoaded(
            session = session,
            state = state,
            reduced = reduced,
            focusRequester = focusRequester,
            saveError = saveError,
            snackbar = snackbar,
            onText = onText,
            onGender = onGender,
            onNext = onNext,
            onSkipStep = onSkipStep,
            onPrevious = onPrevious,
            onSaveLater = onSaveLater,
        )
    }
}

@Composable
private fun WizardLoaded(
    session: WizardSession,
    state: WizardUiState,
    reduced: Boolean,
    focusRequester: FocusRequester,
    saveError: String,
    snackbar: SnackbarHostState,
    onText: (String) -> Unit,
    onGender: (Gender) -> Unit,
    onNext: () -> Unit,
    onSkipStep: () -> Unit,
    onPrevious: () -> Unit,
    onSaveLater: () -> Unit,
) {
    val spoken = stringResource(Res.string.onboarding_step_spoken, session.step.number.toString())
        Text(
            text = stringResource(Res.string.onboarding_step_progress, session.step.number.toString()),
            modifier = Modifier.testTag("onboarding_progress").semantics { contentDescription = spoken },
            style = MaterialTheme.typography.labelLarge,
        )
        LinearProgressIndicator(
            progress = { session.step.number / 5f },
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = spoken },
        )
        AnimatedContent(
            targetState = session.step,
            transitionSpec = {
                val forward = targetState.ordinal >= initialState.ordinal
                val duration = WizardMotion.durationMillis(reduced)
                val sign = WizardMotion.enterSlideSign(forward, reduced)
                val enterOffset: (Int) -> Int = { width -> sign * width }
                val exitOffset: (Int) -> Int = { width -> -sign * width }
                (slideInHorizontally(tween(duration), enterOffset) + fadeIn(tween(duration))) togetherWith
                    (slideOutHorizontally(tween(duration), exitOffset) + fadeOut(tween(duration)))
            },
            label = "wizard_step",
        ) { step ->
            StepPage(
                session = session,
                step = step,
                onText = onText,
                onGender = onGender,
                onIme = onNext,
                focusRequester = if (step == session.step) focusRequester else null,
            )
        }
        LaunchedEffect(session.step) {
            runCatching { focusRequester.requestFocus() }
        }
        if (state.saveFailed) {
            Text(
                text = saveError,
                modifier = Modifier.testTag("onboarding_save_error"),
                color = MaterialTheme.colorScheme.error,
            )
        }
        val last = session.step == WizardStep.SCHEDULE
        Button(
            onClick = onNext,
            enabled = !state.saving,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("onboarding_next"),
        ) {
            Text(stringResource(if (last) Res.string.onboarding_done else Res.string.onboarding_next))
        }
        TextButton(
            onClick = onSkipStep,
            enabled = !state.saving,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("onboarding_skip_step"),
        ) {
            Text(stringResource(Res.string.onboarding_skip_step))
        }
        if (session.step != WizardStep.NAME) {
            TextButton(
                onClick = onPrevious,
                enabled = !state.saving,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("onboarding_back"),
            ) {
                Text(stringResource(Res.string.onboarding_back))
            }
        }
        TextButton(
            onClick = onSaveLater,
            enabled = !state.saving,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("onboarding_skip"),
        ) {
            Text(stringResource(Res.string.onboarding_skip))
        }
        SnackbarHost(hostState = snackbar)
}

@Composable
private fun StepPage(
    session: WizardSession,
    step: WizardStep,
    onText: (String) -> Unit,
    onGender: (Gender) -> Unit,
    onIme: () -> Unit,
    focusRequester: FocusRequester?,
) {
    val live = session.steps.getValue(step)
    val errors = if (step == session.step && session.error != null) setOf(session.error) else emptySet()
    val name = OnboardingWizard.address(session)
    val named = name != ProfileNames.FALLBACK || session.baseline.nameProvided ||
        session.steps.getValue(WizardStep.NAME).commitment == WizardCommitment.ANSWERED
    val heading = when (step) {
        WizardStep.NAME -> stringResource(Res.string.onboarding_name_heading)
        WizardStep.GENDER -> stringResource(Res.string.onboarding_gender_heading)
        WizardStep.AGE -> if (named && name != ProfileNames.FALLBACK) {
            stringResource(Res.string.onboarding_age_heading_named, name)
        } else {
            stringResource(Res.string.onboarding_age_heading)
        }
        WizardStep.OCCUPATION -> if (named && name != ProfileNames.FALLBACK) {
            stringResource(Res.string.onboarding_occupation_heading_named, name)
        } else {
            stringResource(Res.string.onboarding_occupation_heading)
        }
        WizardStep.SCHEDULE -> stringResource(Res.string.onboarding_schedule_heading)
    }
    val hint = when (step) {
        WizardStep.NAME -> stringResource(Res.string.onboarding_name_hint)
        WizardStep.AGE -> stringResource(Res.string.onboarding_age_hint)
        WizardStep.OCCUPATION -> stringResource(Res.string.onboarding_occupation_hint)
        WizardStep.SCHEDULE -> stringResource(Res.string.onboarding_schedule_hint)
        WizardStep.GENDER -> null
    }
    val ime = if (step == WizardStep.SCHEDULE) ImeAction.Done else ImeAction.Next
    Column(
        modifier = Modifier.fillMaxWidth().testTag("onboarding_step_${step.name}"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val headingModifier = if (step == WizardStep.GENDER && focusRequester != null) {
            Modifier.focusRequester(focusRequester).semantics { heading() }
        } else {
            Modifier.semantics { heading() }
        }
        Text(
            text = heading,
            modifier = headingModifier,
            style = MaterialTheme.typography.headlineSmall,
        )
        if (hint != null) {
            Text(text = hint, style = MaterialTheme.typography.bodyLarge)
        }
        when (step) {
            WizardStep.NAME -> ProfileNameField(
                value = live.text,
                onValueChange = onText,
                errors = errors,
                placeholder = stringResource(Res.string.onboarding_name_placeholder),
                imeAction = ime,
                onImeAction = onIme,
                focusRequester = focusRequester,
            )
            WizardStep.GENDER -> GenderChoices(
                selected = live.gender,
                onSelect = onGender,
            )
            WizardStep.AGE -> ProfileAgeField(
                value = live.text,
                onValueChange = onText,
                errors = errors,
                imeAction = ime,
                onImeAction = onIme,
                focusRequester = focusRequester,
            )
            WizardStep.OCCUPATION -> ProfileOccupationField(
                value = live.text,
                onValueChange = onText,
                errors = errors,
                imeAction = ime,
                onImeAction = onIme,
                focusRequester = focusRequester,
            )
            WizardStep.SCHEDULE -> ProfileScheduleField(
                value = live.text,
                onValueChange = onText,
                errors = errors,
                imeAction = ime,
                onImeAction = onIme,
                focusRequester = focusRequester,
            )
        }
    }
}

@Composable
private fun GenderChoices(
    selected: Gender?,
    onSelect: (Gender) -> Unit,
) {
    Column(Modifier.fillMaxWidth().selectableGroup()) {
        Gender.entries.forEach { gender ->
            val isSelected = selected == gender
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("gender_${gender.name}")
                    .selectable(
                        selected = isSelected,
                        onClick = { onSelect(gender) },
                        role = Role.RadioButton,
                    )
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = isSelected, onClick = null)
                Text(genderLabel(gender), modifier = Modifier.padding(start = 8.dp))
            }
        }
    }
}
