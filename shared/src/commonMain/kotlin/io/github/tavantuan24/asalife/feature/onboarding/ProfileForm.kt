package io.github.tavantuan24.asalife.feature.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.domain.model.Gender
import io.github.tavantuan24.asalife.domain.model.ProfileDraft
import io.github.tavantuan24.asalife.domain.model.ProfileFieldError
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.onboarding_save
import io.github.tavantuan24.asalife.resources.onboarding_save_error
import io.github.tavantuan24.asalife.resources.onboarding_skip
import io.github.tavantuan24.asalife.resources.profile_fallback_support
import io.github.tavantuan24.asalife.resources.profile_gender
import io.github.tavantuan24.asalife.resources.profile_gender_female
import io.github.tavantuan24.asalife.resources.profile_gender_male
import io.github.tavantuan24.asalife.resources.profile_gender_other
import io.github.tavantuan24.asalife.resources.profile_gender_private
import io.github.tavantuan24.asalife.resources.profile_use_fallback_name
import org.jetbrains.compose.resources.stringResource

@Composable
fun ProfileForm(
    draft: ProfileDraft,
    errors: Set<ProfileFieldError>,
    onDraftChange: (ProfileDraft) -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
    onSkip: (() -> Unit)? = null,
    showFallbackAffordance: Boolean = false,
    confirmFallbackName: Boolean = false,
    onConfirmFallbackName: (Boolean) -> Unit = {},
    saving: Boolean = false,
    saveFailed: Boolean = false,
    enabled: Boolean = true,
) {
    val editable = enabled && !saving
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(Res.string.profile_gender), style = MaterialTheme.typography.titleMedium)
        Column(Modifier.fillMaxWidth().selectableGroup()) {
            Gender.entries.forEach { gender ->
                val selected = draft.gender == gender
                val label = genderLabel(gender)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("gender_" + gender.name)
                        .selectable(
                            selected = selected,
                            enabled = editable,
                            role = Role.RadioButton,
                            onClick = {
                                onDraftChange(draft.copy(gender = if (selected) null else gender))
                            },
                        )
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(if (selected) "✓ " + label else label)
                }
            }
        }
        ProfileNameField(
            value = draft.displayName,
            onValueChange = { onDraftChange(draft.copy(displayName = it)) },
            errors = errors,
            enabled = editable,
            extraSupporting = if (showFallbackAffordance && errors.none { it == ProfileFieldError.NAME_BLANK || it == ProfileFieldError.NAME_TOO_LONG }) {
                { Text(stringResource(Res.string.profile_fallback_support)) }
            } else {
                null
            },
        )
        if (showFallbackAffordance) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("profile_confirm_fallback_name")
                    .toggleable(
                        value = confirmFallbackName,
                        enabled = editable,
                        role = Role.Checkbox,
                        onValueChange = onConfirmFallbackName,
                    )
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text((if (confirmFallbackName) "✓ " else "") + stringResource(Res.string.profile_use_fallback_name))
            }
        }
        ProfileAgeField(
            value = draft.ageText,
            onValueChange = { onDraftChange(draft.copy(ageText = it)) },
            errors = errors,
            enabled = editable,
        )
        ProfileOccupationField(
            value = draft.occupation,
            onValueChange = { onDraftChange(draft.copy(occupation = it)) },
            errors = errors,
            enabled = editable,
        )
        ProfileScheduleField(
            value = draft.workSchedule,
            onValueChange = { onDraftChange(draft.copy(workSchedule = it)) },
            errors = errors,
            enabled = editable,
        )
        if (saveFailed) {
            Text(
                text = stringResource(Res.string.onboarding_save_error),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier
                    .testTag("profile_save_error")
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        Button(
            onClick = onSave,
            enabled = editable,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("onboarding_save"),
        ) {
            Text(stringResource(Res.string.onboarding_save))
        }
        if (onSkip != null) {
            TextButton(
                onClick = onSkip,
                enabled = editable,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("onboarding_skip"),
            ) {
                Text(stringResource(Res.string.onboarding_skip))
            }
        }
    }
}

@Composable
internal fun genderLabel(gender: Gender): String = stringResource(
    when (gender) {
        Gender.MALE -> Res.string.profile_gender_male
        Gender.FEMALE -> Res.string.profile_gender_female
        Gender.OTHER -> Res.string.profile_gender_other
        Gender.PREFER_NOT -> Res.string.profile_gender_private
    },
)
