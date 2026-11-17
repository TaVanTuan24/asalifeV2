package io.github.tavantuan24.asalife.asahome.economy

import io.github.tavantuan24.asalife.asahome.catalog.AsaHomeCatalog
import io.github.tavantuan24.asalife.asahome.catalog.HomeCatalog
import io.github.tavantuan24.asalife.asahome.data.FurnitureRepository
import io.github.tavantuan24.asalife.asahome.data.HomeProjectStatus
import io.github.tavantuan24.asalife.asahome.data.HomeRepository
import io.github.tavantuan24.asalife.data.local.AsaLifeDatabase
import io.github.tavantuan24.asalife.data.local.entity.WalletTransactionEntity
import io.github.tavantuan24.asalife.domain.time.TimeEnvironment
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.minus
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Daily gift, light daily tasks, one-time achievements and a derived affection score.
 *
 * Persistence is the existing wallet ledger only (unique [WalletTransactionEntity.idempotencyKey]);
 * no `asahome_state` migration. Grants use type `GRANT` + source [SOURCE] so they do not inflate
 * quest [io.github.tavantuan24.asalife.asahome.projects.ProgressionCalculator.lifetimeEarned]
 * (that sums `REWARD` rows only) and so I7 purchase integrity ignores them.
 */
@OptIn(ExperimentalUuidApi::class)
class AsaHomeDailyRewards(
    private val database: AsaLifeDatabase,
    private val time: TimeEnvironment,
    private val home: HomeRepository,
    private val furniture: FurnitureRepository,
    private val catalog: HomeCatalog = AsaHomeCatalog.default,
) {
    suspend fun onEnter(userId: String): AsaHomePresence {
        val giftNew = claim(userId, Keys.gift(userId, today()), AsaHomePrices.DAILY_GIFT, "daily_gift")
        val visitNew = claim(userId, Keys.task(userId, today(), TASK_VISIT), AsaHomePrices.TASK_VISIT, "task_visit")
        return snapshot(userId, justGift = giftNew, justTasks = if (visitNew) setOf(TASK_VISIT) else emptySet())
    }

    suspend fun onTalk(userId: String): AsaHomePresence {
        val talkNew = claim(userId, Keys.task(userId, today(), TASK_TALK), AsaHomePrices.TASK_TALK, "task_talk")
        return snapshot(userId, justTasks = if (talkNew) setOf(TASK_TALK) else emptySet())
    }

    suspend fun onPlace(userId: String): AsaHomePresence {
        val placeNew = claim(userId, Keys.task(userId, today(), TASK_PLACE), AsaHomePrices.TASK_PLACE, "task_place")
        return snapshot(userId, justTasks = if (placeNew) setOf(TASK_PLACE) else emptySet())
    }

    suspend fun snapshot(
        userId: String,
        justGift: Boolean = false,
        justTasks: Set<String> = emptySet(),
        justAchievements: Set<String> = emptySet(),
    ): AsaHomePresence {
        val date = today()
        val giftDone = has(Keys.gift(userId, date))
        val visitDone = has(Keys.task(userId, date, TASK_VISIT))
        val talkDone = has(Keys.task(userId, date, TASK_TALK))
        val placeDone = has(Keys.task(userId, date, TASK_PLACE))
        val unlockedNow = unlockAchievements(userId, date) + justAchievements
        val achievements = ACHIEVEMENTS.map { def ->
            val unlocked = has(Keys.achievement(userId, def.id))
            AsaHomeAchievement(
                id = def.id,
                name = def.name,
                nameEn = def.nameEn,
                reward = def.reward,
                unlocked = unlocked,
                justUnlocked = def.id in unlockedNow,
            )
        }
        val affection = affectionOf(visitDone, talkDone, placeDone, achievements.count { it.unlocked })
        val coinsGranted =
            (if (justGift) AsaHomePrices.DAILY_GIFT else 0L) +
                justTasks.sumOf { taskReward(it) } +
                unlockedNow.sumOf { achReward(it) }
        return AsaHomePresence(
            date = date,
            gift = AsaHomeGift(AsaHomePrices.DAILY_GIFT, claimedToday = giftDone, justClaimed = justGift),
            tasks = listOf(
                task(TASK_VISIT, "Ghé nhà", "Visit home", AsaHomePrices.TASK_VISIT, visitDone, TASK_VISIT in justTasks),
                task(TASK_TALK, "Trò chuyện với Asa", "Talk to Asa", AsaHomePrices.TASK_TALK, talkDone, TASK_TALK in justTasks),
                task(TASK_PLACE, "Đặt một món đồ", "Place a furniture item", AsaHomePrices.TASK_PLACE, placeDone, TASK_PLACE in justTasks),
            ),
            affection = affection,
            achievements = achievements,
            projects = projectsOf(userId),
            coinsGranted = coinsGranted,
        )
    }

    private suspend fun unlockAchievements(userId: String, date: String): Set<String> {
        val unlocked = mutableSetOf<String>()
        if (home.ownedHouses(userId).size >= 2) {
            if (claim(userId, Keys.achievement(userId, ACH_SECOND_HOME), AsaHomePrices.ACH_SECOND_HOME, ACH_SECOND_HOME)) {
                unlocked += ACH_SECOND_HOME
            }
        }
        if (hasCustomStyle(userId)) {
            if (claim(userId, Keys.achievement(userId, ACH_STYLIST), AsaHomePrices.ACH_STYLIST, ACH_STYLIST)) {
                unlocked += ACH_STYLIST
            }
        }
        if (maxPlacedInRoom(userId) >= 16) {
            if (claim(userId, Keys.achievement(userId, ACH_DECORATOR), AsaHomePrices.ACH_DECORATOR, ACH_DECORATOR)) {
                unlocked += ACH_DECORATOR
            }
        }
        if (ownedUnique(userId) >= 25) {
            if (claim(userId, Keys.achievement(userId, ACH_COLLECTOR), AsaHomePrices.ACH_COLLECTOR, ACH_COLLECTOR)) {
                unlocked += ACH_COLLECTOR
            }
        }
        if (giftStreak(userId, date) >= 3) {
            if (claim(userId, Keys.achievement(userId, ACH_STREAK3), AsaHomePrices.ACH_STREAK3, ACH_STREAK3)) {
                unlocked += ACH_STREAK3
            }
        }
        return unlocked
    }

    private suspend fun hasCustomStyle(userId: String): Boolean {
        for (owned in home.ownedHouses(userId)) {
            val looks = home.appearances(userId, owned.houseId)
            for (look in looks) {
                val room = catalog.room(owned.houseId, look.roomId) ?: continue
                if (look.wallStyleId != room.defaultWallStyleId || look.floorStyleId != room.defaultFloorStyleId) {
                    return true
                }
            }
        }
        return false
    }

    private suspend fun maxPlacedInRoom(userId: String): Int {
        var max = 0
        for (owned in home.ownedHouses(userId)) {
            val counts = furniture.placements(userId, owned.houseId).groupingBy { it.roomId }.eachCount()
            max = maxOf(max, counts.values.maxOrNull() ?: 0)
        }
        return max
    }

    private suspend fun ownedUnique(userId: String): Int =
        furniture.inventory(userId).count { it.quantity > 0L }

    private suspend fun giftStreak(userId: String, date: String): Int {
        var n = 0
        var cursor = time.snapshot().localDate
        // `date` is ISO yyyy-MM-dd from today().
        while (n < 30 && has(Keys.gift(userId, cursor.toString()))) {
            n += 1
            cursor = cursor.minus(1, DateTimeUnit.DAY)
        }
        return n
    }

    private suspend fun projectsOf(userId: String): List<AsaHomeProjectBadge> {
        val state = home.state(userId) ?: return emptyList()
        return home.projects(userId)
            .filter { it.houseId == state.activeHouseId && it.status == HomeProjectStatus.ACTIVE }
            .map { rec ->
                AsaHomeProjectBadge(
                    id = rec.projectDefId,
                    name = catalog.project(rec.projectDefId)?.name ?: rec.projectDefId,
                    status = rec.status.name,
                )
            }
    }

    private fun affectionOf(visit: Boolean, talk: Boolean, place: Boolean, unlocked: Int): AsaHomeAffection {
        var score = 20
        if (visit) score += 15
        if (talk) score += 25
        if (place) score += 20
        score += (unlocked * 5).coerceAtMost(20)
        score = score.coerceIn(0, 100)
        val (label, labelEn) = when {
            score >= 80 -> "Rất thân" to "Very close"
            score >= 55 -> "Thân thiện" to "Friendly"
            score >= 35 -> "Quen dần" to "Getting closer"
            else -> "Mới quen" to "Just met"
        }
        return AsaHomeAffection(score, label, labelEn)
    }

    private suspend fun claim(userId: String, key: String, amount: Long, sourceId: String): Boolean {
        if (amount <= 0L || has(key)) return false
        val snap = time.snapshot()
        val inserted = database.walletDao().insertIgnore(
            WalletTransactionEntity(
                id = Uuid.random().toString(),
                userId = userId,
                type = TYPE,
                amountSigned = amount,
                sourceType = SOURCE,
                sourceId = sourceId,
                createdAt = snap.instant.toEpochMilliseconds(),
                idempotencyKey = key,
                localDate = snap.localDate.toString(),
                zoneAtAward = snap.zone.id,
            ),
        )
        return inserted != -1L
    }

    private suspend fun has(key: String): Boolean = database.walletDao().findByIdempotencyKey(key) != null

    private fun today(): String = time.snapshot().localDate.toString()

    companion object {
        const val TYPE = "GRANT"
        const val SOURCE = "ASAHOME_DAILY"
        const val TASK_VISIT = "visit"
        const val TASK_TALK = "talk"
        const val TASK_PLACE = "place"
        const val ACH_SECOND_HOME = "second_home"
        const val ACH_STYLIST = "stylist"
        const val ACH_DECORATOR = "decorator"
        const val ACH_COLLECTOR = "collector"
        const val ACH_STREAK3 = "streak3"

        private val ACHIEVEMENTS = listOf(
            AchDef(ACH_SECOND_HOME, "Ngôi nhà thứ hai", "A second home", AsaHomePrices.ACH_SECOND_HOME),
            AchDef(ACH_STYLIST, "Thay áo cho phòng", "Restyle a room", AsaHomePrices.ACH_STYLIST),
            AchDef(ACH_DECORATOR, "Phòng đầy đủ", "A furnished room", AsaHomePrices.ACH_DECORATOR),
            AchDef(ACH_COLLECTOR, "Bộ sưu tập 25 món", "25-item collection", AsaHomePrices.ACH_COLLECTOR),
            AchDef(ACH_STREAK3, "Ghé nhà 3 ngày", "3-day visit streak", AsaHomePrices.ACH_STREAK3),
        )

        private fun task(id: String, name: String, nameEn: String, reward: Long, done: Boolean, just: Boolean) =
            AsaHomeDailyTask(id, name, nameEn, reward, done, just)

        private fun taskReward(id: String): Long = when (id) {
            TASK_VISIT -> AsaHomePrices.TASK_VISIT
            TASK_TALK -> AsaHomePrices.TASK_TALK
            TASK_PLACE -> AsaHomePrices.TASK_PLACE
            else -> 0L
        }

        private fun achReward(id: String): Long = ACHIEVEMENTS.firstOrNull { it.id == id }?.reward ?: 0L
    }

    private data class AchDef(val id: String, val name: String, val nameEn: String, val reward: Long)

    object Keys {
        fun gift(userId: String, date: String) = "asahome:daily_gift:$userId:$date"
        fun task(userId: String, date: String, id: String) = "asahome:daily_task:$userId:$id:$date"
        fun achievement(userId: String, id: String) = "asahome:achievement:$userId:$id"
    }
}

data class AsaHomeGift(val amount: Long, val claimedToday: Boolean, val justClaimed: Boolean)
data class AsaHomeDailyTask(
    val id: String,
    val name: String,
    val nameEn: String,
    val reward: Long,
    val done: Boolean,
    val justCompleted: Boolean,
)
data class AsaHomeAffection(val score: Int, val label: String, val labelEn: String)
data class AsaHomeAchievement(
    val id: String,
    val name: String,
    val nameEn: String,
    val reward: Long,
    val unlocked: Boolean,
    val justUnlocked: Boolean,
)
data class AsaHomeProjectBadge(val id: String, val name: String, val status: String)
data class AsaHomePresence(
    val date: String,
    val gift: AsaHomeGift,
    val tasks: List<AsaHomeDailyTask>,
    val affection: AsaHomeAffection,
    val achievements: List<AsaHomeAchievement>,
    val projects: List<AsaHomeProjectBadge>,
    val coinsGranted: Long,
) {
    fun hasNews(): Boolean = gift.justClaimed || coinsGranted > 0L ||
        tasks.any { it.justCompleted } || achievements.any { it.justUnlocked }

    fun toJson(): JsonObject = buildJsonObject {
        put("date", date)
        put(
            "gift",
            buildJsonObject {
                put("amount", gift.amount)
                put("claimedToday", gift.claimedToday)
                put("justClaimed", gift.justClaimed)
            },
        )
        put(
            "tasks",
            buildJsonArray {
                tasks.forEach { task ->
                    add(
                        buildJsonObject {
                            put("id", task.id)
                            put("name", task.name)
                            put("nameEn", task.nameEn)
                            put("reward", task.reward)
                            put("done", task.done)
                            put("justCompleted", task.justCompleted)
                        },
                    )
                }
            },
        )
        put(
            "affection",
            buildJsonObject {
                put("score", affection.score)
                put("label", affection.label)
                put("labelEn", affection.labelEn)
            },
        )
        put(
            "achievements",
            buildJsonArray {
                achievements.forEach { a ->
                    add(
                        buildJsonObject {
                            put("id", a.id)
                            put("name", a.name)
                            put("nameEn", a.nameEn)
                            put("reward", a.reward)
                            put("unlocked", a.unlocked)
                            put("justUnlocked", a.justUnlocked)
                        },
                    )
                }
            },
        )
        put(
            "projects",
            buildJsonArray {
                projects.forEach { p ->
                    add(
                        buildJsonObject {
                            put("id", p.id)
                            put("name", p.name)
                            put("status", p.status)
                        },
                    )
                }
            },
        )
        put("coinsGranted", coinsGranted)
    }

    companion object {
        fun emptyJson(): JsonObject = JsonObject(emptyMap())
        fun tasksArray(tasks: List<AsaHomeDailyTask>): JsonArray = buildJsonArray {}
    }
}
