package io.github.tavantuan24.asalife.feature.onboarding

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.app.components.AsaCard
import io.github.tavantuan24.asalife.app.components.AsaPrimaryButton
import io.github.tavantuan24.asalife.app.components.AsaSecondaryButton
import io.github.tavantuan24.asalife.app.theme.AsaClay
import io.github.tavantuan24.asalife.app.theme.AsaSpacing
import io.github.tavantuan24.asalife.app.theme.clayLip
import io.github.tavantuan24.asalife.art.AsaSpritePreview
import io.github.tavantuan24.asalife.domain.model.Gender
import io.github.tavantuan24.asalife.domain.model.ProfileDraft
import io.github.tavantuan24.asalife.domain.model.ProfileFieldError
import io.github.tavantuan24.asalife.domain.model.ProfileNames
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.back
import io.github.tavantuan24.asalife.resources.onboarding_body
import io.github.tavantuan24.asalife.resources.onboarding_save_error
import io.github.tavantuan24.asalife.resources.profile_card_more
import io.github.tavantuan24.asalife.resources.profile_card_name
import io.github.tavantuan24.asalife.resources.profile_editor_title
import io.github.tavantuan24.asalife.resources.profile_fallback_support
import io.github.tavantuan24.asalife.resources.profile_gender
import io.github.tavantuan24.asalife.resources.profile_gender_female
import io.github.tavantuan24.asalife.resources.profile_gender_male
import io.github.tavantuan24.asalife.resources.profile_gender_other
import io.github.tavantuan24.asalife.resources.profile_gender_private
import io.github.tavantuan24.asalife.resources.profile_optional
import io.github.tavantuan24.asalife.resources.profile_save
import io.github.tavantuan24.asalife.resources.profile_use_fallback_name
import io.github.tavantuan24.asalife.resources.retry
import io.github.tavantuan24.asalife.resources.settings_profile_caption
import io.github.tavantuan24.asalife.resources.wp8_profile_load_failed
import org.jetbrains.compose.resources.stringResource

/** Hồ sơ: who Asa is talking to, in cards, with Lưu pinned above the keyboard. */
@Composable
fun ProfileEditorScreen(
    draft: ProfileDraft,
    errors: Set<ProfileFieldError>,
    onDraftChange: (ProfileDraft) -> Unit,
    onSave: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    showFallbackAffordance: Boolean = false,
    confirmFallbackName: Boolean = false,
    onConfirmFallbackName: (Boolean) -> Unit = {},
    saving: Boolean = false,
    saveFailed: Boolean = false,
    enabled: Boolean = true,
    loadFailed: Boolean = false,
    onRetryLoad: () -> Unit = {},
) {
    val editable = enabled && !saving
    val scheme = MaterialTheme.colorScheme
    Column(modifier.fillMaxSize().background(scheme.background)) {
        ProfileHeader(onBack)
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = AsaSpacing.md, vertical = AsaSpacing.xs),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ProfileIntro(draft.displayName)
            if (loadFailed) {
                Text(
                    stringResource(Res.string.wp8_profile_load_failed),
                    color = scheme.error,
                    modifier = Modifier.testTag("profile_load_error").semantics { liveRegion = LiveRegionMode.Polite },
                )
                AsaSecondaryButton(
                    label = stringResource(Res.string.retry),
                    onClick = onRetryLoad,
                    modifier = Modifier.testTag("profile_load_retry"),
                )
            }
            ProfileCard(stringResource(Res.string.profile_card_name)) {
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
                            .clip(RoundedCornerShape(16.dp))
                            .testTag("profile_confirm_fallback_name")
                            .toggleable(
                                value = confirmFallbackName,
                                enabled = editable,
                                role = Role.Checkbox,
                                onValueChange = onConfirmFallbackName,
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = confirmFallbackName, onCheckedChange = null, enabled = editable)
                        Text(stringResource(Res.string.profile_use_fallback_name), Modifier.padding(start = AsaSpacing.xs))
                    }
                }
            }
            ProfileCard(stringResource(Res.string.profile_gender)) {
                GenderGrid(draft.gender, editable) { onDraftChange(draft.copy(gender = it)) }
            }
            ProfileCard(stringResource(Res.string.profile_card_more), trailing = stringResource(Res.string.profile_optional)) {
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
            }
        }
        Column(
            Modifier
                .fillMaxWidth()
                .background(scheme.background)
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = AsaSpacing.md, vertical = AsaSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(AsaSpacing.xs),
        ) {
            if (saveFailed) {
                Text(
                    text = stringResource(Res.string.onboarding_save_error),
                    color = scheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier
                        .testTag("profile_save_error")
                        .semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            AsaPrimaryButton(
                label = stringResource(Res.string.profile_save),
                onClick = onSave,
                enabled = editable,
                loading = saving,
                modifier = Modifier.fillMaxWidth().testTag("onboarding_save"),
            )
        }
    }
}

@Composable
private fun ProfileHeader(onBack: () -> Unit) {
    val backLabel = stringResource(Res.string.back)
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(AsaSpacing.xxs).testTag("detail_top_bar"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack, modifier = Modifier.size(48.dp).semantics { contentDescription = backLabel }) {
            val color = MaterialTheme.colorScheme.onBackground
            Canvas(Modifier.size(24.dp)) {
                drawLine(color, Offset(size.width * 0.72f, size.height * 0.2f), Offset(size.width * 0.28f, size.height * 0.5f), 4f, StrokeCap.Round)
                drawLine(color, Offset(size.width * 0.28f, size.height * 0.5f), Offset(size.width * 0.72f, size.height * 0.8f), 4f, StrokeCap.Round)
            }
        }
        Text(
            stringResource(Res.string.profile_editor_title),
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.semantics { heading() },
        )
    }
}

/** The same lavender card as Cài đặt's profile row, without the tap: it shows the name being typed. */
@Composable
private fun ProfileIntro(name: String) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(24.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clayLip(AsaClay.lipFor(scheme.primary), shape)
            .clip(shape)
            .background(scheme.primary)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag("profile_intro"),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (LocalDensity.current.fontScale < 1.5f) {
            Box(
                Modifier.size(60.dp).clip(CircleShape).background(scheme.primaryContainer).clearAndSetSemantics { },
                contentAlignment = Alignment.BottomCenter,
            ) {
                AsaSpritePreview(resourceName = "chibi_default_idle_6f_384", modifier = Modifier.size(76.dp).padding(top = 10.dp))
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(stringResource(Res.string.settings_profile_caption), style = MaterialTheme.typography.labelLarge, color = scheme.onPrimary)
            Text(
                name.trim().ifEmpty { ProfileNames.FALLBACK },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = scheme.onPrimary,
            )
            Text(stringResource(Res.string.onboarding_body), style = MaterialTheme.typography.bodyMedium, color = scheme.onPrimary)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfileCard(title: String, trailing: String? = null, content: @Composable ColumnScope.() -> Unit) {
    AsaCard(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(AsaSpacing.sm)) {
            // At large text the note drops under the title instead of squeezing it.
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.semantics { heading() },
                )
                trailing?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            content()
        }
    }
}

@Composable
private fun GenderGrid(selected: Gender?, enabled: Boolean, onSelect: (Gender?) -> Unit) {
    Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Gender.entries.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { gender ->
                    GenderOption(
                        gender = gender,
                        selected = selected == gender,
                        enabled = enabled,
                        onClick = { onSelect(if (selected == gender) null else gender) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun GenderOption(gender: Gender, selected: Boolean, enabled: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(16.dp)
    val border = if (selected) BorderStroke(2.dp, scheme.primary) else BorderStroke(2.dp, scheme.outlineVariant)
    Row(
        modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(if (selected) scheme.primaryContainer else Color.Transparent)
            .border(border, shape)
            .testTag("gender_" + gender.name)
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = AsaSpacing.sm, vertical = AsaSpacing.xs),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val color = if (selected) scheme.onPrimaryContainer else scheme.onSurface
        if (selected) {
            Canvas(Modifier.size(18.dp)) {
                drawLine(color, Offset(size.width * 0.18f, size.height * 0.54f), Offset(size.width * 0.42f, size.height * 0.76f), 5f, StrokeCap.Round)
                drawLine(color, Offset(size.width * 0.42f, size.height * 0.76f), Offset(size.width * 0.84f, size.height * 0.28f), 5f, StrokeCap.Round)
            }
        }
        Text(
            genderLabel(gender),
            color = color,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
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
