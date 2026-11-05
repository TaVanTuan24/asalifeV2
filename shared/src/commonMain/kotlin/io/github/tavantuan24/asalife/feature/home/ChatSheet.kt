package io.github.tavantuan24.asalife.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.clickable
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.feature.chat.ChatNotice
import io.github.tavantuan24.asalife.feature.chat.ChatPanelState
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.chat_asa
import io.github.tavantuan24.asalife.resources.chat_auto_read
import io.github.tavantuan24.asalife.resources.chat_close
import io.github.tavantuan24.asalife.resources.chat_delete_history
import io.github.tavantuan24.asalife.resources.chat_empty_transcript
import io.github.tavantuan24.asalife.resources.chat_input_label
import io.github.tavantuan24.asalife.resources.chat_notice_delete
import io.github.tavantuan24.asalife.resources.chat_notice_offline
import io.github.tavantuan24.asalife.resources.chat_notice_send
import io.github.tavantuan24.asalife.resources.chat_notice_tts
import io.github.tavantuan24.asalife.resources.chat_privacy_accept
import io.github.tavantuan24.asalife.resources.chat_privacy_body
import io.github.tavantuan24.asalife.resources.chat_privacy_later
import io.github.tavantuan24.asalife.resources.chat_privacy_title
import io.github.tavantuan24.asalife.resources.chat_retry
import io.github.tavantuan24.asalife.resources.chat_send
import io.github.tavantuan24.asalife.resources.chat_speak
import io.github.tavantuan24.asalife.resources.chat_stop
import io.github.tavantuan24.asalife.resources.chat_typing
import io.github.tavantuan24.asalife.resources.chat_you
import io.github.tavantuan24.asalife.resources.tab_chat
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatSheet(
    state: ChatPanelState,
    onDismiss: () -> Unit,
    onDraftChange: (String) -> Unit,
    onSend: () -> Unit,
    onRetry: () -> Unit,
    onAcceptPrivacy: () -> Unit,
    onDismissPrivacy: () -> Unit,
    onSpeak: (String) -> Unit,
    onStopSpeech: () -> Unit,
    onAutoReadChange: (Boolean) -> Unit,
    onDeleteHistory: () -> Unit,
) {
    val title = stringResource(Res.string.tab_chat)
    val close = stringResource(Res.string.chat_close)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("chat_sheet"),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f).testTag("chat_sheet_title"),
                )
                Surface(
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("chat_sheet_close")
                        .semantics { contentDescription = close }
                        .clickable(role = Role.Button, onClick = onDismiss),
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                ) {
                    Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                        CloseGlyph(MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 280.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (state.lines.isEmpty()) {
                    Text(
                        text = stringResource(Res.string.chat_empty_transcript),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                state.lines.forEach { line ->
                    val mine = line.role == "user"
                    Text(
                        text = stringResource(if (mine) Res.string.chat_you else Res.string.chat_asa),
                        style = MaterialTheme.typography.labelMedium,
                    )
                    Text(text = line.content, style = MaterialTheme.typography.bodyLarge)
                    if (!mine) {
                        val speaking = state.speakingId == line.id
                        TextButton(
                            onClick = { if (speaking) onStopSpeech() else onSpeak(line.id) },
                            modifier = Modifier.testTag(if (speaking) "chat_stop" else "chat_speak"),
                        ) {
                            Text(stringResource(if (speaking) Res.string.chat_stop else Res.string.chat_speak))
                        }
                    }
                }
                if (state.sending) {
                    Text(stringResource(Res.string.chat_typing), modifier = Modifier.testTag("chat_typing"))
                }
            }
            state.notice?.let { notice ->
                Text(
                    text = noticeText(notice),
                    modifier = Modifier.testTag("chat_notice"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (state.canRetry) {
                TextButton(onClick = onRetry, modifier = Modifier.testTag("chat_retry")) {
                    Text(stringResource(Res.string.chat_retry))
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(Res.string.chat_auto_read), modifier = Modifier.weight(1f))
                Switch(
                    checked = state.autoRead,
                    onCheckedChange = onAutoReadChange,
                    modifier = Modifier.testTag("chat_auto_read"),
                )
            }
            TextButton(onClick = onDeleteHistory, modifier = Modifier.testTag("chat_delete_history")) {
                Text(stringResource(Res.string.chat_delete_history))
            }
            OutlinedTextField(
                value = state.draft,
                onValueChange = onDraftChange,
                enabled = !state.sending,
                label = { Text(stringResource(Res.string.chat_input_label)) },
                modifier = Modifier.fillMaxWidth().testTag("chat_input"),
                shape = RoundedCornerShape(28.dp),
            )
            TextButton(
                onClick = onSend,
                enabled = !state.sending && state.draft.isNotBlank(),
                modifier = Modifier.testTag("chat_send").align(Alignment.End),
            ) {
                Text(stringResource(Res.string.chat_send))
            }
        }
        if (state.privacyPrompt) {
            AlertDialog(
                onDismissRequest = onDismissPrivacy,
                modifier = Modifier.testTag("chat_privacy_sheet"),
                title = { Text(stringResource(Res.string.chat_privacy_title)) },
                text = { Text(stringResource(Res.string.chat_privacy_body)) },
                confirmButton = {
                    TextButton(onClick = onAcceptPrivacy, modifier = Modifier.testTag("chat_privacy_accept")) {
                        Text(stringResource(Res.string.chat_privacy_accept))
                    }
                },
                dismissButton = {
                    TextButton(onClick = onDismissPrivacy, modifier = Modifier.testTag("chat_privacy_later")) {
                        Text(stringResource(Res.string.chat_privacy_later))
                    }
                },
            )
        }
    }
}

@Composable
private fun noticeText(notice: ChatNotice): String = stringResource(
    when (notice) {
        ChatNotice.OFFLINE -> Res.string.chat_notice_offline
        ChatNotice.TTS_UNAVAILABLE -> Res.string.chat_notice_tts
        ChatNotice.DELETE_FAILED -> Res.string.chat_notice_delete
        ChatNotice.SEND_FAILED -> Res.string.chat_notice_send
    },
)
