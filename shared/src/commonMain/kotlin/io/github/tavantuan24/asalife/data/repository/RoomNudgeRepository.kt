package io.github.tavantuan24.asalife.data.repository

import io.github.tavantuan24.asalife.data.local.AsaLifeDatabase
import io.github.tavantuan24.asalife.domain.nudge.NudgeMemory
import io.github.tavantuan24.asalife.domain.repository.NudgeRepository

class RoomNudgeRepository(
    private val database: AsaLifeDatabase,
) : NudgeRepository {
    override suspend fun memory(userId: String): NudgeMemory =
        database.nudgeStateDao().find(userId)?.toMemory() ?: NudgeMemory()

    override suspend fun save(userId: String, memory: NudgeMemory) {
        database.nudgeStateDao().upsert(memory.toEntity(userId))
    }
}
