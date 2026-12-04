package io.github.tavantuan24.asalife.domain.chat

import io.github.tavantuan24.asalife.platform.CompanionContext

fun interface ChatContextLoader {
    suspend fun load(): CompanionContext
}

/** Folds old chat lines into the kept summary; true when a new summary was saved. */
fun interface ChatSummaryFolder {
    suspend fun maybeSummarize(): Boolean
}
