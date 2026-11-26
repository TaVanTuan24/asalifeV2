package io.github.tavantuan24.asalife.asahome.life

import io.github.tavantuan24.asalife.domain.time.TimeEnvironment
import kotlin.random.Random
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Where the life state lives. Android: one JSON file in the main process, written atomically. */
interface AsaHomeLifeStore {
    fun read(): String?
    fun write(text: String)
}

class InMemoryAsaHomeLifeStore(var text: String? = null) : AsaHomeLifeStore {
    var writes = 0
    override fun read(): String? = text
    override fun write(text: String) {
        this.text = text
        writes++
    }
}

@Serializable
data class LifePhoto(val id: String, val date: String, val kind: String = "")

@Serializable
data class LifeQuestWeek(val story: String, val read: Int = 0, val perDay: Map<String, Int> = emptyMap(), val rewarded: Boolean = false)

@Serializable
data class LifeMonth(
    val visits: Int = 0,
    val care: Int = 0,
    val photos: Int = 0,
    val guests: Int = 0,
    val moods: Int = 0,
    val stories: Int = 0,
    val keepsakes: List<String> = emptyList(),
    val opened: Boolean = false,
)

/** Wave 3 widget / invite summary (read-only). */
data class LifeGlance(
    val tasksDone: Int,
    val tasksTotal: Int,
    val visitedToday: Boolean,
    val invites: Boolean,
    val storyReady: Boolean,
)

@Serializable
data class LifeState(
    val mood: Map<String, String> = emptyMap(),
    val guests: Map<String, String> = emptyMap(),
    val guestVisits: Map<String, Int> = emptyMap(),
    val flags: Map<String, Boolean> = emptyMap(),
    val photos: List<LifePhoto> = emptyList(),
    val careLast: Map<String, Long> = emptyMap(),
    val careCount: Map<String, Int> = emptyMap(),
    val careBondDay: Map<String, Int> = emptyMap(),
    val carePoints: Int = 0,
    val events: Map<String, List<String>> = emptyMap(),
    val tasksDone: Map<String, List<String>> = emptyMap(),
    val quest: Map<String, LifeQuestWeek> = emptyMap(),
    val storiesDone: Int = 0,
    val keepsakes: Map<String, String> = emptyMap(),
    val shelf: List<String> = emptyList(),
    val goals: Map<String, String> = emptyMap(),
    val months: Map<String, LifeMonth> = emptyMap(),
    val waterDays: Int = 0,
)

@Serializable
data class LifeFile(val version: Int = 1, val users: Map<String, LifeState> = emptyMap())

/** What one call changed; the host turns it into `life.update` (+ presence when coins moved). */
data class LifeResult(
    val accepted: Boolean = true,
    val reason: String? = null,
    val justTasks: Set<String> = emptySet(),
    val justKeepsakes: Set<String> = emptySet(),
    val justGoals: Set<String> = emptySet(),
    val coins: Long = 0L,
    val care: String? = null,
    val chapter: Int? = null,
) {
    val hasCoins: Boolean get() = coins > 0L
}

/**
 * Wave 2: the AsaHome life state owned by Kotlin (mood, guests, HUD flags, photo index, care,
 * rotating daily tasks, weekly story, keepsakes, extra goals, monthly memory book). Schema v16 is
 * frozen, so this is a JSON file (atomic writes); coins still go only through the wallet ledger
 * via [grant] with idempotency keys, so a crash or a replay never pays twice.
 */
class AsaHomeLife(
    private val store: AsaHomeLifeStore,
    private val time: TimeEnvironment,
    /** Wallet-ledger grant (idempotent by key). Returns true only when a new row was written. */
    private val grant: suspend (userId: String, key: String, amount: Long, sourceId: String) -> Boolean = { _, _, _, _ -> false },
    /** Ledger lookup, so a task already paid on an older build is shown as done. */
    private val granted: suspend (key: String) -> Boolean = { false },
    /** Bond level for (userId, care points); must not call back into this class (its lock is held). */
    private val bondLevel: suspend (userId: String, carePoints: Int) -> Int = { _, _ -> 1 },
) {
    private val lock = Mutex()
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }
    private var file: LifeFile? = null

    // ------------------------------------------------------------------ persistence

    private fun load(): LifeFile {
        file?.let { return it }
        val text = runCatching { store.read() }.getOrNull()
        val parsed = text?.let { runCatching { json.decodeFromString(LifeFile.serializer(), it) }.getOrNull() } ?: LifeFile()
        file = parsed
        return parsed
    }

    private fun state(userId: String): LifeState = load().users[userId] ?: LifeState()

    private fun save(userId: String, s: LifeState) {
        val next = load().copy(users = load().users + (userId to prune(s)))
        store.write(json.encodeToString(LifeFile.serializer(), next))
        file = next
    }

    private fun prune(s: LifeState): LifeState {
        val keep = today().minus(DatePeriod(days = 14)).toString()
        return s.copy(
            mood = s.mood.filterKeys { it.startsWith("_") || it >= keep },
            events = s.events.filterKeys { it >= keep },
            tasksDone = s.tasksDone.filterKeys { it >= keep },
            careBondDay = s.careBondDay.filterKeys { it >= keep },
            photos = s.photos.takeLast(MAX_PHOTOS),
            quest = s.quest.entries.sortedBy { it.key }.takeLast(8).associate { it.key to it.value },
        )
    }

    suspend fun carePoints(userId: String): Int = lock.withLock { state(userId).carePoints }

    suspend fun flag(userId: String, key: String): Boolean = lock.withLock { state(userId).flags[key] == true }

    /** Wave 3: read-only summary for the home-screen widget and visit invites. Never writes. */
    suspend fun glance(userId: String): LifeGlance = lock.withLock {
        val s = state(userId)
        val date = today()
        val tasks = tasksFor(userId, date)
        LifeGlance(
            tasksDone = tasks.count { taskDone(userId, s, date, it.id) },
            tasksTotal = tasks.size,
            visitedToday = "visit" in (s.events[date.toString()] ?: emptyList()),
            invites = s.flags["invites"] == true,
            storyReady = canReadChapter(s),
        )
    }

    suspend fun didToday(userId: String, event: String): Boolean = lock.withLock {
        event in (state(userId).events[today().toString()] ?: emptyList())
    }

    // ------------------------------------------------------------------ clock helpers

    private fun today(): LocalDate = time.snapshot().localDate
    private fun nowMs(): Long = time.snapshot().instant.toEpochMilliseconds()
    private fun hour(): Int = time.snapshot().let { it.instant.toLocalDateTime(it.zone).hour }
    private fun month(d: LocalDate = today()): String = d.toString().substring(0, 7)

    // ------------------------------------------------------------------ daily tasks

    fun tasksFor(userId: String, date: LocalDate): List<AsaHomeLifeContent.Task> {
        val rest = AsaHomeLifeContent.TASKS.filter { it.id != AsaHomeLifeContent.TASK_VISIT }.toMutableList()
        rest.shuffle(Random(seedOf("$userId|$date")))
        return listOf(AsaHomeLifeContent.TASKS.first { it.id == AsaHomeLifeContent.TASK_VISIT }) + rest.take(TASKS_PER_DAY - 1)
    }

    private suspend fun taskDone(userId: String, s: LifeState, date: LocalDate, id: String): Boolean =
        id in (s.tasksDone[date.toString()] ?: emptyList()) || granted(taskKey(userId, date.toString(), id))

    /** Records [event] for today and pays the matching task of today's set once (ledger key). */
    private suspend fun onEvent(userId: String, s0: LifeState, event: String): Pair<LifeState, LifeResult> {
        val date = today()
        val d = date.toString()
        var s = s0
        val todays = s.events[d] ?: emptyList()
        if (event !in todays) s = s.copy(events = s.events + (d to (todays + event)))
        var coins = 0L
        val just = mutableSetOf<String>()
        for (task in tasksFor(userId, date)) {
            if (task.event != event || taskDone(userId, s, date, task.id)) continue
            if (grant(userId, taskKey(userId, d, task.id), task.reward, "task_${task.id}")) coins += task.reward
            just += task.id
            s = s.copy(tasksDone = s.tasksDone + (d to ((s.tasksDone[d] ?: emptyList()) + task.id)))
        }
        if (event == "visit" && "visit" !in todays) s = bumpMonth(s) { it.copy(visits = it.visits + 1) }
        if (event == "water" && "water" !in todays) s = s.copy(waterDays = s.waterDays + 1)
        return s to LifeResult(justTasks = just, coins = coins)
    }

    suspend fun event(userId: String, event: String): LifeResult = lock.withLock {
        val (s1, r) = onEvent(userId, state(userId), event)
        val (s2, k, g) = awards(userId, s1)
        save(userId, s2)
        r.copy(justKeepsakes = k, justGoals = g)
    }

    // ------------------------------------------------------------------ care menu

    fun cooldownLeftS(s: LifeState, id: String): Long {
        val def = AsaHomeLifeContent.CARE.firstOrNull { it.id == id } ?: return 0L
        val last = s.careLast[id] ?: return 0L
        val left = last + def.cooldownMin * 60_000L - nowMs()
        return if (left > 0L) (left + 999L) / 1000L else 0L
    }

    /** One care moment. Cooldown only hides the reward: no penalty, no lost points, ever. */
    suspend fun care(userId: String, id: String, raining: Boolean = false): LifeResult = lock.withLock {
        AsaHomeLifeContent.CARE.firstOrNull { it.id == id } ?: return@withLock LifeResult(accepted = false, reason = "unknown_care")
        var s = state(userId)
        if (cooldownLeftS(s, id) > 0L) return@withLock LifeResult(accepted = false, reason = "cooldown", care = id)
        val d = today().toString()
        val bondToday = s.careBondDay[d] ?: 0
        val point = if (bondToday < AsaHomeLifeContent.CARE_BOND_PER_DAY) 1 else 0
        s = s.copy(
            careLast = s.careLast + (id to nowMs()),
            careCount = s.careCount + (id to (s.careCount[id] ?: 0) + 1),
            careBondDay = s.careBondDay + (d to bondToday + point),
            carePoints = s.carePoints + point,
        )
        s = bumpMonth(s) { it.copy(care = it.care + 1) }
        val (s1, r) = onEvent(userId, s, "care_$id")
        s = s1
        if (raining) s = withKeepsake(s, "rain_drop")
        if (id == "sit" && (hour() >= 19 || hour() < 5)) s = withKeepsake(s, "night_star")
        val before = state(userId).keepsakes.keys
        val (s2, k, g) = awards(userId, s)
        save(userId, s2)
        r.copy(care = id, justKeepsakes = k + (s2.keepsakes.keys - before - k), justGoals = g)
    }

    // ------------------------------------------------------------------ weekly story

    fun isoWeek(d: LocalDate): String {
        val thursday = d.plus(DatePeriod(days = 4 - d.dayOfWeek.isoDayNumber))
        val week = (thursday.dayOfYear - 1) / 7 + 1
        return "${thursday.year}-W${week.toString().padStart(2, '0')}"
    }

    private fun storyFor(week: String): AsaHomeLifeContent.Story {
        val n = week.substringAfter("-W").toIntOrNull() ?: 1
        return AsaHomeLifeContent.STORIES[n % AsaHomeLifeContent.STORIES.size]
    }

    private fun questOf(s: LifeState, week: String): LifeQuestWeek = s.quest[week] ?: LifeQuestWeek(storyFor(week).id)

    /** Care moments + tasks done today (visit excluded): each one opens one more chapter, at most 2 a day. */
    private fun questAllowance(s: LifeState, d: String): Int =
        (s.events[d] ?: emptyList()).count { it != "visit" && it != "story" }

    fun canReadChapter(s: LifeState): Boolean {
        val d = today().toString()
        val q = questOf(s, isoWeek(today()))
        val readToday = q.perDay[d] ?: 0
        return q.read < AsaHomeLifeContent.QUEST_CHAPTERS && readToday < AsaHomeLifeContent.QUEST_PER_DAY && questAllowance(s, d) > readToday
    }

    /** Reads the next chapter. Chapter 7 pays 60 coins once per ISO week (Kotlin-owned ledger key). */
    suspend fun readChapter(userId: String): LifeResult = lock.withLock {
        var s = state(userId)
        if (!canReadChapter(s)) return@withLock LifeResult(accepted = false, reason = "locked")
        val d = today().toString()
        val week = isoWeek(today())
        var q = questOf(s, week)
        q = q.copy(read = q.read + 1, perDay = q.perDay + (d to (q.perDay[d] ?: 0) + 1))
        var coins = 0L
        if (q.read >= AsaHomeLifeContent.QUEST_CHAPTERS && !q.rewarded) {
            if (grant(userId, questKey(userId, week), AsaHomeLifeContent.QUEST_REWARD, "weekly_story_${q.story}")) coins += AsaHomeLifeContent.QUEST_REWARD
            q = q.copy(rewarded = true)
            s = withKeepsake(s, AsaHomeLifeContent.STORIES.first { it.id == q.story }.keepsake)
            s = s.copy(storiesDone = s.storiesDone + 1)
            s = bumpMonth(s) { it.copy(stories = it.stories + 1) }
        }
        s = s.copy(quest = s.quest + (week to q))
        val (s1, r) = onEvent(userId, s, "story")
        val before = state(userId).keepsakes.keys
        val (s2, k, g) = awards(userId, s1)
        save(userId, s2)
        r.copy(coins = r.coins + coins, chapter = q.read, justKeepsakes = k + (s2.keepsakes.keys - before - k), justGoals = g)
    }

    // ------------------------------------------------------------------ engine-local data moved here

    /**
     * `LOCAL_SET` from the engine: mood (date -> mood, "" clears), guests (kind -> first date),
     * flags (HUD one-time hints), photos (id -> date, kind). Engine caches stay as an offline copy.
     */
    suspend fun localSet(userId: String, section: String, key: String, value: String): LifeResult = lock.withLock {
        var s = state(userId)
        var event: String? = null
        when (section) {
            "mood" -> {
                // A5 promise: no score, no coins, nothing unlocks from a mood. Stored only.
                s = s.copy(mood = if (value.isEmpty()) s.mood - key else s.mood + (key to value))
            }
            "guests" -> {
                val first = !s.guests.containsKey(key)
                if (first) s = s.copy(guests = s.guests + (key to value.ifEmpty { today().toString() }))
                if (value != "import") {
                    s = s.copy(guestVisits = s.guestVisits + (key to (s.guestVisits[key] ?: 0) + 1))
                    s = bumpMonth(s) { it.copy(guests = it.guests + 1) }
                    event = "guest"
                }
                when (key) {
                    "cat" -> s = withKeepsake(s, "cat_bell")
                    "rabbit" -> s = withKeepsake(s, "rabbit_clover")
                    "bird" -> s = withKeepsake(s, "bird_feather")
                }
            }
            "flags" -> s = s.copy(flags = s.flags + (key to (value == "true" || value == "1")))
            "photos" -> if (s.photos.none { it.id == key }) {
                val parts = value.split('|')
                s = s.copy(photos = s.photos + LifePhoto(key, parts.getOrElse(0) { today().toString() }, parts.getOrElse(1) { "" }))
                if (!value.endsWith("|import")) {
                    s = bumpMonth(s) { it.copy(photos = it.photos + 1) }
                    event = "photo"
                }
            }
            else -> return@withLock LifeResult(accepted = false, reason = "unknown_section")
        }
        val before = state(userId).keepsakes.keys
        var r = LifeResult()
        if (event != null) {
            val (s1, er) = onEvent(userId, s, event)
            s = s1
            r = er
        }
        val (s2, k, g) = awards(userId, s)
        save(userId, s2)
        r.copy(justKeepsakes = k + (s2.keepsakes.keys - before - k), justGoals = g)
    }

    suspend fun setShelf(userId: String, ids: List<String>): LifeResult = lock.withLock {
        val s = state(userId)
        val keep = ids.distinct().filter { it in s.keepsakes }.take(AsaHomeLifeContent.SHELF_SLOTS)
        save(userId, s.copy(shelf = keep))
        LifeResult()
    }

    /** Opening a month's memory book page (the first one ever gives the "memory book" keepsake). */
    suspend fun openMemory(userId: String, month: String): LifeResult = lock.withLock {
        var s = state(userId)
        val m = s.months[month] ?: return@withLock LifeResult(accepted = false, reason = "empty")
        s = s.copy(months = s.months + (month to m.copy(opened = true)))
        s = withKeepsake(s, "memory_book")
        val before = state(userId).keepsakes.keys
        val (s2, k, g) = awards(userId, s)
        save(userId, s2)
        LifeResult(justKeepsakes = k + (s2.keepsakes.keys - before - k), justGoals = g)
    }

    // ------------------------------------------------------------------ keepsakes + goals

    private fun withKeepsake(s: LifeState, id: String): LifeState {
        if (s.keepsakes.containsKey(id) || AsaHomeLifeContent.KEEPSAKES.none { it.id == id }) return s
        val shelf = if (s.shelf.size < AsaHomeLifeContent.SHELF_SLOTS) s.shelf + id else s.shelf
        val next = s.copy(keepsakes = s.keepsakes + (id to today().toString()), shelf = shelf)
        return bumpMonth(next) { it.copy(keepsakes = it.keepsakes + id) }
    }

    private suspend fun awards(userId: String, s0: LifeState): Triple<LifeState, Set<String>, Set<String>> {
        var s = s0
        val had = s0.keepsakes.keys
        val c = s.careCount
        if ((c["tea"] ?: 0) >= 10) s = withKeepsake(s, "tea_tin")
        if ((c["cook"] ?: 0) >= 5) s = withKeepsake(s, "wood_spoon")
        if ((c["teddy"] ?: 0) >= 10) s = withKeepsake(s, "teddy_ribbon")
        if ((c["read"] ?: 0) >= 10) s = withKeepsake(s, "bookmark")
        if ((c["sit"] ?: 0) >= 10) s = withKeepsake(s, "cushion")
        if (s.photos.size >= 10) s = withKeepsake(s, "photo_frame")
        if (s.waterDays >= 7) s = withKeepsake(s, "sprout")
        if (bondLevel(userId, s.carePoints) >= 7) s = withKeepsake(s, "star_jar")
        val care = c.values.sum()
        val goals = mutableMapOf<String, Boolean>(
            "care_10" to (care >= 10), "care_50" to (care >= 50), "care_100" to (care >= 100),
            "tea_25" to ((c["tea"] ?: 0) >= 25), "cook_15" to ((c["cook"] ?: 0) >= 15),
            "read_25" to ((c["read"] ?: 0) >= 25), "sit_25" to ((c["sit"] ?: 0) >= 25),
            "photo_25" to (s.months.values.sumOf { it.photos } >= 25 || s.photos.size >= 25),
            "guests_all" to (s.guests.keys.containsAll(listOf("cat", "rabbit", "bird"))),
            "keepsake_8" to (s.keepsakes.size >= 8),
            "keepsake_all" to (s.keepsakes.size >= AsaHomeLifeContent.KEEPSAKES.size),
            "story_1" to (s.storiesDone >= 1), "story_4" to (s.storiesDone >= 4),
            "visit_30" to (s.months.values.sumOf { it.visits } >= 30),
            "memory_3" to (s.months.values.count { it.opened } >= 3),
        )
        val newGoals = mutableSetOf<String>()
        for ((id, ok) in goals) {
            if (ok && !s.goals.containsKey(id)) {
                s = s.copy(goals = s.goals + (id to today().toString()))
                newGoals += id
            }
        }
        return Triple(s, s.keepsakes.keys - had, newGoals)
    }

    private fun bumpMonth(s: LifeState, f: (LifeMonth) -> LifeMonth): LifeState {
        val m = month()
        return s.copy(months = s.months + (m to f(s.months[m] ?: LifeMonth())))
    }

    // ------------------------------------------------------------------ snapshot for the engine

    suspend fun snapshot(userId: String): JsonObject = lock.withLock {
        val s = state(userId)
        val date = today()
        val week = isoWeek(date)
        val q = questOf(s, week)
        val story = AsaHomeLifeContent.STORIES.first { it.id == q.story }
        buildJsonObject {
            put("date", date.toString())
            put("mood", JsonObject(s.mood.mapValues { JsonPrimitive(it.value) }))
            put("guests", JsonObject(s.guests.mapValues { JsonPrimitive(it.value) }))
            put("guestVisits", JsonObject(s.guestVisits.mapValues { JsonPrimitive(it.value) }))
            put("flags", JsonObject(s.flags.mapValues { JsonPrimitive(it.value) }))
            put("photos", buildJsonArray {
                s.photos.forEach { p -> add(buildJsonObject { put("id", p.id); put("date", p.date); put("kind", p.kind) }) }
            })
            put("care", buildJsonArray {
                AsaHomeLifeContent.CARE.forEach { c ->
                    add(buildJsonObject {
                        put("id", c.id); put("name", c.name); put("nameEn", c.nameEn); put("pose", c.pose)
                        put("cooldownLeftS", cooldownLeftS(s, c.id)); put("count", s.careCount[c.id] ?: 0)
                    })
                }
            })
            put("carePoints", s.carePoints)
            put("careBondLeftToday", (AsaHomeLifeContent.CARE_BOND_PER_DAY - (s.careBondDay[date.toString()] ?: 0)).coerceAtLeast(0))
            put("tasks", buildJsonArray {
                tasksFor(userId, date).forEach { t ->
                    add(buildJsonObject {
                        put("id", t.id); put("name", t.name); put("nameEn", t.nameEn); put("reward", t.reward)
                        put("done", taskDone(userId, s, date, t.id))
                    })
                }
            })
            put("quest", buildJsonObject {
                put("week", week); put("story", story.id); put("name", story.name); put("nameEn", story.nameEn)
                put("read", q.read); put("total", AsaHomeLifeContent.QUEST_CHAPTERS); put("reward", AsaHomeLifeContent.QUEST_REWARD)
                put("rewarded", q.rewarded); put("canRead", canReadChapter(s)); put("keepsake", story.keepsake)
                put("chapters", buildJsonArray {
                    story.chapters.take(q.read).forEach { ch ->
                        add(buildJsonObject { put("title", ch.title); put("titleEn", ch.titleEn); put("text", ch.text); put("textEn", ch.textEn) })
                    }
                })
            })
            put("keepsakes", buildJsonArray {
                AsaHomeLifeContent.KEEPSAKES.forEach { k ->
                    add(buildJsonObject {
                        put("id", k.id); put("name", k.name); put("nameEn", k.nameEn); put("hint", k.hint); put("hintEn", k.hintEn)
                        s.keepsakes[k.id]?.let { put("date", it) }
                    })
                }
            })
            put("shelf", buildJsonArray { s.shelf.forEach { add(JsonPrimitive(it)) } })
            put("goals", buildJsonArray {
                AsaHomeLifeContent.GOALS.forEach { g ->
                    add(buildJsonObject { put("id", g.id); put("name", g.name); put("nameEn", g.nameEn); s.goals[g.id]?.let { put("date", it) } })
                }
            })
            put("memory", buildJsonArray {
                s.months.entries.sortedByDescending { it.key }.take(6).forEach { (m, v) ->
                    add(buildJsonObject {
                        put("month", m); put("visits", v.visits); put("care", v.care); put("photos", v.photos); put("guests", v.guests)
                        put("stories", v.stories); put("opened", v.opened)
                        put("keepsakes", buildJsonArray { v.keepsakes.forEach { add(JsonPrimitive(it)) } })
                    })
                }
            })
        }
    }

    companion object {
        const val TASKS_PER_DAY = 3
        const val MAX_PHOTOS = 300
        fun taskKey(userId: String, date: String, id: String) = "asahome:daily_task:$userId:$id:$date"
        fun questKey(userId: String, isoWeek: String) = "asahome:weekly_story:$userId:$isoWeek"

        private fun seedOf(s: String): Int {
            var h = 0x811C9DC5.toInt()
            for (ch in s) {
                h = h xor ch.code
                h *= 0x01000193
            }
            return h
        }

        fun resultJson(r: LifeResult): JsonObject = buildJsonObject {
            put("accepted", r.accepted)
            r.reason?.let { put("reason", it) }
            r.care?.let { put("care", it) }
            r.chapter?.let { put("chapter", it) }
            put("coins", r.coins)
            put("justTasks", buildJsonArray { r.justTasks.forEach { add(JsonPrimitive(it)) } })
            put("justKeepsakes", buildJsonArray { r.justKeepsakes.forEach { add(JsonPrimitive(it)) } })
            put("justGoals", buildJsonArray { r.justGoals.forEach { add(JsonPrimitive(it)) } })
        }
    }
}
