package io.github.tavantuan24.asalife.feature.onboarding

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.domain.model.ProfileFieldError
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.profile_age
import io.github.tavantuan24.asalife.resources.profile_error_age
import io.github.tavantuan24.asalife.resources.profile_error_name
import io.github.tavantuan24.asalife.resources.profile_error_name_blank
import io.github.tavantuan24.asalife.resources.profile_error_occupation
import io.github.tavantuan24.asalife.resources.profile_error_occupation_blank
import io.github.tavantuan24.asalife.resources.profile_error_schedule
import io.github.tavantuan24.asalife.resources.profile_name
import io.github.tavantuan24.asalife.resources.profile_occupation
import io.github.tavantuan24.asalife.resources.profile_schedule
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private val FieldShape = RoundedCornerShape(16.dp)

@Composable
fun ProfileNameField(
    value: String,
    onValueChange: (String) -> Unit,
    errors: Set<ProfileFieldError>,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    placeholder: String? = null,
    imeAction: ImeAction = ImeAction.Default,
    onImeAction: () -> Unit = {},
    focusRequester: FocusRequester? = null,
    extraSupporting: (@Composable () -> Unit)? = null,
) {
    val error = errorText(errors, ProfileFieldError.NAME_TOO_LONG, Res.string.profile_error_name)
        ?: errorText(errors, ProfileFieldError.NAME_BLANK, Res.string.profile_error_name_blank)
    OutlinedTextField(
        value = value,
        enabled = enabled,
        onValueChange = onValueChange,
        label = { Text(stringResource(Res.string.profile_name)) },
        placeholder = placeholder?.let { label -> { Text(label) } },
        modifier = modifier.fillMaxWidth().testTag("profile_name").withFocus(focusRequester),
        singleLine = true,
        shape = FieldShape,
        keyboardOptions = KeyboardOptions(imeAction = imeAction),
        keyboardActions = KeyboardActions(onNext = { onImeAction() }, onDone = { onImeAction() }),
        isError = ProfileFieldError.NAME_TOO_LONG in errors || ProfileFieldError.NAME_BLANK in errors,
        supportingText = error ?: extraSupporting,
    )
}

@Composable
fun ProfileAgeField(
    value: String,
    onValueChange: (String) -> Unit,
    errors: Set<ProfileFieldError>,
    modifier: Modifier = Modifier,
    imeAction: ImeAction = ImeAction.Default,
    onImeAction: () -> Unit = {},
    focusRequester: FocusRequester? = null,
    enabled: Boolean = true,
) {
    OutlinedTextField(
        value = value,
        enabled = enabled,
        onValueChange = { onValueChange(it.filter { char -> char.isDigit() }.take(3)) },
        label = { Text(stringResource(Res.string.profile_age)) },
        modifier = modifier.fillMaxWidth().testTag("profile_age").withFocus(focusRequester),
        singleLine = true,
        shape = FieldShape,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = imeAction),
        keyboardActions = KeyboardActions(onNext = { onImeAction() }, onDone = { onImeAction() }),
        isError = ProfileFieldError.AGE_INVALID in errors,
        supportingText = errorText(errors, ProfileFieldError.AGE_INVALID, Res.string.profile_error_age),
    )
}

@Composable
fun ProfileOccupationField(
    value: String,
    onValueChange: (String) -> Unit,
    errors: Set<ProfileFieldError>,
    modifier: Modifier = Modifier,
    imeAction: ImeAction = ImeAction.Default,
    onImeAction: () -> Unit = {},
    focusRequester: FocusRequester? = null,
    enabled: Boolean = true,
) {
    OutlinedTextField(
        value = value,
        enabled = enabled,
        onValueChange = onValueChange,
        label = { Text(stringResource(Res.string.profile_occupation)) },
        modifier = modifier.fillMaxWidth().testTag("profile_occupation").withFocus(focusRequester),
        singleLine = true,
        shape = FieldShape,
        keyboardOptions = KeyboardOptions(imeAction = imeAction),
        keyboardActions = KeyboardActions(onNext = { onImeAction() }, onDone = { onImeAction() }),
        isError = ProfileFieldError.OCCUPATION_TOO_LONG in errors || ProfileFieldError.OCCUPATION_BLANK in errors,
        supportingText = errorText(errors, ProfileFieldError.OCCUPATION_TOO_LONG, Res.string.profile_error_occupation)
            ?: errorText(errors, ProfileFieldError.OCCUPATION_BLANK, Res.string.profile_error_occupation_blank),
    )
}

@Composable
fun ProfileScheduleField(
    value: String,
    onValueChange: (String) -> Unit,
    errors: Set<ProfileFieldError>,
    modifier: Modifier = Modifier,
    imeAction: ImeAction = ImeAction.Default,
    onImeAction: () -> Unit = {},
    focusRequester: FocusRequester? = null,
    enabled: Boolean = true,
) {
    OutlinedTextField(
        value = value,
        enabled = enabled,
        onValueChange = onValueChange,
        label = { Text(stringResource(Res.string.profile_schedule)) },
        modifier = modifier.fillMaxWidth().testTag("profile_schedule").withFocus(focusRequester),
        singleLine = true,
        shape = FieldShape,
        keyboardOptions = KeyboardOptions(imeAction = imeAction),
        keyboardActions = KeyboardActions(onNext = { onImeAction() }, onDone = { onImeAction() }),
        isError = ProfileFieldError.SCHEDULE_TOO_LONG in errors,
        supportingText = errorText(errors, ProfileFieldError.SCHEDULE_TOO_LONG, Res.string.profile_error_schedule),
    )
}

@Composable
internal fun errorText(
    errors: Set<ProfileFieldError>,
    error: ProfileFieldError,
    resource: StringResource,
): (@Composable () -> Unit)? {
    if (error !in errors) return null
    return { Text(stringResource(resource)) }
}

private fun Modifier.withFocus(focusRequester: FocusRequester?): Modifier =
    if (focusRequester == null) this else focusRequester(focusRequester)
