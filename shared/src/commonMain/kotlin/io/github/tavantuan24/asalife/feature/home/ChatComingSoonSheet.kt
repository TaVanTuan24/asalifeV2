package io.github.tavantuan24.asalife.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.clickable
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.chat_close
import io.github.tavantuan24.asalife.resources.chat_coming_soon
import io.github.tavantuan24.asalife.resources.tab_chat
import org.jetbrains.compose.resources.stringResource

/**
 * Local preview of chat. It does not take a [io.github.tavantuan24.asalife.platform.CompanionChatGateway],
 * does not open a network client, and does not write the database.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatComingSoonSheet(onDismiss: () -> Unit) {
    val title = stringResource(Res.string.tab_chat)
    val soon = stringResource(Res.string.chat_coming_soon)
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
            SkeletonBubble(Modifier.fillMaxWidth(0.72f))
            SkeletonBubble(Modifier.fillMaxWidth(0.88f))
            OutlinedTextField(
                value = soon,
                onValueChange = {},
                enabled = false,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("chat_soon_field"),
                shape = RoundedCornerShape(28.dp),
                singleLine = true,
            )
        }
    }
}

@Composable
private fun SkeletonBubble(modifier: Modifier) {
    Box(
        modifier
            .height(36.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
    )
}
