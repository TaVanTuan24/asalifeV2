package io.github.tavantuan24.asalife.feature.settings

import io.github.tavantuan24.asalife.domain.chat.chatPlainText
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.app.components.AsaChoiceChip
import io.github.tavantuan24.asalife.app.components.AsaInfoHint
import io.github.tavantuan24.asalife.app.components.AsaMessageTone
import io.github.tavantuan24.asalife.app.components.AsaSecondaryButton
import io.github.tavantuan24.asalife.app.components.AsaStatusMessage
import io.github.tavantuan24.asalife.app.theme.AsaShapes
import io.github.tavantuan24.asalife.app.theme.AsaSpacing
import io.github.tavantuan24.asalife.domain.chat.AsaPersonality
import io.github.tavantuan24.asalife.resources.asa_memory_title
import io.github.tavantuan24.asalife.feature.chat.ChatDeleteOutcome
import io.github.tavantuan24.asalife.feature.chat.ChatPreferencesStatus
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.app.components.AsaTextButton
import io.github.tavantuan24.asalife.feature.chat.ChatNotice
import io.github.tavantuan24.asalife.resources.chat_report
import io.github.tavantuan24.asalife.resources.chat_report_failed
import io.github.tavantuan24.asalife.resources.chat_reported
import io.github.tavantuan24.asalife.resources.settings_report_body
import io.github.tavantuan24.asalife.resources.settings_report_empty
import io.github.tavantuan24.asalife.resources.settings_report_title
import androidx.compose.ui.text.style.TextOverflow
import org.jetbrains.compose.resources.StringResource
import io.github.tavantuan24.asalife.resources.settings_personality_calm
import io.github.tavantuan24.asalife.resources.settings_personality_calm_desc
import io.github.tavantuan24.asalife.resources.settings_personality_cheerful
import io.github.tavantuan24.asalife.resources.settings_personality_cheerful_desc
import io.github.tavantuan24.asalife.resources.settings_personality_coach
import io.github.tavantuan24.asalife.resources.settings_personality_coach_desc
import io.github.tavantuan24.asalife.resources.settings_personality_counter
import io.github.tavantuan24.asalife.resources.settings_personality_custom
import io.github.tavantuan24.asalife.resources.settings_personality_custom_desc
import io.github.tavantuan24.asalife.resources.settings_personality_custom_label
import io.github.tavantuan24.asalife.resources.settings_personality_custom_placeholder
import io.github.tavantuan24.asalife.resources.settings_personality_gentle
import io.github.tavantuan24.asalife.resources.settings_personality_gentle_desc
import io.github.tavantuan24.asalife.resources.settings_personality_heading
import io.github.tavantuan24.asalife.resources.settings_personality_help
import io.github.tavantuan24.asalife.resources.settings_personality_offline
import io.github.tavantuan24.asalife.resources.settings_personality_playful
import io.github.tavantuan24.asalife.resources.settings_personality_playful_desc
import io.github.tavantuan24.asalife.resources.settings_personality_save
import io.github.tavantuan24.asalife.resources.retry
import io.github.tavantuan24.asalife.resources.wp6_chat_mode_body
import io.github.tavantuan24.asalife.resources.wp6_chat_offline_only
import io.github.tavantuan24.asalife.resources.wp6_chat_prefs_load_failed
import io.github.tavantuan24.asalife.resources.wp6_chat_prefs_loading
import io.github.tavantuan24.asalife.resources.wp6_chat_prefs_saving
import io.github.tavantuan24.asalife.resources.wp6_chat_prefs_unsaved
import io.github.tavantuan24.asalife.resources.wp6_consent_scope
import io.github.tavantuan24.asalife.resources.wp6_delete_body
import io.github.tavantuan24.asalife.resources.wp6_delete_body_remote
import io.github.tavantuan24.asalife.resources.wp6_delete_both
import io.github.tavantuan24.asalife.resources.wp6_delete_cancel
import io.github.tavantuan24.asalife.resources.wp6_delete_confirm
import io.github.tavantuan24.asalife.resources.wp6_delete_history
import io.github.tavantuan24.asalife.resources.wp6_delete_local
import io.github.tavantuan24.asalife.resources.wp6_delete_remote_failed
import io.github.tavantuan24.asalife.resources.wp6_delete_local_failed
import io.github.tavantuan24.asalife.resources.wp6_delete_title
import io.github.tavantuan24.asalife.resources.wp6_sent_scope_title
import io.github.tavantuan24.asalife.resources.wp6_share_profile
import io.github.tavantuan24.asalife.resources.wp6_share_profile_body
import org.jetbrains.compose.resources.stringResource
import io.github.tavantuan24.asalife.app.components.ToggleRow

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PersonalitySection(
    personality: AsaPersonality,
    savedCustom: String,
    online: Boolean,
    onPersonalityChange: ((AsaPersonality) -> Unit)?,
    onCustomSave: (String) -> Unit,
) {
    var draft by rememberSaveable { mutableStateOf<String?>(null) }
    val custom = draft ?: savedCustom
    Group(
        Res.string.settings_personality_heading,
        "settings_personality_heading",
        info = stringResource(Res.string.settings_personality_help),
    ) {
        FlowRow(
            Modifier.fillMaxWidth().selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(AsaSpacing.xs),
            verticalArrangement = Arrangement.spacedBy(AsaSpacing.xs),
        ) {
            AsaPersonality.entries.forEach { choice ->
                val label = when (choice) {
                    AsaPersonality.CHEERFUL -> Res.string.settings_personality_cheerful
                    AsaPersonality.GENTLE -> Res.string.settings_personality_gentle
                    AsaPersonality.PLAYFUL -> Res.string.settings_personality_playful
                    AsaPersonality.CALM -> Res.string.settings_personality_calm
                    AsaPersonality.COACH -> Res.string.settings_personality_coach
                    AsaPersonality.CUSTOM -> Res.string.settings_personality_custom
                }
                AsaChoiceChip(
                    label = stringResource(label),
                    selected = personality == choice,
                    onClick = { onPersonalityChange?.invoke(choice) },
                    enabled = onPersonalityChange != null,
                    modifier = Modifier.testTag("settings_personality_${choice.name}"),
                )
            }
        }
        val description = when (personality) {
            AsaPersonality.CHEERFUL -> Res.string.settings_personality_cheerful_desc
            AsaPersonality.GENTLE -> Res.string.settings_personality_gentle_desc
            AsaPersonality.PLAYFUL -> Res.string.settings_personality_playful_desc
            AsaPersonality.CALM -> Res.string.settings_personality_calm_desc
            AsaPersonality.COACH -> Res.string.settings_personality_coach_desc
            AsaPersonality.CUSTOM -> Res.string.settings_personality_custom_desc
        }
        Note(description, Modifier.testTag("settings_personality_desc"))
        if (personality == AsaPersonality.CUSTOM) {
            val maxLength = AsaPersonality.CUSTOM_MAX
            val trimmed = custom.trim()
            OutlinedTextField(
                value = custom,
                onValueChange = { draft = it.take(maxLength) },
                label = { Text(stringResource(Res.string.settings_personality_custom_label)) },
                placeholder = { Text(stringResource(Res.string.settings_personality_custom_placeholder)) },
                supportingText = { Text(stringResource(Res.string.settings_personality_counter, custom.length, maxLength)) },
                modifier = Modifier.fillMaxWidth().testTag("settings_personality_custom"),
                maxLines = 4,
            )
            AsaSecondaryButton(
                label = stringResource(Res.string.settings_personality_save),
                onClick = {
                    draft = trimmed
                    onCustomSave(trimmed)
                },
                enabled = trimmed.isNotEmpty() && trimmed != savedCustom,
                modifier = Modifier.testTag("settings_personality_save").heightIn(min = 48.dp),
            )
        }
        if (!online) Note(Res.string.settings_personality_offline, Modifier.testTag("settings_personality_offline"))
    }
}
@Composable
internal fun Group(
    title: org.jetbrains.compose.resources.StringResource,
    tag: String,
    info: String? = null,
    content: @Composable () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface, AsaShapes.card)
            .padding(AsaSpacing.md),
        verticalArrangement = Arrangement.spacedBy(AsaSpacing.xs),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f, fill = false).semantics { heading() }.testTag(tag),
            )
            if (info != null) AsaInfoHint(info)
        }
        content()
    }
}
@Composable
internal fun Note(text: org.jetbrains.compose.resources.StringResource, modifier: Modifier = Modifier) {
    Text(
        stringResource(text),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    )
}
@Composable
internal fun ChatDataSection(
    chat: SettingsChatState,
    onShareProfile: (Boolean) -> Unit,
    onDelete: () -> Unit,
    onRetryPreferences: () -> Unit,
    onOpenMemory: () -> Unit,
    onReport: (String) -> Unit,
) {
    var confirm by remember { mutableStateOf(false) }
    if (chat.onlineAvailable) {
        when (chat.preferencesStatus) {
            ChatPreferencesStatus.LOADING -> {
                Note(Res.string.wp6_chat_prefs_loading, Modifier.testTag("settings_chat_prefs_loading"))
            }
            ChatPreferencesStatus.LOAD_FAILED -> {
                PreferenceProblem(Res.string.wp6_chat_prefs_load_failed, "settings_chat_prefs_load_failed", onRetryPreferences)
            }
            ChatPreferencesStatus.SAVED, ChatPreferencesStatus.SAVING, ChatPreferencesStatus.UNSAVED -> {
                if (chat.preferencesStatus == ChatPreferencesStatus.SAVING) {
                    AsaStatusMessage(
                        stringResource(Res.string.wp6_chat_prefs_saving),
                        AsaMessageTone.Info,
                        announce = true,
                        modifier = Modifier.testTag("settings_chat_prefs_saving"),
                    )
                }
                // Whether and what gets sent is a privacy disclosure, so these stay visible rather than behind a (!).
                Note(Res.string.wp6_chat_mode_body, Modifier.testTag("settings_chat_online_note"))
                ToggleRow(Res.string.wp6_share_profile, chat.shareProfile, "settings_chat_share_profile", onShareProfile)
                Note(Res.string.wp6_share_profile_body)
                if (chat.preferencesStatus == ChatPreferencesStatus.UNSAVED) {
                    PreferenceProblem(Res.string.wp6_chat_prefs_unsaved, "settings_chat_prefs_unsaved", onRetryPreferences)
                }
                Text(
                    stringResource(Res.string.wp6_sent_scope_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Note(Res.string.wp6_consent_scope, Modifier.testTag("settings_chat_privacy"))
            }
        }
    } else {
        Note(Res.string.wp6_chat_offline_only, Modifier.testTag("settings_chat_privacy"))
    }
    val askDelete: () -> Unit = { confirm = true }
    AsaSecondaryButton(
        label = stringResource(Res.string.asa_memory_title),
        onClick = onOpenMemory,
        modifier = Modifier.fillMaxWidth().testTag("settings_asa_memory"),
    )
    AsaSecondaryButton(
        label = stringResource(Res.string.wp6_delete_history),
        onClick = askDelete,
        modifier = Modifier.fillMaxWidth().testTag("settings_chat_delete_history"),
    )
    chat.deleteOutcome?.let { outcome ->
        val (text, tone) = when (outcome) {
            ChatDeleteOutcome.LOCAL_ONLY -> Res.string.wp6_delete_local to AsaMessageTone.Success
            ChatDeleteOutcome.LOCAL_AND_REMOTE -> Res.string.wp6_delete_both to AsaMessageTone.Success
            ChatDeleteOutcome.REMOTE_FAILED -> Res.string.wp6_delete_remote_failed to AsaMessageTone.Warning
            ChatDeleteOutcome.LOCAL_FAILED -> Res.string.wp6_delete_local_failed to AsaMessageTone.Error
        }
        AsaStatusMessage(stringResource(text), tone, announce = true, modifier = Modifier.testTag("settings_chat_notice"))
        if (outcome == ChatDeleteOutcome.LOCAL_FAILED) {
            TextButton(
                onClick = askDelete,
                modifier = Modifier.heightIn(min = 48.dp).testTag("settings_chat_delete_retry"),
            ) {
                Text(stringResource(Res.string.retry))
            }
        }
    }
    // Reports reach the developer through the chat server (Google Play AI-generated content policy).
    if (chat.onlineAvailable) ReportSection(chat, onReport)
    if (confirm) {
        // Builds without a chat server never sent anything, so only the phone's copy exists.
        val remote = chat.onlineAvailable
        AlertDialog(
            onDismissRequest = { confirm = false },
            modifier = Modifier.testTag("settings_chat_delete_dialog"),
            title = { Text(stringResource(Res.string.wp6_delete_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(Res.string.wp6_delete_body))
                    if (remote) Text(stringResource(Res.string.wp6_delete_body_remote))
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirm = false
                        onDelete()
                    },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("settings_chat_delete_confirm"),
                ) { Text(stringResource(Res.string.wp6_delete_confirm)) }
            },
            dismissButton = {
                TextButton(
                    onClick = { confirm = false },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("settings_chat_delete_cancel"),
                ) { Text(stringResource(Res.string.wp6_delete_cancel)) }
            },
        )
    }
}
/** Asa's latest replies, each with Báo cáo; a reported reply leaves the list and is hidden in chat. */
@Composable
private fun ReportSection(chat: SettingsChatState, onReport: (String) -> Unit) {
    Text(
        stringResource(Res.string.settings_report_title),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(top = 8.dp).semantics { heading() }.testTag("settings_report_heading"),
    )
    Note(Res.string.settings_report_body)
    chat.reportNotice?.let { notice ->
        val ok = notice == ChatNotice.REPORTED
        AsaStatusMessage(
            stringResource(if (ok) Res.string.chat_reported else Res.string.chat_report_failed),
            if (ok) AsaMessageTone.Success else AsaMessageTone.Error,
            announce = true,
            modifier = Modifier.testTag("settings_report_notice"),
        )
    }
    if (chat.reportable.isEmpty()) {
        Note(Res.string.settings_report_empty, Modifier.testTag("settings_report_empty"))
        return
    }
    chat.reportable.forEach { line ->
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().testTag("settings_report_row"),
        ) {
            Text(
                chatPlainText(line.content),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            AsaTextButton(
                label = stringResource(Res.string.chat_report),
                onClick = { onReport(line.id) },
                modifier = Modifier.testTag("settings_report"),
            )
        }
    }
}
@Composable
private fun PreferenceProblem(
    message: org.jetbrains.compose.resources.StringResource,
    tag: String,
    onRetry: () -> Unit,
) {
    AsaStatusMessage(
        stringResource(message),
        AsaMessageTone.Error,
        announce = true,
        modifier = Modifier.testTag(tag),
    )
    TextButton(
        onClick = onRetry,
        modifier = Modifier.heightIn(min = 48.dp).testTag("settings_chat_prefs_retry"),
    ) {
        Text(stringResource(Res.string.retry))
    }
}
