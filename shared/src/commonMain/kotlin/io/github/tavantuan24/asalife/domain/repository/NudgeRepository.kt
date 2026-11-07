package io.github.tavantuan24.asalife.domain.repository

import io.github.tavantuan24.asalife.domain.nudge.NudgeMemory

interface NudgeRepository {
    suspend fun memory(userId: String): NudgeMemory

    suspend fun save(userId: String, memory: NudgeMemory)
}
