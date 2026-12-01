package io.github.tavantuan24.asalife.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.tavantuan24.asalife.app.components.AsaCard
import io.github.tavantuan24.asalife.app.components.AsaSecondaryButton
import io.github.tavantuan24.asalife.domain.chat.CHAT_MEMORY_TEXT_MAX
import io.github.tavantuan24.asalife.domain.chat.ChatMemory
import io.github.tavantuan24.asalife.domain.chat.ChatMemoryKind
import io.github.tavantuan24.asalife.domain.repository.ChatMemoryStore
import io.github.tavantuan24.asalife.feature.detail.DetailScreen
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.asa_memory_clear_all
import io.github.tavantuan24.asalife.resources.asa_memory_clear_confirm
import io.github.tavantuan24.asalife.resources.asa_memory_delete
import io.github.tavantuan24.asalife.resources.asa_memory_edit
import io.github.tavantuan24.asalife.resources.asa_memory_empty
import io.github.tavantuan24.asalife.resources.asa_memory_intro
import io.github.tavantuan24.asalife.resources.asa_memory_kind_asa_self
import io.github.tavantuan24.asalife.resources.asa_memory_kind_call_user
import io.github.tavantuan24.asalife.resources.asa_memory_kind_goal
import io.github.tavantuan24.asalife.resources.asa_memory_kind_habit
import io.github.tavantuan24.asalife.resources.asa_memory_kind_like
import io.github.tavantuan24.asalife.resources.asa_memory_kind_other
import io.github.tavantuan24.asalife.resources.asa_memory_kind_people
import io.github.tavantuan24.asalife.resources.asa_memory_summary_heading
import io.github.tavantuan24.asalife.resources.asa_memory_title
import io.github.tavantuan24.asalife.resources.chat_action_save
import io.github.tavantuan24.asalife.resources.wp6_delete_cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

data class AsaMemoryState(
    val loading: Boolean = true,
    val groups: List<Pair<ChatMemoryKind, List<ChatMemory>>> = emptyList(),
    val summary: String? = null,
)

/** The "Asa nhớ gì về bạn" page: every memory, editable and deletable, plus the kept summary. */
class AsaMemoryViewModel(
    private val store: ChatMemoryStore,
    private val clock: () -> Long,
) : ViewModel() {
    private val _state = MutableStateFlow(AsaMemoryState())
    val state: StateFlow<AsaMemoryState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val summary = runCatching { store.summary()?.text }.getOrNull()
            _state.update { it.copy(summary = summary) }
            store.observe().collect { rows ->
                val groups = ChatMemoryKind.entries.mapNotNull { kind ->
                    rows.filter { it.kind == kind }.takeIf { it.isNotEmpty() }?.let { kind to it }
                }
                _state.update { it.copy(loading = false, groups = groups) }
            }
        }
    }

    fun edit(id: String, text: String) {
        viewModelScope.launch { runCatching { store.edit(id, text, clock()) } }
    }

    fun delete(id: String) {
        viewModelScope.launch { runCatching { store.delete(id) } }
    }

    fun clearAll() {
        viewModelScope.launch { runCatching { store.clear() } }
    }
}

@Composable
fun AsaMemoryScreen(
    state: AsaMemoryState,
    onBack: () -> Unit,
    onEdit: (String, String) -> Unit,
    onDelete: (String) -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var editing by remember { mutableStateOf<ChatMemory?>(null) }
    var confirmClear by remember { mutableStateOf(false) }
    val empty = !state.loading && state.groups.isEmpty()
    DetailScreen(
        title = stringResource(Res.string.asa_memory_title),
        body = stringResource(if (empty) Res.string.asa_memory_empty else Res.string.asa_memory_intro),
        onBack = onBack,
        modifier = modifier.testTag("asa_memory_screen"),
        extra = {
            Column(
                Modifier.padding(horizontal = 16.dp).padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                state.groups.forEach { (kind, rows) ->
                    Text(
                        stringResource(kindLabelFor(kind)),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.semantics { heading() },
                    )
                    AsaCard(Modifier.fillMaxWidth()) {
                        rows.forEach { row ->
                            if (editing?.id == row.id) {
                                MemoryEditor(
                                    row,
                                    onSave = { text ->
                                        onEdit(row.id, text)
                                        editing = null
                                    },
                                    onCancel = { editing = null },
                                )
                            } else {
                                MemoryRow(row, onEdit = { editing = row }, onDelete = { onDelete(row.id) })
                            }
                        }
                    }
                }
                if (state.groups.isNotEmpty()) {
                    AsaSecondaryButton(
                        label = stringResource(Res.string.asa_memory_clear_all),
                        onClick = { confirmClear = true },
                        modifier = Modifier.fillMaxWidth().testTag("asa_memory_clear_all"),
                    )
                }
                state.summary?.takeIf { it.isNotBlank() }?.let { summary ->
                    Text(
                        stringResource(Res.string.asa_memory_summary_heading),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        summary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("asa_memory_summary"),
                    )
                }
            }
        },
    )
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            modifier = Modifier.testTag("asa_memory_clear_dialog"),
            text = { Text(stringResource(Res.string.asa_memory_clear_confirm)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmClear = false
                        onClearAll()
                    },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("asa_memory_clear_confirm"),
                ) { Text(stringResource(Res.string.asa_memory_clear_all)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(Res.string.wp6_delete_cancel))
                }
            },
        )
    }
}

@Composable
private fun MemoryRow(row: ChatMemory, onEdit: () -> Unit, onDelete: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().testTag("asa_memory_row")) {
        Text(row.text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        TextButton(onClick = onEdit, modifier = Modifier.heightIn(min = 48.dp).testTag("asa_memory_edit")) {
            Text(stringResource(Res.string.asa_memory_edit))
        }
        TextButton(onClick = onDelete, modifier = Modifier.heightIn(min = 48.dp).testTag("asa_memory_delete")) {
            Text(stringResource(Res.string.asa_memory_delete))
        }
    }
}

/** Edits one memory in place: one line, at most 120 characters, Lưu needs some text. */
@Composable
private fun MemoryEditor(row: ChatMemory, onSave: (String) -> Unit, onCancel: () -> Unit) {
    var text by remember(row.id) { mutableStateOf(row.text) }
    Column(Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it.replace('\n', ' ').take(CHAT_MEMORY_TEXT_MAX) },
            label = { Text(stringResource(kindLabelFor(row.kind))) },
            modifier = Modifier.fillMaxWidth().testTag("asa_memory_edit_field"),
        )
        Row(Modifier.align(Alignment.End)) {
            TextButton(onClick = onCancel, modifier = Modifier.heightIn(min = 48.dp).testTag("asa_memory_edit_cancel")) {
                Text(stringResource(Res.string.wp6_delete_cancel))
            }
            TextButton(
                onClick = { onSave(text) },
                enabled = text.isNotBlank(),
                modifier = Modifier.heightIn(min = 48.dp).testTag("asa_memory_edit_save"),
            ) { Text(stringResource(Res.string.chat_action_save)) }
        }
    }
}

private fun kindLabelFor(kind: ChatMemoryKind) = when (kind) {
    ChatMemoryKind.CALL_USER -> Res.string.asa_memory_kind_call_user
    ChatMemoryKind.ASA_SELF -> Res.string.asa_memory_kind_asa_self
    ChatMemoryKind.HABIT -> Res.string.asa_memory_kind_habit
    ChatMemoryKind.LIKE -> Res.string.asa_memory_kind_like
    ChatMemoryKind.GOAL -> Res.string.asa_memory_kind_goal
    ChatMemoryKind.PEOPLE -> Res.string.asa_memory_kind_people
    ChatMemoryKind.OTHER -> Res.string.asa_memory_kind_other
}
