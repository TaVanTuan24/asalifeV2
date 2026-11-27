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
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant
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
    /**
     * Wave 2 life state (care, rotating tasks, story, keepsakes). When set, the 3 daily tasks are
     * "visit" + 2 rotating ones and care moments add bond points. Null keeps the old fixed tasks.
     */
    var life: io.github.tavantuan24.asalife.asahome.life.AsaHomeLife? = null

    /** Ledger grant for [life] (same idempotent wallet rows as every other AsaHome reward). */
    suspend fun grantOnce(userId: String, key: String, amount: Long, sourceId: String): Boolean = claim(userId, key, amount, sourceId)

    suspend fun isGranted(key: String): Boolean = has(key)

    /** Bond level with [carePoints] given by the caller (the life store calls this under its own lock). */
    /** Review r2: total bond points (ledger + care) for the season levels after level 7. */
    suspend fun bondPointsWith(userId: String, carePoints: Int): Int = bondPointsOf(ledger(userId)) + carePoints

    suspend fun bondLevelWith(userId: String, carePoints: Int): Int = AsaHomeCompanion.bondLevel(bondPointsOf(ledger(userId)) + carePoints, earnedLevel(userId)).level

    /** Review r4: the highest bond level already claimed in the ledger (a later threshold change never lowers it). */
    suspend fun earnedLevel(userId: String): Int {
        var top = 1
        for (lv in AsaHomeCompanion.BOND_LEVELS) if (lv.level >= 2 && has(Keys.bond(userId, lv.level))) top = lv.level
        return top
    }

    private suspend fun points(userId: String, l: Ledger): Int = bondPointsOf(l) + (life?.carePoints(userId) ?: 0)

    /**
     * Entering the room: the visit task, a welcome-back gift after >= 3 days away (R2), wishes that
     * are already satisfied, bond milestones. Phase 1: the daily gift is a box the user opens
     * (event.ui OPEN_GIFT -> [openGift]); it is no longer auto-claimed on entry.
     */
    suspend fun onEnter(userId: String): AsaHomePresence {
        val date = today()
        val before = ledger(userId)
        val streakBefore = AsaHomeCompanion.streak(before.visits, time.snapshot().localDate)
        val visitNew = claim(userId, Keys.task(userId, date, TASK_VISIT), AsaHomePrices.TASK_VISIT, "task_visit")
        var welcome = false
        if (visitNew && streakBefore.daysAway >= AsaHomeCompanion.WELCOME_BACK_AFTER_DAYS) {
            welcome = claim(userId, Keys.welcomeBack(userId, date), AsaHomePrices.WELCOME_BACK, "welcome_back")
        }
        life?.event(userId, TASK_VISIT)
        return snapshot(userId, justTasks = if (visitNew) setOf(TASK_VISIT) else emptySet(), justWelcome = welcome)
    }

    suspend fun onTalk(userId: String): AsaHomePresence {
        life?.let { return snapshot(userId, justTasks = it.event(userId, TASK_TALK).justTasks) }
        val talkNew = claim(userId, Keys.task(userId, today(), TASK_TALK), AsaHomePrices.TASK_TALK, "task_talk")
        return snapshot(userId, justTasks = if (talkNew) setOf(TASK_TALK) else emptySet())
    }

    /** Review round E: [category] (catalog FurnitureCategory name) also fires "place_<CATEGORY>" for the "Asa mong…" wishes. */
    suspend fun onPlace(userId: String, category: String? = null): AsaHomePresence {
        life?.let {
            val r = it.event(userId, TASK_PLACE)
            if (category != null) it.event(userId, "place_$category")
            return snapshot(userId, justTasks = r.justTasks)
        }
        val placeNew = claim(userId, Keys.task(userId, today(), TASK_PLACE), AsaHomePrices.TASK_PLACE, "task_place")
        return snapshot(userId, justTasks = if (placeNew) setOf(TASK_PLACE) else emptySet())
    }

    /** Opens today's gift box once (R1). Amount rolled per user+day (stable); idempotent per day. */
    suspend fun openGift(userId: String): AsaHomePresence {
        val date = today()
        val level = AsaHomeCompanion.bondLevel(points(userId, ledger(userId)), earnedLevel(userId)).level
        val amount = giftAmountFor(userId, date, level)
        val opened = claim(userId, Keys.gift(userId, date), amount, "daily_gift")
        return snapshot(userId, justGift = opened)
    }

    private fun giftAmountFor(userId: String, date: String, bondLevel: Int): Long {
        val a = AsaHomeCompanion.giftAmount(userId, date)
        // Bond level 6 unlock: the better of two rolls.
        return if (bondLevel >= 6) maxOf(a, AsaHomeCompanion.giftAmount(userId, "$date#2")) else a
    }

    suspend fun snapshot(
        userId: String,
        justGift: Boolean = false,
        justTasks: Set<String> = emptySet(),
        justAchievements: Set<String> = emptySet(),
        justWelcome: Boolean = false,
    ): AsaHomePresence {
        val date = today()
        val localToday = time.snapshot().localDate
        val giftDone = has(Keys.gift(userId, date))
        val visitDone = has(Keys.task(userId, date, TASK_VISIT))
        val talkDone = has(Keys.task(userId, date, TASK_TALK)) || life?.didToday(userId, TASK_TALK) == true
        val placeDone = has(Keys.task(userId, date, TASK_PLACE)) || life?.didToday(userId, TASK_PLACE) == true
        // Wishes before bond (a fulfilled wish adds bond points), then bond milestones.
        val wishesNow = evaluateWishes(userId, date, talkDone)
        val bondUp = claimBondLevels(userId)
        val walk = walkOf(userId, date)
        val owned = ownedFurniture(userId)
        val setsNow = evaluateSets(userId, owned)
        val led = ledger(userId)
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
        val points = points(userId, led)
        val earned = earnedLevel(userId)
        val level = AsaHomeCompanion.bondLevel(points, earned)
        val next = AsaHomeCompanion.nextBond(points, earned)
        val giftAmount = led.gifts[localToday] ?: giftAmountFor(userId, date, level.level)
        val streak = AsaHomeCompanion.streak(led.visits, localToday)
        val coinsGranted =
            (if (justGift) giftAmount else 0L) +
                justTasks.sumOf { taskReward(it) } +
                unlockedNow.sumOf { achReward(it) } +
                wishesNow.count { it.justDone } * AsaHomePrices.WISH_REWARD +
                bondUp.sumOf { lv -> AsaHomeCompanion.BOND_LEVELS.first { it.level == lv }.reward } +
                (if (justWelcome) AsaHomePrices.WELCOME_BACK else 0L) +
                (if (walk.justBack) walk.reward else 0L) +
                setsNow.count { it.justDone } * AsaHomePrices.SET_COMPLETE
        val albumDates = AsaHomePhase2.albumDates(led.visits, led.gifts.keys, led.wishes.keys, led.walks.keys, led.welcome, led.bondLevels, led.sets)
        return AsaHomePresence(
            date = date,
            gift = AsaHomeGift(giftAmount, claimedToday = giftDone, justClaimed = justGift, rarity = AsaHomeCompanion.giftRarity(giftAmount)),
            tasks = life?.tasksToday(userId, localToday)?.map { t ->
                task(t.id, t.name, t.nameEn, t.reward, has(Keys.task(userId, date, t.id)), t.id in justTasks)
            } ?: listOf(
                task(TASK_VISIT, "Ghé nhà", "Visit home", AsaHomePrices.TASK_VISIT, visitDone, TASK_VISIT in justTasks),
                task(TASK_TALK, "Trò chuyện với Asa", "Talk to Asa", AsaHomePrices.TASK_TALK, talkDone, TASK_TALK in justTasks),
                task(TASK_PLACE, "Đặt một món đồ", "Place a furniture item", AsaHomePrices.TASK_PLACE, placeDone, TASK_PLACE in justTasks),
            ),
            affection = affection,
            achievements = achievements,
            projects = projectsOf(userId),
            coinsGranted = coinsGranted,
            wishes = wishesNow,
            bond = AsaHomeBond(
                level = level.level,
                name = level.name,
                nameEn = level.nameEn,
                points = points,
                nextAt = next?.at,
                nextName = next?.name,
                nextUnlock = next?.unlock,
                nextUnlockEn = next?.unlockEn,
                justLeveled = bondUp.maxOrNull(),
                unlockedNow = bondUp.maxOrNull()?.let { lv -> AsaHomeCompanion.BOND_LEVELS.first { it.level == lv }.unlock },
            ),
            streak = AsaHomeStreak(streak.days, streak.daysAway, justWelcome, if (justWelcome) AsaHomePrices.WELCOME_BACK else 0L),
            lifeDoneToday = led.lifeDone[localToday] ?: 0,
            diary = diaryOf(led, localToday),
            walk = walk,
            sets = setsNow,
            album = AsaHomePhase2.ALBUM.map { s -> AsaHomeAlbumEntry(s, albumDates[s.id]?.toString()) },
            featured = featuredOf(userId, date, owned),
        )
    }

    // ------------------------------------------------------------------ phase 2 helpers

    /** C4 + R4: today's first AsaLife task sends Asa out; after WALK_MINUTES she is back with a souvenir. */
    private suspend fun walkOf(userId: String, date: String): AsaHomeWalk {
        val snap = time.snapshot()
        val firstLife = database.walletDao().history(userId)
            .filter { it.type == REWARD_TYPE && it.sourceType == QUEST_SOURCE && it.localDate == date }
            .minOfOrNull { it.createdAt }
        val (state, minutes) = AsaHomePhase2.walkState(firstLife, snap.instant.toEpochMilliseconds())
        val souvenir = AsaHomePhase2.souvenir(userId, date)
        var just = false
        if (state == AsaHomePhase2.WalkState.BACK) {
            just = claim(userId, Keys.walk(userId, date), AsaHomePrices.WALK_SOUVENIR, "walk_${souvenir.id}")
        }
        return AsaHomeWalk(state.name.lowercase(), minutes, souvenir, AsaHomePrices.WALK_SOUVENIR, justBack = just)
    }

    /** Furniture ids the user owns (placed or stored). */
    private suspend fun ownedFurniture(userId: String): Set<String> {
        val out = furniture.inventory(userId).filter { it.quantity > 0L }.map { it.furnitureId }.toMutableSet()
        for (h in home.ownedHouses(userId)) furniture.placements(userId, h.houseId).forEach { out += it.furnitureId }
        return out
    }

    /** C2 + P3: set progress; a set completed for the first time grants its bonus once. */
    private suspend fun evaluateSets(userId: String, owned: Set<String>): List<AsaHomeSetProgress> =
        AsaHomePhase2.SETS.map { s ->
            val have = s.items.filter { it in owned }
            val done = have.size == s.items.size
            val already = has(Keys.set(userId, s.id))
            val just = done && !already && claim(userId, Keys.set(userId, s.id), AsaHomePrices.SET_COMPLETE, "set_${s.id}")
            AsaHomeSetProgress(
                set = s,
                items = s.items.map { id -> Triple(id, catalog.furniture(id)?.name ?: id, id in owned) },
                done = done || already,
                justDone = just,
                reward = AsaHomePrices.SET_COMPLETE,
            )
        }

    /** P4: four stable picks for today among what the user can buy and does not own yet. */
    private suspend fun featuredOf(userId: String, date: String, owned: Set<String>): List<String> {
        val tier = home.ownedHouses(userId).maxOfOrNull { catalog.houses.firstOrNull { h -> h.id == it.houseId }?.tier ?: 0 } ?: 0
        val buyable = catalog.furniture.filter { it.price > 0L && it.requiresProjectId == null && it.minHouseTier <= tier }.map { it.id }
        return AsaHomePhase2.featured(userId, date, buyable, owned)
    }

    // ------------------------------------------------------------------ phase 1 helpers

    /** Everything phase 1 derives from the wallet ledger, keyed by the user's local date. */
    private class Ledger(
        val visits: Set<LocalDate>,
        val talks: Set<LocalDate>,
        val places: Set<LocalDate>,
        val gifts: Map<LocalDate, Long>,
        val wishes: Map<LocalDate, List<String>>,
        val bondLevels: Map<Int, LocalDate>,
        val welcome: Set<LocalDate>,
        val lifeDone: Map<LocalDate, Int>,
        val furnitureBought: Map<LocalDate, Int>,
        val walks: Map<LocalDate, String> = emptyMap(),
        val sets: Map<String, LocalDate> = emptyMap(),
        val dayTasks: Int = 0,
    )

    private suspend fun ledger(userId: String): Ledger {
        val rows = database.walletDao().history(userId)
        val zone = time.snapshot().zone
        val visits = mutableSetOf<LocalDate>()
        val talks = mutableSetOf<LocalDate>()
        val places = mutableSetOf<LocalDate>()
        val gifts = mutableMapOf<LocalDate, Long>()
        val wishes = mutableMapOf<LocalDate, MutableList<String>>()
        val bond = mutableMapOf<Int, LocalDate>()
        val welcome = mutableSetOf<LocalDate>()
        val life = mutableMapOf<LocalDate, Int>()
        val bought = mutableMapOf<LocalDate, Int>()
        val walks = mutableMapOf<LocalDate, String>()
        val sets = mutableMapOf<String, LocalDate>()
        val dayTasks = mutableSetOf<String>()
        val taskPrefix = "asahome:daily_task:$userId:"
        for (r in rows) {
            val key = r.idempotencyKey
            val rowDate = r.localDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                ?: Instant.fromEpochMilliseconds(r.createdAt).toLocalDateTime(zone).date
            when {
                key.startsWith(taskPrefix) -> {
                    val rest = key.removePrefix(taskPrefix)
                    val id = rest.substringBefore(':')
                    val d = runCatching { LocalDate.parse(rest.substringAfter(':')) }.getOrNull() ?: rowDate
                    dayTasks += "$id:$d"
                    when (id) {
                        TASK_VISIT -> visits += d
                        TASK_TALK -> talks += d
                        TASK_PLACE -> places += d
                    }
                }
                key.startsWith("asahome:daily_gift:$userId:") -> {
                    val d = runCatching { LocalDate.parse(key.substringAfterLast(':')) }.getOrNull() ?: rowDate
                    gifts[d] = r.amountSigned
                }
                key.startsWith("asahome:wish:$userId:") -> {
                    val rest = key.removePrefix("asahome:wish:$userId:")
                    val d = runCatching { LocalDate.parse(rest.substringBefore(':')) }.getOrNull() ?: rowDate
                    wishes.getOrPut(d) { mutableListOf() } += rest.substringAfter(':')
                }
                key.startsWith("asahome:bond:$userId:") -> key.substringAfterLast(':').toIntOrNull()?.let { bond[it] = rowDate }
                key.startsWith("asahome:welcome_back:$userId:") -> welcome += rowDate
                key.startsWith("asahome:walk:$userId:") -> {
                    val d = runCatching { LocalDate.parse(key.substringAfterLast(':')) }.getOrNull() ?: rowDate
                    walks[d] = r.sourceId?.removePrefix("walk_") ?: ""
                }
                key.startsWith("asahome:set:$userId:") -> sets[key.substringAfterLast(':')] = rowDate
                r.type == REWARD_TYPE && r.sourceType == QUEST_SOURCE -> life[rowDate] = (life[rowDate] ?: 0) + 1
                r.sourceType == FURNITURE_SOURCE && r.amountSigned < 0L -> bought[rowDate] = (bought[rowDate] ?: 0) + 1
            }
        }
        return Ledger(visits, talks, places, gifts, wishes, bond, welcome, life, bought, walks, sets, dayTasks.size)
    }

    private fun bondPointsOf(l: Ledger): Int =
        AsaHomeCompanion.bondPoints(l.dayTasks, l.wishes.values.sumOf { it.size }, l.gifts.size)

    /** Claims every bond level reached and not yet rewarded; returns the newly reached levels. */
    private suspend fun claimBondLevels(userId: String): List<Int> {
        val points = points(userId, ledger(userId))
        val out = mutableListOf<Int>()
        for (lv in AsaHomeCompanion.BOND_LEVELS) {
            if (lv.level < 2 || points < lv.at) continue
            if (claim(userId, Keys.bond(userId, lv.level), lv.reward, "bond_${lv.level}")) out += lv.level
        }
        return out
    }

    private suspend fun wishContext(userId: String, talkedToday: Boolean): AsaHomeCompanion.WishContext {
        val snap = time.snapshot()
        val today = snap.localDate
        val state = home.state(userId)
        val history = database.walletDao().history(userId)
        // Only what the user placed after arriving today counts: starter / default-house furnishing
        // runs before the visit is claimed, so it never fulfils a wish by itself.
        val arrivedAt = history.firstOrNull { it.idempotencyKey == Keys.task(userId, today.toString(), TASK_VISIT) }?.createdAt
        val placedToday = if (state == null || arrivedAt == null) {
            emptyMap()
        } else {
            furniture.placements(userId, state.activeHouseId)
                .filter { it.placedAt > arrivedAt && Instant.fromEpochMilliseconds(it.placedAt).toLocalDateTime(snap.zone).date == today }
                .mapNotNull { catalog.furniture(it.furnitureId)?.category?.name }
                .groupingBy { it }.eachCount()
        }
        val life = history.count {
            it.type == REWARD_TYPE && it.sourceType == QUEST_SOURCE && it.localDate == today.toString()
        }
        return AsaHomeCompanion.WishContext(placedToday, talkedToday, life)
    }

    /** Today's wishes; one the day now satisfies is fulfilled (GRANT, once per wish per day). */
    private suspend fun evaluateWishes(userId: String, date: String, talkedToday: Boolean): List<AsaHomeWish> {
        // Review round E: with the life layer there is ONE wish list ("Asa mong…", AsaHomeLife); the C1 wishes retire.
        if (life != null) return emptyList()
        val ctx = wishContext(userId, talkedToday)
        val slots = AsaHomeCompanion.wishSlots(AsaHomeCompanion.bondLevel(points(userId, ledger(userId)), earnedLevel(userId)).level)
        return AsaHomeCompanion.todaysWishIds(userId, date, slots).mapNotNull { id ->
            val def = AsaHomeCompanion.wish(id) ?: return@mapNotNull null
            val key = Keys.wish(userId, date, id)
            val already = has(key)
            val just = !already && def.check(ctx) && claim(userId, key, AsaHomePrices.WISH_REWARD, "wish_$id")
            AsaHomeWish(def.id, def.text, def.textEn, def.icon, AsaHomePrices.WISH_REWARD, done = already || just, justDone = just)
        }
    }

    private fun diaryOf(l: Ledger, today: LocalDate): List<AsaHomeDiaryDay> {
        val out = mutableListOf<AsaHomeDiaryDay>()
        for (back in 0 until DIARY_DAYS) {
            val d = today.minus(back, DateTimeUnit.DAY)
            val facts = AsaHomeCompanion.DayFacts(
                date = d,
                visited = d in l.visits,
                talked = d in l.talks,
                placed = d in l.places,
                giftAmount = l.gifts[d] ?: 0L,
                wishIds = l.wishes[d].orEmpty(),
                lifeDone = l.lifeDone[d] ?: 0,
                boughtFurniture = l.furnitureBought[d] ?: 0,
                bondLevel = l.bondLevels.filterValues { it == d }.keys.maxOrNull(),
                welcomeBack = d in l.welcome,
                bondNow = l.bondLevels.filterValues { it <= d }.keys.maxOrNull() ?: 1,
                walkSouvenir = l.walks[d]?.let { AsaHomePhase2.souvenirById(it) },
                setsDone = l.sets.filterValues { it == d }.keys.mapNotNull { AsaHomePhase2.set(it) },
            )
            val lines = AsaHomeCompanion.diaryLines(facts)
            if (lines.isNotEmpty()) out += AsaHomeDiaryDay(d.toString(), lines)
        }
        return out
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
        const val REWARD_TYPE = "REWARD"
        const val QUEST_SOURCE = "QUEST"
        const val FURNITURE_SOURCE = "ASAHOME_FURNITURE"
        const val DIARY_DAYS = 7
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
            else -> io.github.tavantuan24.asalife.asahome.life.AsaHomeLifeContent.TASKS.firstOrNull { it.id == id }?.reward ?: 0L
        }

        private fun achReward(id: String): Long = ACHIEVEMENTS.firstOrNull { it.id == id }?.reward ?: 0L
    }

    private data class AchDef(val id: String, val name: String, val nameEn: String, val reward: Long)

    object Keys {
        fun gift(userId: String, date: String) = "asahome:daily_gift:$userId:$date"
        fun task(userId: String, date: String, id: String) = "asahome:daily_task:$userId:$id:$date"
        fun achievement(userId: String, id: String) = "asahome:achievement:$userId:$id"
        fun wish(userId: String, date: String, id: String) = "asahome:wish:$userId:$date:$id"
        fun bond(userId: String, level: Int) = "asahome:bond:$userId:$level"
        fun welcomeBack(userId: String, date: String) = "asahome:welcome_back:$userId:$date"
        fun walk(userId: String, date: String) = "asahome:walk:$userId:$date"
        fun set(userId: String, setId: String) = "asahome:set:$userId:$setId"
    }
}

data class AsaHomeGift(val amount: Long, val claimedToday: Boolean, val justClaimed: Boolean, val rarity: String = "medium")
data class AsaHomeWish(
    val id: String,
    val text: String,
    val textEn: String,
    val icon: String,
    val reward: Long,
    val done: Boolean,
    val justDone: Boolean,
)
data class AsaHomeBond(
    val level: Int,
    val name: String,
    val nameEn: String,
    val points: Int,
    val nextAt: Int?,
    val nextName: String?,
    val nextUnlock: String?,
    val nextUnlockEn: String?,
    val justLeveled: Int?,
    val unlockedNow: String?,
)
data class AsaHomeStreak(val days: Int, val daysAway: Int, val welcomeBack: Boolean, val welcomeAmount: Long)
data class AsaHomeWalk(
    val state: String,          // none | away | back
    val minutesLeft: Int,
    val souvenir: AsaHomePhase2.Souvenir,
    val reward: Long,
    val justBack: Boolean,
)
data class AsaHomeSetProgress(
    val set: AsaHomePhase2.ThemeSet,
    val items: List<Triple<String, String, Boolean>>,  // furnitureId, name, owned
    val done: Boolean,
    val justDone: Boolean,
    val reward: Long,
) {
    val owned: Int get() = items.count { it.third }
}
data class AsaHomeAlbumEntry(val slot: AsaHomePhase2.AlbumSlot, val date: String?)
data class AsaHomeDiaryDay(val date: String, val lines: List<AsaHomeCompanion.DiaryLine>)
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
    val wishes: List<AsaHomeWish> = emptyList(),
    val bond: AsaHomeBond? = null,
    val streak: AsaHomeStreak? = null,
    val lifeDoneToday: Int = 0,
    val diary: List<AsaHomeDiaryDay> = emptyList(),
    val walk: AsaHomeWalk? = null,
    val sets: List<AsaHomeSetProgress> = emptyList(),
    val album: List<AsaHomeAlbumEntry> = emptyList(),
    val featured: List<String> = emptyList(),
) {
    fun hasNews(): Boolean = gift.justClaimed || coinsGranted > 0L ||
        tasks.any { it.justCompleted } || achievements.any { it.justUnlocked } ||
        wishes.any { it.justDone } || bond?.justLeveled != null || streak?.welcomeBack == true ||
        walk?.justBack == true || sets.any { it.justDone }

    fun toJson(): JsonObject = buildJsonObject {
        put("date", date)
        put(
            "gift",
            buildJsonObject {
                put("amount", gift.amount)
                put("claimedToday", gift.claimedToday)
                put("justClaimed", gift.justClaimed)
                put("rarity", gift.rarity)
            },
        )
        put(
            "wishes",
            buildJsonArray {
                wishes.forEach { w ->
                    add(
                        buildJsonObject {
                            put("id", w.id)
                            put("text", w.text)
                            put("textEn", w.textEn)
                            put("icon", w.icon)
                            put("reward", w.reward)
                            put("done", w.done)
                            put("justDone", w.justDone)
                        },
                    )
                }
            },
        )
        bond?.let { b ->
            put(
                "bond",
                buildJsonObject {
                    put("level", b.level)
                    put("name", b.name)
                    put("nameEn", b.nameEn)
                    put("points", b.points)
                    b.nextAt?.let { put("nextAt", it) }
                    b.nextName?.let { put("nextName", it) }
                    b.nextUnlock?.let { put("nextUnlock", it) }
                    b.nextUnlockEn?.let { put("nextUnlockEn", it) }
                    b.justLeveled?.let { put("justLeveled", it) }
                    b.unlockedNow?.let { put("unlockedNow", it) }
                },
            )
        }
        streak?.let { st ->
            put(
                "streak",
                buildJsonObject {
                    put("days", st.days)
                    put("daysAway", st.daysAway)
                    put("welcomeBack", st.welcomeBack)
                    put("welcomeAmount", st.welcomeAmount)
                },
            )
        }
        put("lifeDoneToday", lifeDoneToday)
        put(
            "diary",
            buildJsonArray {
                diary.forEach { day ->
                    add(
                        buildJsonObject {
                            put("date", day.date)
                            put(
                                "lines",
                                buildJsonArray {
                                    day.lines.forEach { l -> add(buildJsonObject { put("vi", l.vi); put("en", l.en) }) }
                                },
                            )
                        },
                    )
                }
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
        walk?.let { w ->
            put(
                "walk",
                buildJsonObject {
                    put("state", w.state)
                    put("minutesLeft", w.minutesLeft)
                    put("reward", w.reward)
                    put("justBack", w.justBack)
                    put(
                        "souvenir",
                        buildJsonObject {
                            put("id", w.souvenir.id)
                            put("name", w.souvenir.name)
                            put("nameEn", w.souvenir.nameEn)
                            put("icon", w.souvenir.icon)
                        },
                    )
                },
            )
        }
        put(
            "sets",
            buildJsonArray {
                sets.forEach { s ->
                    add(
                        buildJsonObject {
                            put("id", s.set.id)
                            put("name", s.set.name)
                            put("nameEn", s.set.nameEn)
                            put("effect", s.set.effect)
                            put("owned", s.owned)
                            put("total", s.items.size)
                            put("done", s.done)
                            put("justDone", s.justDone)
                            put("reward", s.reward)
                            put(
                                "items",
                                buildJsonArray {
                                    s.items.forEach { (id, name, own) ->
                                        add(buildJsonObject { put("id", id); put("name", name); put("owned", own) })
                                    }
                                },
                            )
                        },
                    )
                }
            },
        )
        put(
            "album",
            buildJsonArray {
                album.forEach { a ->
                    add(
                        buildJsonObject {
                            put("id", a.slot.id)
                            put("title", a.slot.title)
                            put("titleEn", a.slot.titleEn)
                            put("hint", a.slot.hint)
                            put("hintEn", a.slot.hintEn)
                            put("icon", a.slot.icon)
                            a.date?.let { put("date", it) }
                        },
                    )
                }
            },
        )
        put("featured", buildJsonArray { featured.forEach { add(kotlinx.serialization.json.JsonPrimitive(it)) } })
        put("coinsGranted", coinsGranted)
    }

    companion object {
        fun emptyJson(): JsonObject = JsonObject(emptyMap())
        fun tasksArray(tasks: List<AsaHomeDailyTask>): JsonArray = buildJsonArray {}
    }
}
