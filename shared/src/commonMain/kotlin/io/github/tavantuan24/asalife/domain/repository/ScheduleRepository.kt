package io.github.tavantuan24.asalife.domain.repository

import io.github.tavantuan24.asalife.domain.schedule.ScheduleInterval
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

interface ScheduleRepository {
    fun observe(userId: String): Flow<List<ScheduleInterval>>

    suspend fun list(userId: String): List<ScheduleInterval>

    suspend fun save(userId: String, interval: ScheduleInterval): ScheduleWriteResult

    suspend fun delete(userId: String, id: String): ScheduleWriteResult

    suspend fun skipDate(userId: String, id: String, date: String): ScheduleWriteResult

    suspend fun confirm(
        userId: String,
        drafts: List<ScheduleInterval>,
        replaceIds: Set<String>,
    ): ScheduleWriteResult
}

sealed interface ScheduleWriteResult {
    data object Saved : ScheduleWriteResult

    data class Rejected(val reason: String) : ScheduleWriteResult

    data class Failed(val reason: String) : ScheduleWriteResult
}

class MemoryScheduleRepository : ScheduleRepository {
    private val rows = MutableStateFlow<List<Pair<String, ScheduleInterval>>>(emptyList())
    var writes: Int = 0
        private set
    var failNext: Boolean = false

    override fun observe(userId: String): Flow<List<ScheduleInterval>> =
        rows.map { all -> all.filter { it.first == userId }.map { it.second } }

    override suspend fun list(userId: String): List<ScheduleInterval> =
        rows.value.filter { it.first == userId }.map { it.second }

    override suspend fun save(userId: String, interval: ScheduleInterval): ScheduleWriteResult =
        mutate {
            val next = interval.copy(id = interval.id.ifBlank { "mem-${rows.value.size + 1}" })
            val without = rows.value.filterNot { it.first == userId && it.second.id == next.id }
            rows.value = without + (userId to next)
        }

    override suspend fun delete(userId: String, id: String): ScheduleWriteResult = mutate {
        rows.value = rows.value.filterNot { it.first == userId && it.second.id == id }
    }

    override suspend fun skipDate(userId: String, id: String, date: String): ScheduleWriteResult = mutate {
        rows.value = rows.value.map { row ->
            if (row.first == userId && row.second.id == id) {
                row.first to row.second.copy(exceptionDates = row.second.exceptionDates + date)
            } else {
                row
            }
        }
    }

    override suspend fun confirm(
        userId: String,
        drafts: List<ScheduleInterval>,
        replaceIds: Set<String>,
    ): ScheduleWriteResult = mutate {
        val kept = rows.value.filterNot { it.first == userId && it.second.id in replaceIds }
        val added = drafts.mapIndexed { index, draft ->
            userId to draft.copy(id = draft.id.ifBlank { "draft-$index-${kept.size}" })
        }
        rows.value = kept + added
    }

    private inline fun mutate(block: () -> Unit): ScheduleWriteResult {
        if (failNext) {
            failNext = false
            return ScheduleWriteResult.Failed("io")
        }
        val before = rows.value
        return try {
            block()
            writes += 1
            ScheduleWriteResult.Saved
        } catch (error: IllegalArgumentException) {
            rows.value = before
            ScheduleWriteResult.Rejected(error.message ?: "rejected")
        }
    }
}
