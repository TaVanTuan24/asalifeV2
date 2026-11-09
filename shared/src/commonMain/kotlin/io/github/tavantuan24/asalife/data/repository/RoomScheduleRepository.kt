package io.github.tavantuan24.asalife.data.repository

import io.github.tavantuan24.asalife.data.local.AsaLifeDatabase
import io.github.tavantuan24.asalife.data.local.entity.ScheduleRuleEntity
import io.github.tavantuan24.asalife.data.local.inImmediate
import io.github.tavantuan24.asalife.domain.repository.ScheduleRepository
import io.github.tavantuan24.asalife.domain.repository.ScheduleWriteResult
import io.github.tavantuan24.asalife.domain.schedule.ScheduleCategory
import io.github.tavantuan24.asalife.domain.schedule.ScheduleInterval
import io.github.tavantuan24.asalife.domain.schedule.validateDraft
import io.github.tavantuan24.asalife.domain.schedule.validateInterval
import io.github.tavantuan24.asalife.domain.time.TimeEnvironment
import io.github.tavantuan24.asalife.platform.ChatIds
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomScheduleRepository(
    private val database: AsaLifeDatabase,
    private val time: TimeEnvironment,
) : ScheduleRepository {
    override fun observe(userId: String): Flow<List<ScheduleInterval>> =
        database.scheduleDao().observe(userId).map { rows -> rows.map { it.toInterval() } }

    override suspend fun list(userId: String): List<ScheduleInterval> =
        database.scheduleDao().list(userId).map { it.toInterval() }

    override suspend fun save(userId: String, interval: ScheduleInterval): ScheduleWriteResult {
        validateInterval(interval)?.let { return ScheduleWriteResult.Rejected(it) }
        val stored = interval.copy(id = interval.id.ifBlank { ChatIds.new() }, title = interval.title.trim())
        return write {
            val existing = database.scheduleDao().list(userId).any { it.id == stored.id }
            if (existing) {
                database.scheduleDao().update(
                    userId = userId,
                    id = stored.id,
                    title = stored.title,
                    category = stored.category.name,
                    weekdaysMask = stored.weekdaysMask,
                    startMinute = stored.startMinute,
                    endMinute = stored.endMinute,
                    localDate = stored.localDate,
                    exceptionDates = stored.exceptionDates.encode(),
                )
            } else {
                database.scheduleDao().insert(stored.toEntity(userId, time.snapshot().instant.toEpochMilliseconds()))
            }
        }
    }

    override suspend fun delete(userId: String, id: String): ScheduleWriteResult = write {
        database.scheduleDao().delete(userId, id)
    }

    override suspend fun skipDate(userId: String, id: String, date: String): ScheduleWriteResult {
        val current = database.scheduleDao().list(userId).firstOrNull { it.id == id }
            ?: return ScheduleWriteResult.Rejected("missing")
        val interval = current.toInterval().copy(exceptionDates = current.toInterval().exceptionDates + date)
        return save(userId, interval)
    }

    override suspend fun confirm(
        userId: String,
        drafts: List<ScheduleInterval>,
        replaceIds: Set<String>,
    ): ScheduleWriteResult {
        validateDraft(drafts)?.let { return ScheduleWriteResult.Rejected(it) }
        val now = time.snapshot().instant.toEpochMilliseconds()
        return write {
            if (replaceIds.isNotEmpty()) database.scheduleDao().deleteIds(userId, replaceIds.toList())
            drafts.forEachIndexed { index, draft ->
                val id = draft.id.ifBlank { ChatIds.new() + index }
                database.scheduleDao().insert(
                    draft.copy(id = id, title = draft.title.trim()).toEntity(userId, now + index),
                )
            }
        }
    }

    private suspend fun write(block: suspend () -> Unit): ScheduleWriteResult =
        try {
            database.inImmediate { block() }
            ScheduleWriteResult.Saved
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            ScheduleWriteResult.Failed(error::class.simpleName ?: "io")
        }
}

private fun ScheduleRuleEntity.toInterval(): ScheduleInterval = ScheduleInterval(
    id = id,
    title = title,
    category = runCatching { ScheduleCategory.valueOf(category) }.getOrDefault(ScheduleCategory.WORK),
    weekdaysMask = weekdaysMask,
    startMinute = startMinute,
    endMinute = endMinute,
    localDate = localDate,
    exceptionDates = exceptionDates.decode(),
)

private fun ScheduleInterval.toEntity(userId: String, createdAt: Long) = ScheduleRuleEntity(
    id = id,
    userId = userId,
    title = title,
    category = category.name,
    weekdaysMask = weekdaysMask,
    startMinute = startMinute,
    endMinute = endMinute,
    localDate = localDate,
    exceptionDates = exceptionDates.encode(),
    createdAt = createdAt,
)

private fun Set<String>.encode(): String = sorted().joinToString(",")

private fun String.decode(): Set<String> = split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()
