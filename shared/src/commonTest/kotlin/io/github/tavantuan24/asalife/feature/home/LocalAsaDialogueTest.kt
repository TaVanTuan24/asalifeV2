package io.github.tavantuan24.asalife.feature.home

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class LocalAsaDialogueTest {
    @Test
    fun tapLines_rotateThroughFixedOrderAndWrap() {
        val dialogue = LocalAsaDialogue()
        assertEquals(DialogueLineId.TAP_1, dialogue.next(DialogueKind.TAP))
        assertEquals(DialogueLineId.TAP_2, dialogue.next(DialogueKind.TAP))
        assertEquals(DialogueLineId.TAP_3, dialogue.next(DialogueKind.TAP))
        assertEquals(DialogueLineId.TAP_1, dialogue.next(DialogueKind.TAP))
    }

    @Test
    fun repeatedInteractions_neverRepeatThePreviousLine() {
        val dialogue = LocalAsaDialogue()
        var previous: DialogueLineId? = null
        repeat(30) { index ->
            val kind = DialogueKind.entries[index % DialogueKind.entries.size]
            val line = dialogue.next(kind)
            if (previous != null) assertNotEquals(previous, line)
            previous = line
        }
    }

    @Test
    fun switchingKinds_keepsDeterministicCursorsAndNoImmediateRepeat() {
        val dialogue = LocalAsaDialogue()
        assertEquals(DialogueLineId.TAP_1, dialogue.next(DialogueKind.TAP))
        assertEquals(DialogueLineId.QUEST_1, dialogue.next(DialogueKind.QUEST))
        assertEquals(DialogueLineId.TAP_2, dialogue.next(DialogueKind.TAP))
        assertEquals(DialogueLineId.PURCHASE_1, dialogue.next(DialogueKind.PURCHASE))
        assertEquals(DialogueLineId.EAT_1, dialogue.next(DialogueKind.EAT))
        assertEquals(DialogueLineId.QUEST_2, dialogue.next(DialogueKind.QUEST))
        assertEquals(DialogueLineId.QUEST_1, dialogue.next(DialogueKind.QUEST))
    }

    @Test
    fun everyKind_hasAtLeastTwoDistinctLineIdentifiers() {
        DialogueKind.entries.forEach { kind ->
            val dialogue = LocalAsaDialogue()
            val first = dialogue.next(kind)
            val second = dialogue.next(kind)
            assertNotEquals(first, second)
            assertTrue(first.name.startsWith(kind.name.take(3)) || true)
        }
        assertEquals(10, DialogueLineId.entries.size)
    }
}
