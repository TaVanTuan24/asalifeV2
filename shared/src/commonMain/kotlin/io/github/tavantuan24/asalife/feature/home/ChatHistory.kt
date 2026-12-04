package io.github.tavantuan24.asalife.feature.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.tavantuan24.asalife.feature.chat.ChatNotice
import io.github.tavantuan24.asalife.feature.chat.ChatPanelState
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.chat_report_failed
import io.github.tavantuan24.asalife.resources.chat_reported
import io.github.tavantuan24.asalife.resources.chat_empty_transcript
import io.github.tavantuan24.asalife.resources.chat_history_close
import io.github.tavantuan24.asalife.resources.chat_history_title
import io.github.tavantuan24.asalife.resources.wp6_delete_local_failed
import io.github.tavantuan24.asalife.resources.wp6_delete_remote_failed
import io.github.tavantuan24.asalife.resources.wp6_send_failed
import io.github.tavantuan24.asalife.resources.wp6_tts_missing
import org.jetbrains.compose.resources.stringResource
import io.github.tavantuan24.asalife.app.components.CloseGlyph

/** Every line, unfaded, with the cards Asa offered. Its own window, so Back closes only this. */
@Composable
internal fun ChatHistory(
    state: ChatPanelState,
    onSpeak: (String) -> Unit,
    onStopSpeech: () -> Unit,
    actions: ChatActionCallbacks,
    onClose: () -> Unit,
) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClose)
                    .clearAndSetSemantics { },
            )
            Surface(
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(0.88f).testTag("chat_history_sheet"),
                shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
                color = MaterialTheme.colorScheme.surface,
            ) {
                Column(Modifier.fillMaxSize()) {
                    val close = stringResource(Res.string.chat_history_close)
                    Row(
                        Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            stringResource(Res.string.chat_history_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.weight(1f).semantics { heading() },
                        )
                        Box(
                            Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .testTag("chat_history_close")
                                .semantics { contentDescription = close }
                                .clickable(role = Role.Button, onClick = onClose),
                            contentAlignment = Alignment.Center,
                        ) {
                            CloseGlyph(MaterialTheme.colorScheme.onSurface)
                        }
                    }
                    if (state.lines.isEmpty()) {
                        Text(
                            stringResource(Res.string.chat_empty_transcript),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(20.dp),
                        )
                    } else {
                        LazyColumn(
                            state = rememberLazyListState(initialFirstVisibleItemIndex = state.lines.lastIndex),
                            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp).testTag("chat_history_list"),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(state.lines, key = { it.id }) { line ->
                                Column(Modifier.padding(vertical = 2.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    MessageRow(
                                        line = line,
                                        speaking = state.speakingId == line.id,
                                        onSpeak = onSpeak,
                                        onStopSpeech = onStopSpeech,
                                    )
                                    line.action?.let {
                                        ActionCard(line.id, it, state.actionStates[line.id], actions, Modifier.padding(start = 48.dp).widthIn(max = 300.dp))
                                    }
                                    MemoryNotes(line.id, state.memoryNotes[line.id], actions)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
@Composable
private fun chatNoticeMessage(notice: ChatNotice): String = stringResource(
    when (notice) {
        ChatNotice.TTS_UNAVAILABLE -> Res.string.wp6_tts_missing
        ChatNotice.DELETE_FAILED -> Res.string.wp6_delete_remote_failed
        ChatNotice.SEND_FAILED -> Res.string.wp6_send_failed
        ChatNotice.LOCAL_DELETE_FAILED -> Res.string.wp6_delete_local_failed
        ChatNotice.REPORTED -> Res.string.chat_reported
        ChatNotice.REPORT_FAILED -> Res.string.chat_report_failed
    },
)
@Composable
internal fun ChatNoticeLine(notice: ChatNotice) {
    Text(
        text = chatNoticeMessage(notice),
        modifier = Modifier.testTag("chat_notice"),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
    )
}
