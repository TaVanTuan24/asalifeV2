package io.github.tavantuan24.asalife.feature.overlay

import io.github.tavantuan24.asalife.feature.home.DialogueKind
import io.github.tavantuan24.asalife.feature.home.DialogueLineId
import io.github.tavantuan24.asalife.feature.home.LocalAsaDialogue

/** A bubble tap greets with local copy only; it never touches the coin ledger. */
class FloatingAsaGreeting(
    private val dialogue: LocalAsaDialogue = LocalAsaDialogue(),
) {
    fun onTap(): DialogueLineId = dialogue.next(DialogueKind.TAP)
}
