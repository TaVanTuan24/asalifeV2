package io.github.tavantuan24.asalife.feature.home

enum class DialogueKind {
    TAP,
    QUEST,
    PURCHASE,
    EAT,
}

enum class DialogueLineId {
    TAP_1,
    TAP_2,
    TAP_3,
    QUEST_1,
    QUEST_2,
    PURCHASE_1,
    PURCHASE_2,
    EAT_1,
    EAT_2,
    EAT_3,
}

class LocalAsaDialogue {
    private val pools: Map<DialogueKind, List<DialogueLineId>> = mapOf(
        DialogueKind.TAP to listOf(DialogueLineId.TAP_1, DialogueLineId.TAP_2, DialogueLineId.TAP_3),
        DialogueKind.QUEST to listOf(DialogueLineId.QUEST_1, DialogueLineId.QUEST_2),
        DialogueKind.PURCHASE to listOf(DialogueLineId.PURCHASE_1, DialogueLineId.PURCHASE_2),
        DialogueKind.EAT to listOf(DialogueLineId.EAT_1, DialogueLineId.EAT_2, DialogueLineId.EAT_3),
    )
    private val cursor: MutableMap<DialogueKind, Int> = DialogueKind.entries.associateWith { 0 }.toMutableMap()
    private var last: DialogueLineId? = null

    fun next(kind: DialogueKind): DialogueLineId {
        val pool = pools.getValue(kind)
        var index = cursor.getValue(kind)
        var line = pool[index]
        if (line == last) {
            index = (index + 1) % pool.size
            line = pool[index]
        }
        cursor[kind] = (index + 1) % pool.size
        last = line
        return line
    }
}
