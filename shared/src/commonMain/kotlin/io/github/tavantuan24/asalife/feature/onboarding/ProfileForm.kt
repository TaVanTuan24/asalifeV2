package io.github.tavantuan24.asalife.feature.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import io.github.tavantuan24.asalife.domain.model.Gender
import io.github.tavantuan24.asalife.domain.model.ProfileDraft
import io.github.tavantuan24.asalife.domain.model.ProfileFieldError
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.onboarding_save
import io.github.tavantuan24.asalife.resources.onboarding_skip
import io.github.tavantuan24.asalife.resources.profile_age
import io.github.tavantuan24.asalife.resources.profile_error_age
import io.github.tavantuan24.asalife.resources.profile_error_name
import io.github.tavantuan24.asalife.resources.profile_error_name_blank
import io.github.tavantuan24.asalife.resources.profile_error_occupation
import io.github.tavantuan24.asalife.resources.profile_error_schedule
import io.github.tavantuan24.asalife.resources.profile_gender
import io.github.tavantuan24.asalife.resources.profile_gender_female
import io.github.tavantuan24.asalife.resources.profile_gender_male
import io.github.tavantuan24.asalife.resources.profile_gender_other
import io.github.tavantuan24.asalife.resources.profile_gender_private
import io.github.tavantuan24.asalife.resources.profile_name
import io.github.tavantuan24.asalife.resources.profile_occupation
import io.github.tavantuan24.asalife.resources.profile_schedule
import org.jetbrains.compose.resources.stringResource

@Composable
fun ProfileForm(
    draft: ProfileDraft,
    errors: Set<ProfileFieldError>,
    onDraftChange: (ProfileDraft) -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
    onSkip: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(Res.string.profile_gender), style = MaterialTheme.typography.titleMedium)
        Gender.entries.forEach { gender ->
            val selected = draft.gender == gender
            val label = genderLabel(gender)
            OutlinedButton(
                onClick = { onDraftChange(draft.copy(gender = gender)) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("gender_${gender.name}"),
            ) {
                Text(if (selected) "✓ $label" else label)
            }
        }
        OutlinedTextField(
            value = draft.displayName,
            onValueChange = { onDraftChange(draft.copy(displayName = it)) },
            label = { Text(stringResource(Res.string.profile_name)) },
            modifier = Modifier.fillMaxWidth().testTag("profile_name"),
            singleLine = true,
            isError = ProfileFieldError.NAME_TOO_LONG in errors || ProfileFieldError.NAME_BLANK in errors,
            supportingText = errorText(errors, ProfileFieldError.NAME_TOO_LONG, Res.string.profile_error_name)
                ?: errorText(errors, ProfileFieldError.NAME_BLANK, Res.string.profile_error_name_blank),
        )
        OutlinedTextField(
            value = draft.ageText,
            onValueChange = { onDraftChange(draft.copy(ageText = it.filter { char -> char.isDigit() }.take(3))) },
            label = { Text(stringResource(Res.string.profile_age)) },
            modifier = Modifier.fillMaxWidth().testTag("profile_age"),
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            isError = ProfileFieldError.AGE_INVALID in errors,
            supportingText = errorText(errors, ProfileFieldError.AGE_INVALID, Res.string.profile_error_age),
        )
        OutlinedTextField(
            value = draft.occupation,
            onValueChange = { onDraftChange(draft.copy(occupation = it)) },
            label = { Text(stringResource(Res.string.profile_occupation)) },
            modifier = Modifier.fillMaxWidth().testTag("profile_occupation"),
            singleLine = true,
            isError = ProfileFieldError.OCCUPATION_TOO_LONG in errors,
            supportingText = errorText(errors, ProfileFieldError.OCCUPATION_TOO_LONG, Res.string.profile_error_occupation),
        )
        OutlinedTextField(
            value = draft.workSchedule,
            onValueChange = { onDraftChange(draft.copy(workSchedule = it)) },
            label = { Text(stringResource(Res.string.profile_schedule)) },
            modifier = Modifier.fillMaxWidth().testTag("profile_schedule"),
            singleLine = true,
            isError = ProfileFieldError.SCHEDULE_TOO_LONG in errors,
            supportingText = errorText(errors, ProfileFieldError.SCHEDULE_TOO_LONG, Res.string.profile_error_schedule),
        )
        Button(
            onClick = onSave,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("onboarding_save"),
        ) {
            Text(stringResource(Res.string.onboarding_save))
        }
        if (onSkip != null) {
            TextButton(
                onClick = onSkip,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("onboarding_skip"),
            ) {
                Text(stringResource(Res.string.onboarding_skip))
            }
        }
    }
}

@Composable
private fun genderLabel(gender: Gender): String = stringResource(
    when (gender) {
        Gender.MALE -> Res.string.profile_gender_male
        Gender.FEMALE -> Res.string.profile_gender_female
        Gender.OTHER -> Res.string.profile_gender_other
        Gender.PREFER_NOT -> Res.string.profile_gender_private
    },
)

@Composable
private fun errorText(
    errors: Set<ProfileFieldError>,
    error: ProfileFieldError,
    resource: org.jetbrains.compose.resources.StringResource,
): (@Composable () -> Unit)? {
    if (error !in errors) return null
    return { Text(stringResource(resource)) }
}
