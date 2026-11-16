package io.github.tavantuan24.asalife.feature.home

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.asa_line_eat_1
import io.github.tavantuan24.asalife.resources.asa_line_eat_2
import io.github.tavantuan24.asalife.resources.asa_line_eat_3
import io.github.tavantuan24.asalife.resources.asa_line_purchase_1
import io.github.tavantuan24.asalife.resources.asa_line_purchase_2
import io.github.tavantuan24.asalife.resources.asa_line_quest_1
import io.github.tavantuan24.asalife.resources.asa_line_quest_2
import io.github.tavantuan24.asalife.resources.asa_line_tap_1
import io.github.tavantuan24.asalife.resources.asa_line_tap_2
import io.github.tavantuan24.asalife.resources.asa_line_tap_3
import org.jetbrains.compose.resources.stringResource

@Composable
fun dialogueText(line: DialogueLineId): String = stringResource(
    when (line) {
        DialogueLineId.TAP_1 -> Res.string.asa_line_tap_1
        DialogueLineId.TAP_2 -> Res.string.asa_line_tap_2
        DialogueLineId.TAP_3 -> Res.string.asa_line_tap_3
        DialogueLineId.QUEST_1 -> Res.string.asa_line_quest_1
        DialogueLineId.QUEST_2 -> Res.string.asa_line_quest_2
        DialogueLineId.PURCHASE_1 -> Res.string.asa_line_purchase_1
        DialogueLineId.PURCHASE_2 -> Res.string.asa_line_purchase_2
        DialogueLineId.EAT_1 -> Res.string.asa_line_eat_1
        DialogueLineId.EAT_2 -> Res.string.asa_line_eat_2
        DialogueLineId.EAT_3 -> Res.string.asa_line_eat_3
    },
)

@Composable
fun DialogueBubble(line: DialogueLineId, modifier: Modifier = Modifier) {
    val text = dialogueText(line)
    Surface(
        modifier = modifier
            .widthIn(max = 280.dp)
            .testTag("asa_bubble")
            // A finished task is already announced by its result message; announcing Asa's line too reads it twice.
            .semantics { if (!line.isQuestLine) liveRegion = LiveRegionMode.Polite },
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
        )
    }
}

private val DialogueLineId.isQuestLine: Boolean
    get() = this == DialogueLineId.QUEST_1 || this == DialogueLineId.QUEST_2
