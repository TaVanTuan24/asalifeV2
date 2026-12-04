package io.github.tavantuan24.asalife.feature.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.app.components.AsaPrimaryButton
import io.github.tavantuan24.asalife.app.components.AsaSecondaryButton
import io.github.tavantuan24.asalife.app.components.AsaTextButton
import io.github.tavantuan24.asalife.app.theme.AsaDesign
import io.github.tavantuan24.asalife.domain.chat.ChatAction
import io.github.tavantuan24.asalife.domain.chat.ChatActionCard
import io.github.tavantuan24.asalife.domain.chat.ChatScheduleAction
import io.github.tavantuan24.asalife.domain.chat.chatActionCard
import io.github.tavantuan24.asalife.domain.chat.ChatMemoryKind
import io.github.tavantuan24.asalife.domain.chat.ChatMemoryNote
import io.github.tavantuan24.asalife.feature.chat.ChatActionState
import io.github.tavantuan24.asalife.feature.chat.ChatMemoryNoteUi
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.chat_action_dismiss
import io.github.tavantuan24.asalife.resources.chat_memory_asa_self
import io.github.tavantuan24.asalife.resources.chat_memory_call_user
import io.github.tavantuan24.asalife.resources.chat_memory_changed
import io.github.tavantuan24.asalife.resources.chat_memory_forgot
import io.github.tavantuan24.asalife.resources.chat_memory_full
import io.github.tavantuan24.asalife.resources.chat_memory_saved
import io.github.tavantuan24.asalife.resources.chat_memory_undo
import io.github.tavantuan24.asalife.resources.chat_memory_undone
import io.github.tavantuan24.asalife.resources.chat_action_edit
import io.github.tavantuan24.asalife.resources.chat_action_failed
import io.github.tavantuan24.asalife.resources.chat_action_gone
import io.github.tavantuan24.asalife.resources.chat_action_gone_schedule
import io.github.tavantuan24.asalife.resources.chat_action_limit
import io.github.tavantuan24.asalife.resources.chat_action_needs_exact
import io.github.tavantuan24.asalife.resources.chat_action_save
import io.github.tavantuan24.asalife.resources.chat_action_saved
import io.github.tavantuan24.asalife.resources.chat_action_saving
import org.jetbrains.compose.resources.stringResource
import io.github.tavantuan24.asalife.app.components.BellGlyph
import io.github.tavantuan24.asalife.app.components.CheckGlyph
import io.github.tavantuan24.asalife.app.components.CalendarGlyph

/** Taps on the cards Asa offers with a reply, by message id. */
data class ChatActionCallbacks(
    val onConfirm: (String) -> Unit = {},
    val onDismiss: (String) -> Unit = {},
    val onEdit: (String) -> Unit = {},
    /** Bỏ under "Asa đã ghi nhớ": (message id, memory id). */
    val onUndoMemory: (String, String) -> Unit = { _, _ -> },
)
/** What a reply did to Asa's memory, under the reply; a saved one can be taken back with Bỏ. */
@Composable
internal fun MemoryNotes(
    messageId: String,
    notes: List<ChatMemoryNoteUi>?,
    actions: ChatActionCallbacks,
    modifier: Modifier = Modifier.padding(start = 48.dp).widthIn(max = 300.dp),
) {
    notes?.forEach { ui ->
        val note = ui.note
        val text = when (note) {
            is ChatMemoryNote.Saved -> stringResource(
                Res.string.chat_memory_saved,
                when (note.kind) {
                    ChatMemoryKind.CALL_USER -> stringResource(Res.string.chat_memory_call_user, note.text)
                    ChatMemoryKind.ASA_SELF -> stringResource(Res.string.chat_memory_asa_self, note.text)
                    else -> note.text
                },
            )
            is ChatMemoryNote.Forgot -> stringResource(Res.string.chat_memory_forgot, note.text)
            ChatMemoryNote.Full -> stringResource(Res.string.chat_memory_full)
        }
        Row(
            modifier = modifier.testTag("chat_memory_note"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (note is ChatMemoryNote.Saved) {
                if (ui.undone || ui.changed) {
                    Text(
                        stringResource(if (ui.undone) Res.string.chat_memory_undone else Res.string.chat_memory_changed),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 8.dp).testTag("chat_memory_undone"),
                    )
                } else {
                    TextButton(
                        onClick = { actions.onUndoMemory(messageId, note.memoryId) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("chat_memory_undo"),
                    ) {
                        Text(stringResource(Res.string.chat_memory_undo))
                    }
                }
            }
        }
    }
}
/**
 * What Asa offers to change, written by the app from what will be saved; nothing changes until Lưu.
 * The time is the first thing read; a moved time shows the old one struck through beside it.
 */
@Composable
internal fun ActionCard(
    messageId: String,
    action: ChatAction,
    status: ChatActionState?,
    actions: ChatActionCallbacks,
    modifier: Modifier = Modifier,
) {
    if (status == ChatActionState.DISMISSED) return
    val card = chatActionCard(action)
    val scheme = MaterialTheme.colorScheme
    val tone = if (card.destructive) AsaDesign.colors.error else null
    val accent = tone?.foreground ?: scheme.primary
    Surface(
        modifier = modifier.testTag("chat_action_card"),
        shape = RoundedCornerShape(20.dp),
        color = scheme.surface,
        border = BorderStroke(1.5.dp, if (card.destructive) accent.copy(alpha = 0.4f) else AsaDesign.colors.divider),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                // One stop for TalkBack: the title and the whole change, as one sentence.
                modifier = Modifier.semantics(mergeDescendants = true) {
                    heading()
                    contentDescription = card.title + ". " + card.detail
                },
            ) {
                Box(
                    Modifier.size(44.dp).clip(CircleShape).background(tone?.container ?: scheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    val ink = tone?.onContainer ?: scheme.onPrimaryContainer
                    if (card.kind == ChatActionCard.Kind.SCHEDULE) CalendarGlyph(ink) else BellGlyph(ink)
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        card.title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = accent,
                    )
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        card.previousTime?.let {
                            Text(
                                it,
                                style = MaterialTheme.typography.titleMedium,
                                color = scheme.onSurfaceVariant,
                                textDecoration = TextDecoration.LineThrough,
                                modifier = Modifier.padding(bottom = 3.dp).testTag("chat_action_old_time"),
                            )
                        }
                        Text(
                            card.time,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Black,
                            color = scheme.onSurface,
                            textDecoration = if (card.destructive) TextDecoration.LineThrough else null,
                            modifier = Modifier.testTag("chat_action_time"),
                        )
                    }
                    Text(
                        card.meta,
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            val note = when (status) {
                ChatActionState.SAVING -> Res.string.chat_action_saving
                ChatActionState.SAVED -> Res.string.chat_action_saved
                ChatActionState.NEEDS_EXACT_ALARM -> Res.string.chat_action_needs_exact
                ChatActionState.LIMIT -> Res.string.chat_action_limit
                ChatActionState.GONE -> if (action is ChatScheduleAction) Res.string.chat_action_gone_schedule else Res.string.chat_action_gone
                ChatActionState.FAILED -> Res.string.chat_action_failed
                ChatActionState.DISMISSED, null -> null
            }
            note?.let {
                val saved = status == ChatActionState.SAVED
                val problem = status != ChatActionState.SAVING && !saved
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.semantics(mergeDescendants = true) {}.testTag("chat_action_status"),
                ) {
                    if (saved) CheckGlyph(AsaDesign.colors.success.foreground, Modifier.size(20.dp))
                    Text(
                        stringResource(it),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (saved) FontWeight.ExtraBold else FontWeight.SemiBold,
                        color = when {
                            problem -> scheme.error
                            saved -> AsaDesign.colors.success.foreground
                            else -> scheme.onSurfaceVariant
                        },
                    )
                }
            }
            if (status != ChatActionState.SAVING && status != ChatActionState.SAVED) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    AsaPrimaryButton(
                        label = stringResource(Res.string.chat_action_save),
                        onClick = { actions.onConfirm(messageId) },
                        modifier = Modifier.weight(1f).testTag("chat_action_save"),
                    )
                    AsaSecondaryButton(
                        label = stringResource(Res.string.chat_action_edit),
                        onClick = { actions.onEdit(messageId) },
                        modifier = Modifier.testTag("chat_action_edit"),
                    )
                    AsaTextButton(
                        label = stringResource(Res.string.chat_action_dismiss),
                        onClick = { actions.onDismiss(messageId) },
                        modifier = Modifier.testTag("chat_action_dismiss"),
                    )
                }
            }
        }
    }
}
