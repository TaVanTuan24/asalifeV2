package io.github.tavantuan24.asalife.data.repository

import androidx.room.execSQL
import androidx.room.useWriterConnection
import io.github.tavantuan24.asalife.data.local.AsaLifeDatabase
import io.github.tavantuan24.asalife.data.local.FileDatabaseFixture
import io.github.tavantuan24.asalife.data.local.SeedData
import io.github.tavantuan24.asalife.domain.model.CompleteQuestResult
import io.github.tavantuan24.asalife.domain.model.DailyQuest
import io.github.tavantuan24.asalife.domain.time.TimeSnapshot
import kotlinx.coroutines.flow.first
import kotlinx.datetime.LocalDate

suspend fun FileDatabaseFixture.seededDatabase(): Pair<AsaLifeDatabase, String> {
    val database = open()
    val profile = repository(database).initialize()
    return database to profile.id
}

fun FileDatabaseFixture.quests(database: AsaLifeDatabase) = RoomQuestRepository(database, time)

fun FileDatabaseFixture.shop(database: AsaLifeDatabase) = RoomShopRepository(database, time)

fun FileDatabaseFixture.wallet(database: AsaLifeDatabase) = RoomWalletRepository(database)

fun FileDatabaseFixture.companion(database: AsaLifeDatabase) = RoomCompanionRepository(database, time)

suspend fun FileDatabaseFixture.prepare(database: AsaLifeDatabase, userId: String): TimeSnapshot =
    quests(database).prepareDay(userId)

suspend fun FileDatabaseFixture.attempt(
    database: AsaLifeDatabase,
    userId: String,
    questId: String,
    date: LocalDate,
): DailyQuest =
    quests(database).observeDay(userId, date).first().first { it.definition.id == questId }

suspend fun FileDatabaseFixture.claim(
    database: AsaLifeDatabase,
    userId: String,
    questId: String,
): CompleteQuestResult {
    val snapshot = prepare(database, userId)
    val quest = attempt(database, userId, questId, snapshot.localDate)
    return quests(database).complete(userId, questId, snapshot.localDate, quest.attempt.id)
}

suspend fun AsaLifeDatabase.exec(sql: String) {
    useWriterConnection { connection -> connection.execSQL(sql) }
}

suspend fun AsaLifeDatabase.rewardCount(userId: String): Int =
    walletDao().history(userId).count { it.type == "REWARD" }
