package io.github.tavantuan24.asalife.asahome.life

import io.github.tavantuan24.asalife.domain.time.TimeEnvironment
import kotlin.random.Random
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.coroutineContext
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
    /** Review r2: the last good write (life.json.bak). */
    fun readBackup(): String? = null
    /** Review r2: move an unreadable file aside (life.json.corrupt-<ts>) so it is never overwritten. */
    fun quarantine(): Unit = Unit
}

class InMemoryAsaHomeLifeStore(var text: String? = null) : AsaHomeLifeStore {
    var writes = 0
    var backup: String? = null
    var quarantined: String? = null
    override fun read(): String? = text
    override fun write(text: String) {
        this.text = text
        backup = text
        writes++
    }
    override fun readBackup(): String? = backup
    override fun quarantine() {
        quarantined = text
        text = null
    }
}

@Serializable
data class LifePhoto(val id: String, val date: String, val kind: String = "")

@Serializable
data class LifeQuestWeek(val story: String, val read: Int = 0, val perDay: Map<String, Int> = emptyMap(), val rewarded: Boolean = false)

/** Review r2: chapter progress per story (not per ISO week). */
@Serializable
data class LifeStory(val read: Int = 0, val rewarded: Boolean = false, val doneDate: String = "", val cycle: Int = 0,
    // review round L: the season key this cycle opened in (cycle 3+: once a season) and a short arc told in its slot
    val season: String = "", val arc: String = "")

@Serializable
data class LifeAway(val kind: String, val date: String, val shown: Boolean = false)

@Serializable
data class LifeGift(val kind: String, val milestone: Int, val coins: Long, val opened: Boolean = false)

@Serializable
data class LifeOp(val id: String, val result: String)

/** Review r4: a souvenir a special guest visit brought. */
@Serializable
data class LifeSouvenir(val kind: String, val id: String, val date: String)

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
    /** Review round E: a real cat visit is waiting today (same deterministic roll as [AsaHomeLife.arrive]). */
    val catVisiting: Boolean = false,
    val raining: Boolean = false,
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
    // review r2
    val stories: Map<String, LifeStory> = emptyMap(),
    val storyId: String = "",
    val storyDay: Map<String, Int> = emptyMap(),
    val ops: List<LifeOp> = emptyList(),
    val lastSeenMs: Long = 0L,
    val away: List<LifeAway> = emptyList(),
    val awayDay: Map<String, String> = emptyMap(),
    val petCount: Map<String, Int> = emptyMap(),
    val gifts: List<LifeGift> = emptyList(),
    val returnCards: Map<String, List<String>> = emptyMap(),
    val pages: Map<String, String> = emptyMap(),
    val season: Int = 0,
    val seasonLines: Map<String, String> = emptyMap(),
    val proposalsDay: Map<String, Int> = emptyMap(),
    val wishDone: Map<String, String> = emptyMap(),
    // review r3
    val taskSet: Map<String, List<String>> = emptyMap(),     // date -> today's task ids (room-filtered, stable)
    val lineBag: Map<String, List<Int>> = emptyMap(),        // pool key -> special lines already said
    // review r4
    val visitDay: Map<String, Int> = emptyMap(),             // "kind|date" -> visits that counted today
    val souvenirs: List<LifeSouvenir> = emptyList(),
    val wishSet: Map<String, String> = emptyMap(),           // date -> today's wish id (room + weather filtered)
    val seasonPools: List<String> = emptyList(),             // unlocked season line pools
    // review round E
    val storyRelease: String = "",                           // the next story opens on this date (ISO Monday)
    val lastPurchase: String = "",                           // "furnitureId|name|date"
    val lastGuest: String = "",                              // "kind|date"
    val lastVisitDate: String = "",
    val daysAway: Int = 0,                                   // days since the previous visit (at today's first arrive)
    val callbacks: Map<String, String> = emptyMap(),         // date -> "id|rendered line"
    val talkSeen: List<String> = emptyList(),
    val guestNames: Map<String, String> = emptyMap(),
    val nap: String = "",                                    // "kind|date|untilMs": the guaranteed live meeting
    val saving: String = "",                                 // "furnitureId|name|price": saving for it together
    val lastLures: List<String> = emptyList(),
    // review round F
    val prefs: Map<String, Int> = emptyMap(),                 // talkId (or "read_book") -> reply / book index
    val storyChoice: Map<String, Int> = emptyMap(),           // storyId -> picked option
    val guestLast: Map<String, String> = emptyMap(),          // kind -> last visit date (least recently seen draw)
    val streak: Int = 0,                                      // days in a row with a visit
    val seasonEvents: Map<String, String> = emptyMap(),       // seasonal event id -> first date seen
    val questPaid2: Map<String, Boolean> = emptyMap(),        // ISO week -> the second story's half reward paid
    // review round G
    val storyFinished: Map<String, String> = emptyMap(),      // storyId -> date finished (choice callback)
    val xmasDays: Map<String, List<String>> = emptyMap(),     // "xmas|year" -> dates visited in the window
    val tasteGift: Map<String, String> = emptyMap(),          // kind -> ISO week its taste gift was left
    val weeklyGift: Map<String, Boolean> = emptyMap(),        // ISO week -> weekend gift given
    // review round H
    val seenVisits: List<String> = emptyList(),               // "date|kind" visits the player saw live (14 days)
    val favDay: Map<String, Int> = emptyMap(),                // date -> right treats counted today
    val favWeek: Map<String, Int> = emptyMap(),               // ISO week -> right treats
    val guestTalks: List<String> = emptyList(),               // kinds whose talk "Ngồi cạnh bé" opened
    val guestPlays: Map<String, Int> = emptyMap(),            // kind -> 3 s plays
    val playGreatDay: Map<String, String> = emptyMap(),       // review round I: kind -> last date a great play counted
    val playGreats: Map<String, Int> = emptyMap(),
    val playDay: Map<String, Int> = emptyMap(),               // review round I T5: "date|kind" -> plays that day
    val weekCare: Map<String, Int> = emptyMap(),              // ISO week -> care moments (recap)
    val weekChapters: Map<String, Int> = emptyMap(),          // ISO week -> chapters read (recap)
    // review round I G5: the weekly goal across systems
    val weekPick: Map<String, String> = emptyMap(),           // ISO week -> goal id the player picked
    val weekCounts: Map<String, Int> = emptyMap(),            // "week|metric" -> count (tea_perfect, decorate)
    val weekMarks: List<String> = emptyList(),                // "week|read|date", "week|photo|kind"
    val weekDone: Map<String, String> = emptyMap(),           // ISO week -> set piece granted ("" = stamp only)
    // review round J
    val tetDays: Map<String, List<String>> = emptyMap(),      // "tet|year" -> dates a fruit went on the tray
    val tetVase: Map<String, String> = emptyMap(),            // year -> "x,y" cell where the player put the mai vase
    val tetLixi: Map<String, Int> = emptyMap(),               // year -> envelope picked
    val tetChoice: Map<String, Int> = emptyMap(),             // year -> the Tết chapter's choice
    val projectPoints: Map<String, Int> = emptyMap(),         // "yyyy-MM" -> project points
    val projectDay: Map<String, Int> = emptyMap(),            // date -> project points that day (7 days)
    val projectDone: Map<String, String> = emptyMap(),        // "yyyy-MM" -> date completed
    val projectFinale: Map<String, String> = emptyMap(),      // review round N P1 3: "yyyy-MM" -> date the finish moment played
    val momentDates: Map<String, String> = emptyMap(),        // "kind|step" (1..3) -> date that album moment unlocked
    val weekGoal: Map<String, String> = emptyMap(),           // ISO week -> metric of the goal completed (stamp name)
    val perfectCount: Map<String, Int> = emptyMap(),          // care -> perfect results
    val cookStreak: String = "",                              // "lastDate|run" of perfect cooks on consecutive days
    val dishes: List<String> = emptyList(),                   // dishes Asa learned
    val rainSeen: List<String> = emptyList(),                 // "date|cat" / "date|frog": rain bonus moments
    val fed: List<String> = emptyList(),                      // "date|kind" a treat was given (guest bar state, 7 days)
    val stays: Map<String, String> = emptyMap(),              // review round J T3: kind -> "stayId|startMs" of the live stay
    // review round K
    val projectSlots: List<String> = emptyList(),             // "date|hour" work slots Asa already did (7 days)
    val storyFirst: Map<String, String> = emptyMap(),         // story id -> the date it was first finished (epilogue titles)
    val playPayoffs: List<String> = emptyList(),              // "kind|level" play-level payoffs given
    val playStreaks: List<String> = emptyList(),              // "date|kind" a 3-round streak was paid
    // review round L
    val projectAway: String = "",                             // "date|slots" credited on open while the player was away
    val epilogueFrozen: Map<String, List<String>> = emptyMap(), // "story|cycle" -> [date, title, titleEn, text] fixed at unlock
    val arcsSeason: Map<String, String> = emptyMap(),          // arc id -> the season key it was last told in
    // review round M
    val projectSince: String = "",                            // first day Asa had a project (yesterday's slots count from here)
    val treatTries: List<String> = emptyList(),               // "date|kind": the riddle's second try was given
    // review round Q GAME P2: date -> "kind|line" of that day's today-beat (yesterday's kind is avoided)
    val todayBeats: Map<String, String> = emptyMap(),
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
    // review r2
    val moment: String? = null,          // normal | special | secret
    val page: String? = null,            // a diary page unlocked now
    val line: String? = null,            // a rare prewritten line to say now
    val suggest: String? = null,         // an available care when this one waits
    val gift: LifeGift? = null,          // a guest milestone gift appeared (or was opened)
    val away: List<String> = emptyList(),
    val season: Int? = null,
    val wish: String? = null,
    val replayed: Boolean = false,
    val souvenir: String? = null,        // review r4: a special visit brought this souvenir id
    val seasonPool: String? = null,      // review r4: a season level unlocked this line pool
    val story: List<String> = emptyList(), // review round E: a guest milestone's 3-line mini-story
    val talk: String? = null,            // review round E: Asa's answer in a sit exchange
    val kind: String? = null,            // review round H: what a LOCAL_SET did (xmas_hang, xmas_star, treat_fav, treat, guest_sit, guest_play)
    val project: String? = null,         // review round J: "stage:<n>" or "done" when Asa's monthly project moved
    val big: Boolean = false,            // review round J: a big win (Asa plays delight)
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
    /** Review r2: total bond points for (userId, care points), for season levels after level 7. Same lock rule. */
    private val bondPoints: suspend (userId: String, carePoints: Int) -> Int = { _, c -> c },
    private val log: (String) -> Unit = {},
    /** Review round I G5: a free furniture grant (idempotent by grant id); must not call back into this class. */
    private val grantFurniture: suspend (userId: String, grantId: String, furnitureId: String) -> Boolean = { _, _, _ -> false },
) {
    private val lock = Mutex()
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }
    private var file: LifeFile? = null

    // ------------------------------------------------------------------ persistence

    /**
     * True while the file could not be read at all (I/O error): nothing is written over it.
     * Review r3: no longer for the whole session. The read is retried (bounded) at most every
     * [READ_RETRY_MS] at the start of the next action; a good read reloads the file and unblocks.
     * The engine sees it as `storage: "blocked"` in the snapshot.
     */
    var writesBlocked = false
        private set
    private var lastReadTryMs = 0L
    /** Review r3: inside [applyOnce] the action's saves only update memory; one write at the end. */
    private var batch = 0

    private fun decode(text: String?): LifeFile? =
        text?.let { runCatching { json.decodeFromString(LifeFile.serializer(), it) }.getOrNull() }

    /** Up to [READ_TRIES] attempts: a transient I/O error does not block anything. */
    private fun readWithRetry(): Result<String?> {
        var last: Result<String?> = Result.failure(IllegalStateException("not read"))
        repeat(READ_TRIES) {
            last = runCatching { store.read() }
            if (last.isSuccess) return last
        }
        return last
    }

    private fun load(): LifeFile {
        file?.let { return it }
        lastReadTryMs = nowMs()
        val read = readWithRetry()
        if (read.isFailure) {
            log("life: read failed $READ_TRIES times, writes paused until a read works (${read.exceptionOrNull()?.message})")
            writesBlocked = true
            val empty = decode(runCatching { store.readBackup() }.getOrNull()) ?: LifeFile()
            file = empty
            return empty
        }
        val text = read.getOrNull()
        var parsed = decode(text)
        if (parsed == null && text != null) {
            // Garbage on disk: keep it aside (never overwrite it) and fall back to the last good write.
            log("life: life.json unreadable, moved aside")
            runCatching { store.quarantine() }
            parsed = decode(runCatching { store.readBackup() }.getOrNull())
        } else if (text == null) {
            // Review r3: the main file is missing (e.g. a crash between renames): use the backup.
            parsed = decode(runCatching { store.readBackup() }.getOrNull())
            if (parsed != null) log("life: life.json missing, restored from the backup")
        }
        val out = parsed ?: LifeFile()
        file = out
        return out
    }

    /** Review r3: while blocked, retry the read (bounded, rate limited); a good read reloads and unblocks. */
    private fun refreshIfBlocked() {
        if (!writesBlocked || nowMs() - lastReadTryMs < READ_RETRY_MS) return
        lastReadTryMs = nowMs()
        val read = readWithRetry()
        if (read.isFailure) return
        val text = read.getOrNull()
        val parsed = decode(text) ?: if (text == null) decode(runCatching { store.readBackup() }.getOrNull()) else null
        if (parsed == null && text != null) return   // garbage: stay blocked, never overwrite it
        file = parsed ?: LifeFile()
        writesBlocked = false
        log("life: storage readable again, writes resumed")
    }

    private class LockOwner(val life: AsaHomeLife) : AbstractCoroutineContextElement(Key) {
        companion object Key : CoroutineContext.Key<LockOwner>
    }

    /** The life lock, re-entrant for the same coroutine (so [applyOnce] can wrap a public action). */
    private suspend fun <T> locked(block: suspend () -> T): T {
        if (coroutineContext[LockOwner]?.life === this) return block()
        return lock.withLock {
            withContext(LockOwner(this)) {
                refreshIfBlocked()
                block()
            }
        }
    }

    private fun state(userId: String): LifeState = migrate(load().users[userId] ?: LifeState())

    /** Old builds kept story progress per ISO week; carry the latest week into the per-story map once. */
    private fun migrate(s: LifeState): LifeState {
        if (s.storyId.isNotEmpty()) return s
        val last = s.quest.entries.maxByOrNull { it.key }?.value
            ?: return s.copy(storyId = AsaHomeLifeContent.STORIES.first().id)
        val stories = s.stories + (last.story to LifeStory(read = last.read, rewarded = last.rewarded))
        val sd = last.perDay
        var m = s.copy(stories = stories, storyId = last.story, storyDay = s.storyDay + sd)
        if (last.read >= AsaHomeLifeContent.QUEST_CHAPTERS) m = m.copy(storyId = nextStory(m, last.story).first, stories = nextStory(m, last.story).second)
        return m
    }

    private fun save(userId: String, s: LifeState) {
        val stamped = stampTodayBeat(s, today())
        val base = load()
        val next = base.copy(users = base.users + (userId to prune(stamped.copy(lastSeenMs = nowMs()))))
        file = next
        if (batch > 0 || writesBlocked) return
        store.write(json.encodeToString(LifeFile.serializer(), next))
    }

    /**
     * Review round S GAME P2 4: the "today" beat's callbacks to what the player already did (one place for the
     * stamp and the snapshot): the perfect tea, and the last story night NAMING the story (and the chapter she
     * was on), each in three wordings rotated by the date.
     */
    private fun beatExtras(s: LifeState, date: kotlinx.datetime.LocalDate): List<AsaHomeLifeRoundO.Today> = buildList {
        val ds = date.toString()
        val v = date.toEpochDays().mod(3)
        if ((s.perfectCount["tea"] ?: 0) > 0) add(AsaHomeLifeRoundO.Today("tea",
            listOf("Asa nhớ ấm trà nhài pha trọn vẹn lần trước, hương còn thơm trong bếp.", "Ấm trà nhài hôm bạn pha trọn vẹn, Asa vẫn còn nhớ vị ngọt hậu.", "Asa lau lại tách trà nhỏ, nhớ lần bạn pha trà thật khéo.")[v],
            listOf("Asa remembers the perfect jasmine tea; its scent still lingers in the kitchen.", "Asa still remembers the sweet finish of the jasmine tea you brewed so well.", "Asa wipes the little teacup, remembering the time you brewed the tea so well.")[v]))
        s.storyDay.filter { it.key < ds && it.value > 0 }.keys.maxOrNull()?.let { sd ->
            val dm = sd.substringAfter('-').split('-').let { "${it.getOrElse(1) { "" }}/${it.getOrElse(0) { "" }}" }
            val sid = lastReadStoryId(s)
            val story = AsaHomeLifeContent.STORIES.firstOrNull { it.id == sid }
            val st = s.stories[sid]
            val arc = arcOf(s, sid)
            val ch: Pair<String, String>? = st?.takeIf { it.read > 0 }?.let { r ->
                arc?.chapters?.getOrNull(r.read - 1)?.let { it.title to it.titleEn }
                    ?: if (r.cycle <= 1 && !epilogue(s, sid)) story?.chapters?.getOrNull(r.read - 1)?.let { it.title to it.titleEn } else null
            }
            val nm = arc?.name ?: story?.name
            val nmEn = arc?.nameEn ?: story?.nameEn
            if (nm == null || nmEn == null) {
                add(AsaHomeLifeRoundO.Today("story", "Asa nhớ buổi đọc truyện cùng bạn hôm $dm, nghĩ tới là thấy ấm lòng.", "Asa remembers reading together on $dm; it still feels warm."))
            } else if (ch == null) {
                add(AsaHomeLifeRoundO.Today("story",
                    listOf("Asa nhớ buổi đọc truyện \"$nm\" cùng bạn hôm $dm, nghĩ tới là thấy ấm lòng.", "Hôm $dm mình đọc \"$nm\" cùng nhau, Asa vẫn còn nhớ giọng đọc của bạn.", "Asa lật lại truyện \"$nm\", nhớ buổi đọc hôm $dm.")[v],
                    listOf("Asa remembers reading \"$nmEn\" with you on $dm; it still feels warm.", "On $dm you read \"$nmEn\" together; Asa still remembers your voice.", "Asa flips through \"$nmEn\", remembering the reading on $dm.")[v]))
            } else {
                add(AsaHomeLifeRoundO.Today("story",
                    listOf("Asa nhớ buổi đọc \"$nm\" hôm $dm, đoạn \"${ch.first}\" làm Asa nghĩ mãi.", "Hôm $dm mình đọc tới \"${ch.first}\" trong \"$nm\", Asa vẫn thấy ấm lòng.", "Asa lật lại \"$nm\", dừng ở \"${ch.first}\" như hôm $dm mình đọc.")[v],
                    listOf("Asa remembers reading \"$nmEn\" on $dm; the part \"${ch.second}\" stayed with her.", "On $dm you read up to \"${ch.second}\" in \"$nmEn\"; it still feels warm.", "Asa flips to \"$nmEn\" and stops at \"${ch.second}\", just like on $dm.")[v]))
            }
        }
    }

    /** The story the last story night was about: the current one once she has read in it, else the one finished last. */
    private fun lastReadStoryId(s: LifeState): String {
        val cur = currentStoryId(s)
        if ((s.stories[cur]?.read ?: 0) > 0) return cur
        return s.stories.filter { it.value.doneDate.isNotEmpty() }.maxByOrNull { it.value.doneDate }?.key ?: cur
    }

    /** Today's beat recorded on [s] (kind|line), so a restart still knows yesterday's kind. */
    private fun stampTodayBeat(s: LifeState, date: kotlinx.datetime.LocalDate): LifeState {
        val week = isoWeek(date)
        val (goal, have, _) = weeklyState(s, week)
        val yest = date.minus(DatePeriod(days = 1)).toString()
        val prev = s.todayBeats[yest] ?: ""
        val avoidKind = prev.substringBefore('|', "")
        val avoidLine = if ('|' in prev) prev.substringAfter('|') else ""
        val ds = date.toString()
        val extras = beatExtras(s, date)
        val t = AsaHomeLifeRoundO.todayBeat(date, s.guestLast, s.guestNames, s.photos, goal.name, goal.nameEn, have.coerceAtMost(goal.need), goal.need, avoidKind, avoidLine, extras)
        val rec = "${t.kind}|${t.line}"
        if (s.todayBeats[ds] == rec) return s
        val keep = date.minus(DatePeriod(days = 21)).toString()
        return s.copy(todayBeats = s.todayBeats.filterKeys { it >= keep } + (ds to rec))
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
            storyDay = s.storyDay.filterKeys { it >= keep },
            returnCards = s.returnCards.filterKeys { it >= keep },
            wishDone = s.wishDone.filterKeys { it >= keep },
            proposalsDay = s.proposalsDay.filterKeys { it >= keep },
            awayDay = s.awayDay,
            away = s.away.filter { it.date >= keep },
            ops = s.ops.takeLast(MAX_OPS),
            // Review r3: unopened gifts stay; only the last few opened ones are kept (dedupe history).
            gifts = s.gifts.filter { !it.opened } + s.gifts.filter { it.opened }.takeLast(12),
            taskSet = s.taskSet.filterKeys { it >= keep },
        )
    }

    suspend fun carePoints(userId: String): Int = locked { state(userId).carePoints }

    suspend fun flag(userId: String, key: String): Boolean = locked { state(userId).flags[key] == true }

    /** Wave 3: read-only summary for the home-screen widget and visit invites. Never writes. */
    suspend fun glance(userId: String): LifeGlance = locked {
        val s = state(userId)
        val date = today()
        val tasks = todaysTasks(userId, s, date)
        LifeGlance(
            tasksDone = tasks.count { taskDone(userId, s, date, it.id) },
            tasksTotal = tasks.size,
            visitedToday = "visit" in (s.events[date.toString()] ?: emptyList()),
            invites = s.flags["invites"] == true,
            storyReady = canReadChapter(s),
            catVisiting = catWaiting(userId, s, date),
            raining = AsaHomeLifeExtras.weatherFor(date.toString()) == AsaHomeLifeExtras.RAIN,
        )
    }

    suspend fun didToday(userId: String, event: String): Boolean = locked {
        event in (state(userId).events[today().toString()] ?: emptyList())
    }

    // ------------------------------------------------------------------ clock helpers

    private fun today(): LocalDate = time.snapshot().localDate
    private fun nowMs(): Long = time.snapshot().instant.toEpochMilliseconds()
    private fun hour(): Int = time.snapshot().let { it.instant.toLocalDateTime(it.zone).hour }
    private fun month(d: LocalDate = today()): String = d.toString().substring(0, 7)

    // ------------------------------------------------------------------ daily tasks

    /**
     * Today's tasks: "visit" + 2 more, seeded per user+date. Review r3: with [caps] (what the room
     * can do) and [hour], tasks the room cannot support are filtered out BEFORE the seeded shuffle
     * (no "cook" without a stove, no "guest" without a lure or at the wrong time); [keep] (tasks
     * already done today) stay in the set.
     */
    fun tasksFor(
        userId: String,
        date: LocalDate,
        caps: Set<String>? = null,
        hour: Int = 12,
        keep: List<String> = emptyList(),
        raining: Boolean = false,
        guestNow: Boolean? = null,
    ): List<AsaHomeLifeContent.Task> {
        // Review round F: the fixed first task is "notice" (a guest's trace or Asa's note), not "Ghé nhà".
        val visit = AsaHomeLifeContent.TASKS.first { it.id == AsaHomeLifeContent.TASK_FIRST }
        val kept = keep.mapNotNull { id -> AsaHomeLifeContent.TASKS.firstOrNull { it.id == id && it.id != visit.id } }
        val rest = AsaHomeLifeContent.TASKS
            .filter { it.id != visit.id && it !in kept }
            .filter { caps == null || AsaHomeLifeExtras.taskPossible(it.id, caps, hour, raining) }
            .filter { it.id != AsaHomeLifeContent.TASK_VISIT }
            // Review round F: the pet task only when a guest is really there (napping / visiting now)
            .filter { it.id != "guest" || guestNow != false }
            .toMutableList()
        rest.shuffle(Random(seedOf("$userId|$date")))
        return listOf(visit) + (kept + rest).take(TASKS_PER_DAY - 1)
    }

    /** Review r3: today's (room-filtered) task set, for the presence/widget summaries. */
    suspend fun tasksToday(userId: String, date: LocalDate): List<AsaHomeLifeContent.Task> = locked { todaysTasks(userId, state(userId), date) }

    /** The set fixed for [date] at the first arrive of the day (room-filtered), else the plain seeded set. */
    private fun todaysTasks(userId: String, s: LifeState, date: LocalDate): List<AsaHomeLifeContent.Task> {
        val ids = s.taskSet[date.toString()] ?: return tasksFor(userId, date)
        return ids.mapNotNull { id -> AsaHomeLifeContent.TASKS.firstOrNull { it.id == id } }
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
        for (task in todaysTasks(userId, s, date)) {
            if (task.event != event || taskDone(userId, s, date, task.id)) continue
            if (grant(userId, taskKey(userId, d, task.id), task.reward, "task_${task.id}")) coins += task.reward
            just += task.id
            s = s.copy(tasksDone = s.tasksDone + (d to ((s.tasksDone[d] ?: emptyList()) + task.id)))
        }
        var wish: String? = null
        val w = todaysWish(userId, s, date)
        if (w.event == event && s.wishDone[d] != w.id) {
            s = s.copy(wishDone = s.wishDone + (d to w.id))
            wish = w.id
            // Review round E: the single "Asa mong…" list pays modestly, under the C1 wish key (bond counts it).
            if (w.reward > 0 && grant(userId, wishKey(userId, d, w.id), w.reward, "wish_${w.id}")) coins += w.reward
        }
        if (event == "visit" && "visit" !in todays) s = bumpMonth(s) { it.copy(visits = it.visits + 1) }
        if (event == "water" && "water" !in todays) s = s.copy(waterDays = s.waterDays + 1)
        return s to LifeResult(justTasks = just, coins = coins, wish = wish)
    }

    /** Review r2: one no-coin wish a day (rearrange, window photo, evening sit, pet the kitty). */
    fun wishFor(userId: String, date: LocalDate, caps: Set<String>? = null, hour: Int = 12, raining: Boolean? = null, taskEvents: Set<String>? = null): AsaHomeLifeExtras.Wish {
        val rain = raining ?: (AsaHomeLifeExtras.weatherFor(date.toString()) == AsaHomeLifeExtras.RAIN)
        // Review round H: never the same thing as one of today's tasks.
        val busy = taskEvents ?: tasksFor(userId, date, caps, hour, raining = rain).map { it.event }.toSet()
        // Review round F/H: a seasonal event's own wish on its day 1 and then every 3rd day.
        AsaHomeLifeRoundF.eventOn(date)?.let { ev ->
            val day = AsaHomeLifeRoundF.eventDay(ev.id, date)
            if (AsaHomeLifeRoundH.eventWishDay(day)) {
                val pool = (if (ev.id == "rain") AsaHomeLifeRoundH.RAIN_WISHES else listOf(ev.wish))
                    .filter { it.event !in busy && AsaHomeLifeExtras.wishPossible(it, caps, hour, rain) }
                if (pool.isNotEmpty()) return pool[(date.toEpochDays() / AsaHomeLifeRoundH.EVENT_WISH_EVERY).toInt().mod(pool.size)]
            }
        }
        val all = AsaHomeLifeExtras.WISHES.filter { AsaHomeLifeExtras.wishPossible(it, caps, hour, rain) && it.event !in busy }
            .ifEmpty { AsaHomeLifeExtras.WISHES.filter { it.needs.isEmpty() && it.event !in busy } }
            .ifEmpty { AsaHomeLifeExtras.WISHES.filter { it.needs.isEmpty() } }
        // rotate: consecutive days walk the list from a per-user offset, so the wish changes daily
        return all[(seedOf("wish|$userId") + date.toEpochDays().toInt()).mod(all.size)]
    }

    /** Review round H: every wish id the day can hold (normal, event, rainy spell). */
    fun wishById(id: String): AsaHomeLifeExtras.Wish? =
        AsaHomeLifeExtras.WISHES.firstOrNull { it.id == id } ?: AsaHomeLifeRoundH.RAIN_WISHES.firstOrNull { it.id == id }
            ?: AsaHomeLifeRoundF.ALL_EVENTS.firstOrNull { it.wish.id == id }?.wish

    /** Review r4: the wish fixed at the first arrive of the day (room + weather filtered). */
    private fun todaysWish(userId: String, s: LifeState, date: LocalDate): AsaHomeLifeExtras.Wish =
        s.wishSet[date.toString()]?.let { id -> wishById(id) } ?: wishFor(userId, date)

    /** Review r4: today's weather, the same date hash the engine uses. */
    fun weatherToday(): String = AsaHomeLifeExtras.weatherFor(today().toString())

    suspend fun event(userId: String, event: String): LifeResult = locked {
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

    /**
     * One care moment. Cooldown only hides the reward: no penalty, no lost points, ever.
     * Review r3: [quality] ("perfect" | "ok" | "") and [choice] (the read book) come from the
     * micro-moment, which now plays BEFORE the request. A perfect moment adds ~10 points to the
     * special/secret odds; the book picks the line and page pool; special lines come from a
     * no-repeat bag; a proposal is used up only when it actually skipped a cooldown.
     */
    suspend fun care(
        userId: String,
        id: String,
        raining: Boolean = false,
        proposed: Boolean = false,
        quality: String = "",
        choice: String = "",
    ): LifeResult = locked {
        AsaHomeLifeContent.CARE.firstOrNull { it.id == id } ?: return@locked LifeResult(accepted = false, reason = "unknown_care")
        var s = state(userId)
        val d = today().toString()
        val book = choice.takeIf { id == "read" && it in AsaHomeLifeExtras.BOOKS }.orEmpty()
        // Review round E: "Ngồi cùng" is a two-step exchange; choice = "<talkId>:<reply index>".
        val talk = if (id == "sit") AsaHomeLifeRoundF.talkById(choice.substringBefore(':')) else null
        val talkAnswer = talk?.replies?.getOrNull(choice.substringAfter(':', "0").toIntOrNull() ?: 0)?.answer
        val usedProposals = s.proposalsDay[d] ?: 0
        val waiting = cooldownLeftS(s, id) > 0L
        val viaProposal = proposed && waiting && usedProposals < AsaHomeLifeExtras.PROPOSALS_PER_DAY
        if (waiting && !viaProposal) {
            val free = AsaHomeLifeContent.CARE.firstOrNull { it.id != id && cooldownLeftS(s, it.id) == 0L }?.id
            return@locked LifeResult(accepted = false, reason = "cooldown", care = id, suggest = free)
        }
        if (viaProposal) s = s.copy(proposalsDay = s.proposalsDay + (d to usedProposals + 1))
        val bondToday = s.careBondDay[d] ?: 0
        val point = if (bondToday < AsaHomeLifeContent.CARE_BOND_PER_DAY) 1 else 0
        s = s.copy(
            careLast = s.careLast + (id to nowMs()),
            careCount = s.careCount + (id to (s.careCount[id] ?: 0) + 1),
            careBondDay = s.careBondDay + (d to bondToday + point),
            carePoints = s.carePoints + point,
        )
        s = bumpMonth(s) { it.copy(care = it.care + 1) }
        isoWeek(today()).let { wk -> s = s.copy(weekCare = s.weekCare.filterKeys { it >= isoWeek(today().minus(DatePeriod(days = 21))) } + (wk to (s.weekCare[wk] ?: 0) + 1)) }
        // review round I G5: the system goals count perfect teas and the days Asa read with you
        if (id == "tea" && quality == "perfect") s = weekCount(s, "tea_perfect")
        if (id == "read") s = weekMark(s, "read|$d")
        // review round J G3: perfect results build visible counters that unlock things
        var dishLine: String? = null
        var bigWin = false
        if (AsaHomeLifeRoundH.perfectCounts(id, quality)) {
            s = s.copy(perfectCount = s.perfectCount + (id to (s.perfectCount[id] ?: 0) + 1))
            if (id == "tea") bigWin = true
            if (id == "cook") {
                val last = s.cookStreak.substringBefore('|', "")
                val run = s.cookStreak.substringAfter('|', "0").toIntOrNull() ?: 0
                // review round K: perfect cooks on different days count up (a gap no longer resets it)
                val newRun = if (last == d) run else run + 1
                s = s.copy(cookStreak = "$d|$newRun")
                if (last != d && newRun % AsaHomeLifeRoundJ.COOK_STREAK_STEP == 0) {
                    AsaHomeLifeRoundJ.DISHES.firstOrNull { it.id !in s.dishes }?.let { dish -> s = s.copy(dishes = s.dishes + dish.id); dishLine = dish.line; bigWin = true }
                }
            }
        }
        // review round J: Asa's monthly project moves with care
        val (sp, projectMove) = projectStep(s, null)
        s = sp
        if (projectMove == "done") bigWin = true
        val (s1, r) = onEvent(userId, s, "care_$id")
        s = s1
        var wishNow = r.wish
        val night = hour() >= 19 || hour() < 5
        if (id == "sit" && hour() >= 17) {
            val (s1b, rb) = onEvent(userId, s, "care_sit_evening")
            s = s1b
            wishNow = wishNow ?: rb.wish
        }
        if (talk != null) s = s.copy(talkSeen = (s.talkSeen - talk.id + talk.id).takeLast(AsaHomeLifeRoundF.ALL_TALKS.size - 3))
        // Review round F memory: the reply (and the book) are remembered as preferences.
        if (talk != null) choice.substringAfter(':', "").toIntOrNull()?.takeIf { it in talk.replies.indices }?.let { s = s.copy(prefs = s.prefs + (talk.id to it)) }
        if (book.isNotEmpty()) s = s.copy(prefs = s.prefs + (AsaHomeLifeRoundF.PREF_BOOK to AsaHomeLifeExtras.BOOKS.indexOf(book)))
        val prefLine = if (id == "tea") s.prefs["t_tea"]?.let { AsaHomeLifeRoundF.TEA_PREF_LINE[it] } else null
        if (raining) s = withKeepsake(s, "rain_drop")
        if (id == "sit" && night) s = withKeepsake(s, "night_star")
        // Outcomes: 70% normal, 25% special (a rare line), 5% secret diary page; perfect adds ~10.
        // Review round H: only a real skill check (tea, cook, teddy) can be perfect.
        val perfect = AsaHomeLifeRoundH.perfectCounts(id, quality)
        val secretPct = AsaHomeLifeExtras.SECRET_PCT + if (perfect) AsaHomeLifeExtras.PERFECT_SECRET_BONUS else 0
        val specialPct = AsaHomeLifeExtras.SPECIAL_PCT + if (perfect) AsaHomeLifeExtras.PERFECT_SPECIAL_BONUS else 0
        val n = s.careCount[id] ?: 0
        val roll = roll("care|$userId|$id|$n|$d")
        var moment = "normal"
        var page: String? = null
        var line: String? = null
        val lockedPages = AsaHomeLifeExtras.SECRET_PAGES.filter { it.id !in s.pages }.map { it.id }
        if (roll < secretPct && lockedPages.isNotEmpty()) {
            moment = "secret"
            page = AsaHomeLifeExtras.secretOrder(id, book, night).firstOrNull { it in lockedPages } ?: lockedPages.first()
            s = s.copy(pages = s.pages + (page to d))
        } else if (roll < secretPct + specialPct || (perfect && s.flags[AsaHomeLifeRoundG.perfectFlag(d)] != true)) {
            // Review round G: a perfect skill moment guarantees one rare line a day.
            if (perfect) s = s.copy(flags = s.flags + (AsaHomeLifeRoundG.perfectFlag(d) to true))
            // A special moment is a rare line only: it no longer adds to careCount (keepsakes stay honest).
            moment = "special"
            val (l, bagged) = drawLine(userId, s, id, book)
            line = l
            s = bagged
        }
        val before = state(userId).keepsakes.keys
        val (s2, k, g) = awards(userId, s)
        save(userId, s2)
        r.copy(care = id, justKeepsakes = k + (s2.keepsakes.keys - before - k), justGoals = g, moment = moment, page = page, line = dishLine ?: line, wish = wishNow, talk = talkAnswer ?: prefLine,
            project = projectMove, big = bigWin)
    }

    /** Review r3: next line from the care's pool without repeats until every line was said once. */
    private fun drawLine(userId: String, s: LifeState, care: String, book: String): Pair<String?, LifeState> {
        val pool = AsaHomeLifeExtras.specialPool(care, book)
        if (pool.isEmpty()) return null to s
        val key = if (book.isNotEmpty()) "$care:$book" else care
        val used = (s.lineBag[key] ?: emptyList()).filter { it in pool.indices }.let { if (it.size >= pool.size) emptyList() else it }
        val order = pool.indices.shuffled(Random(seedOf("bag|$userId|$key|${used.isEmpty()}|${s.careCount[care] ?: 0}")))
        val pick = order.first { it !in used }
        return pool[pick] to s.copy(lineBag = s.lineBag + (key to used + pick))
    }

    // ------------------------------------------------------------------ weekly story

    fun isoWeek(d: LocalDate): String {
        val thursday = d.plus(DatePeriod(days = 4 - d.dayOfWeek.isoDayNumber))
        val week = (thursday.dayOfYear - 1) / 7 + 1
        return "${thursday.year}-W${week.toString().padStart(2, '0')}"
    }

    /**
     * Review r2: progress is per story. The next story starts only once the current one is finished;
     * it is the first one not finished yet (rotation order after the finished one). When every story
     * is finished, the one finished longest ago starts a new cycle. No ISO-week parity (week 53 safe).
     */
    private fun nextStory(s: LifeState, finished: String): Pair<String, Map<String, LifeStory>> {
        val all = AsaHomeLifeContent.STORIES
        val i = all.indexOfFirst { it.id == finished }.coerceAtLeast(0)
        val order = (1..all.size).map { all[(i + it) % all.size].id }
        val open = order.firstOrNull { (s.stories[it]?.read ?: 0) < chaptersOf(s, it) }
        if (open != null) return open to s.stories
        // Review round L: from cycle 3 on a story opens at most once per season; when every story had its
        // turn this season, a short arc (2-3 chapters, also once a season) is told in the oldest slot.
        val cur = AsaHomeLifeRoundL.seasonKey(today())
        val byAge = order.sortedBy { s.stories[it]?.doneDate ?: "" }
        val pick = byAge.firstOrNull { id -> val p = s.stories[id] ?: LifeStory(); p.cycle + 1 < 2 || p.season != cur }
        if (pick != null) {
            val prev = s.stories[pick] ?: LifeStory()
            return pick to (s.stories + (pick to LifeStory(cycle = prev.cycle + 1, season = cur)))
        }
        val oldest = byAge.firstOrNull() ?: all.first().id
        val prev = s.stories[oldest] ?: LifeStory()
        // review round M P2 8: 12 arcs, never-told first, then a per-year / per-season rotation
        val firstDone = s.storyFirst.values.minOrNull()?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        AsaHomeLifeRoundM.arcOrder(AsaHomeLifeRoundM.yearIndex(firstDone, today()), AsaHomeLifeRoundK.season(today()), s.arcsSeason.keys)
            .firstOrNull { s.arcsSeason[it.id] != cur }?.let { a ->
            return oldest to (s.stories + (oldest to LifeStory(cycle = prev.cycle, season = prev.season, arc = a.id)))
        }
        return oldest to (s.stories + (oldest to LifeStory(cycle = prev.cycle + 1, season = cur)))
    }

    private fun currentStoryId(s: LifeState): String = s.storyId.ifEmpty { AsaHomeLifeContent.STORIES.first().id }

    /** Review round J: cycle 2+ tells a story as ONE epilogue chapter that remembers the choices (not a repeat). */
    private fun epilogue(s: LifeState, id: String): Boolean = (s.stories[id]?.cycle ?: 0) >= 1 && arcOf(s, id) == null && AsaHomeLifeRoundJ.EPILOGUES.containsKey(id)
    /** Review round L: the short arc told in this story's slot right now (null = the story itself). */
    private fun arcOf(s: LifeState, id: String): AsaHomeLifeRoundL.Arc? = s.stories[id]?.arc?.takeIf { it.isNotEmpty() }?.let { AsaHomeLifeRoundM.arc(it) }
    private fun chaptersOf(s: LifeState, id: String): Int = arcOf(s, id)?.chapters?.size ?: if (epilogue(s, id)) AsaHomeLifeRoundJ.EPILOGUE_CHAPTERS else AsaHomeLifeContent.QUEST_CHAPTERS
    private fun frozenKey(s: LifeState, id: String) = "$id|${s.stories[id]?.cycle ?: 0}"
    /** Review round L: [title, titleEn, text] of the epilogue as it was when it unlocked (else as it reads now). */
    private fun epilogueShown(s: LifeState, id: String): List<String> =
        s.epilogueFrozen[frozenKey(s, id)]?.drop(1)?.takeIf { it.size == 3 } ?: listOf(epilogueTitle(s, id), epilogueTitle(s, id, true), epilogueText(s, id))
    private fun pickOf(s: LifeState, id: String): Int =
        s.storyChoice[id] ?: (0..1).firstOrNull { s.flags[AsaHomeLifeRoundJ.storyFlag(id, it)] == true } ?: -1
    private fun epilogueText(s: LifeState, id: String): String {
        val e = AsaHomeLifeRoundJ.EPILOGUES[id] ?: return ""
        val base = AsaHomeLifeRoundJ.epilogueText(id, pickOf(s, id), pickOf(s, e.crossFrom)).orEmpty()
        // review round K: cycle 3+ draws seasonal / guest / closing variants so nothing repeats verbatim
        val guest = s.guestVisits.entries.filter { it.value > 0 }.maxWithOrNull(compareBy({ it.value }, { it.key }))?.key
        val cycle = s.stories[id]?.cycle ?: 0
        val kText = AsaHomeLifeRoundK.epilogueCycleText(base, cycle, today(), guest)
        if (cycle < 2) return kText
        // review round M P2 8: + the year in the house and a memory of a choice in ANOTHER story
        val first = (s.storyFirst[id] ?: s.storyFinished[id])?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        val others = AsaHomeLifeContent.STORIES.map { it.id }.filter { it != id && it != e.crossFrom && pickOf(s, it) >= 0 }
        val slot = (cycle + AsaHomeLifeRoundM.yearIndex(first, today()))
        val other = others.getOrNull(slot.mod(maxOf(1, others.size)))
        return AsaHomeLifeRoundM.epilogueText(kText, cycle, AsaHomeLifeRoundM.yearIndex(first, today()), other, other?.let { pickOf(s, it) } ?: -1)
    }
    /** Review round K: the epilogue's title by the real time since the story was first finished. */
    private fun epilogueTitle(s: LifeState, id: String, english: Boolean = false): String {
        val e = AsaHomeLifeRoundJ.EPILOGUES[id] ?: return ""
        val since = (s.storyFirst[id] ?: s.storyFinished[id])?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        val days = since?.let { (today().toEpochDays() - it.toEpochDays()).toInt().coerceAtLeast(0) } ?: 365
        return (if (english) AsaHomeLifeRoundK.elapsedTitleEn(days) else AsaHomeLifeRoundK.elapsedTitle(days)) + ": " + AsaHomeLifeRoundK.subject(e.title)
    }

    /** Review round E: Saturday and Sunday 2 chapters a day, weekdays 1. */
    @Suppress("UNUSED_PARAMETER")
    fun chaptersPerDay(d: LocalDate): Int = AsaHomeLifeRoundF.CHAPTERS_PER_DAY   // round F: 2 every day

    /** Care moments + tasks done today (visit excluded): each one opens one more chapter, up to the day's limit. */
    private fun questAllowance(s: LifeState, d: String): Int =
        (s.events[d] ?: emptyList()).count { it !in NOT_ALLOWANCE && !it.startsWith("pet_") }

    fun canReadChapter(s: LifeState): Boolean {
        val date = today()
        val d = date.toString()
        val st = s.stories[currentStoryId(s)] ?: LifeStory()
        val readToday = s.storyDay[d] ?: 0
        return st.read < chaptersOf(s, currentStoryId(s)) && readToday < chaptersPerDay(date) && questAllowance(s, d) > readToday &&
            storyOpen(s, date)
    }

    /** Review round E: after a story ends the next one waits for the next ISO Monday (reversible constant). */
    fun storyOpen(s: LifeState, date: LocalDate = today()): Boolean =
        !AsaHomeLifeRoundE.STORY_WAITS_FOR_MONDAY || s.storyRelease.isEmpty() || date.toString() >= s.storyRelease

    fun nextMonday(d: LocalDate): LocalDate = d.plus(DatePeriod(days = 8 - d.dayOfWeek.isoDayNumber))

    /**
     * Reads the next chapter of the current story. Finishing a story pays 60 coins once per ISO week
     * (ledger key `asahome:weekly_story:<user>:<YYYY-Www>`, unchanged), gives its display keepsake and
     * starts the next unfinished story.
     */
    suspend fun readChapter(userId: String): LifeResult = locked {
        var s = state(userId)
        if (!canReadChapter(s)) return@locked LifeResult(accepted = false, reason = "locked")
        val d = today().toString()
        val week = isoWeek(today())
        val id = currentStoryId(s)
        var st = (s.stories[id] ?: LifeStory()).let { it.copy(read = it.read + 1) }
        s = s.copy(storyDay = s.storyDay + (d to (s.storyDay[d] ?: 0) + 1))
        s = s.copy(weekChapters = s.weekChapters.filterKeys { it >= isoWeek(today().minus(DatePeriod(days = 21))) } + (week to (s.weekChapters[week] ?: 0) + 1))
        var coins = 0L
        val chapter = st.read
        val total = chaptersOf(s, id)
        // review round L: the epilogue's title / text / date are fixed when it unlocks (not rebuilt on read)
        if (epilogue(s, id) && st.read == 1 && !s.epilogueFrozen.containsKey(frozenKey(s, id)))
            // only the current cycle is ever shown: drop this story's older frozen cycles so a year of play stays small
            s = s.copy(epilogueFrozen = s.epilogueFrozen.filterKeys { !it.startsWith("$id|") } + (frozenKey(s, id) to listOf(d, epilogueTitle(s, id), epilogueTitle(s, id, true), epilogueText(s, id))))
        if (st.read >= total && !st.rewarded) {
            if (grant(userId, questKey(userId, week), AsaHomeLifeContent.QUEST_REWARD, "weekly_story_$id")) coins += AsaHomeLifeContent.QUEST_REWARD
            // Review round F: a second story in the same ISO week pays about half, once.
            else if (grant(userId, questKey2(userId, week), AsaHomeLifeRoundF.SECOND_STORY_REWARD, "weekly_story2_$id")) coins += AsaHomeLifeRoundF.SECOND_STORY_REWARD
            st = st.copy(rewarded = true, doneDate = d)
            s = withKeepsake(s, AsaHomeLifeContent.STORIES.first { it.id == id }.keepsake)
            s = s.copy(storiesDone = s.storiesDone + 1, storyFinished = s.storyFinished + (id to d),
                storyFirst = if (s.storyFirst.containsKey(id)) s.storyFirst else s.storyFirst + (id to d))
            // Review round G: the pick is remembered as a preference (next week's greeting recalls it).
            s.storyChoice[id]?.let { s = s.copy(prefs = s.prefs + (AsaHomeLifeRoundG.prefKey(id) to it)) }
            s = bumpMonth(s) { it.copy(stories = it.stories + 1) }
        }
        s = s.copy(stories = s.stories + (id to st))
        if (st.read >= total) {
            val (next, map) = nextStory(s, id)
            s = s.copy(storyId = next, stories = map, storyRelease = nextMonday(today()).toString())
            map[next]?.arc?.takeIf { it.isNotEmpty() }?.let { a -> s = s.copy(arcsSeason = s.arcsSeason + (a to AsaHomeLifeRoundL.seasonKey(today()))) }
        }
        val (s1, r) = onEvent(userId, s, "story")
        val before = state(userId).keepsakes.keys
        val (s2, k, g) = awards(userId, s1)
        save(userId, s2)
        r.copy(coins = r.coins + coins, chapter = chapter, justKeepsakes = k + (s2.keepsakes.keys - before - k), justGoals = g)
    }

    // ------------------------------------------------------------------ engine-local data moved here

    /**
     * `LOCAL_SET` from the engine: mood (date -> mood, "" clears), guests (kind -> first date),
     * flags (HUD one-time hints), photos (id -> date, kind). Engine caches stay as an offline copy.
     */
    suspend fun localSet(userId: String, section: String, key: String, value: String): LifeResult = locked {
        var s = state(userId)
        var event: String? = null
        var special: LifeResult? = null   // review round H: what the new sections did (kind, line, story, coins)
        when (section) {
            "mood" -> {
                // A5 promise: no score, no coins, nothing unlocks from a mood. Stored only.
                s = s.copy(mood = if (value.isEmpty()) s.mood - key else s.mood + (key to value))
            }
            "guests" -> {
                val first = !s.guests.containsKey(key)
                // review round J T3: value = "date|stayId" (older engines: "date"); presence follows the stay
                val stayId = value.substringAfter('|', "")
                val vDate = value.substringBefore('|')
                if (first) s = s.copy(guests = s.guests + (key to vDate.ifEmpty { today().toString() }))
                val sameStay = stayId.isNotEmpty() && s.stays[key]?.substringBefore('|') == stayId
                if (stayId.isNotEmpty()) s = s.copy(stays = s.stays + (key to "$stayId|${nowMs()}"))
                if (value != "import" && !sameStay) {
                    // Review r2: a visit counts toward milestones; the "guest" task needs a pet (tap).
                    s = visitOnce(userId, s, key)
                    s = seen(s, key)   // review round H: the engine reports a guest the player saw arrive
                    // review round J G1: an album moment that unlocks now (dated; the engine takes its photo)
                    val (sm, step) = dateMoments(s, key)
                    s = sm
                    if (step != null) special = LifeResult(kind = "guest_moment", chapter = step, line = AsaHomeLifeRoundJ.MOMENT_LINES[key]?.getOrNull(step - 1))
                    // review round J G4: rain is a bonus: the cat shelters indoors with its own moment
                    val d0 = today().toString()
                    if (key == "cat" && AsaHomeLifeExtras.weatherFor(d0) == AsaHomeLifeExtras.RAIN && "$d0|cat" !in s.rainSeen) {
                        s = s.copy(rainSeen = (s.rainSeen.filter { it.substringBefore('|') >= today().minus(DatePeriod(days = 30)).toString() } + "$d0|cat"))
                        s = withKeepsake(s, "rain_cat_towel")
                        if (special == null) special = LifeResult(kind = "rain_moment", line = AsaHomeLifeRoundJ.RAIN_CAT_LINE)
                    }
                }
                AsaHomeLifeExtras.guest(key)?.keepsake?.takeIf { it.isNotEmpty() }?.let { s = withKeepsake(s, it) }
            }
            "flags" -> s = s.copy(flags = s.flags + (key to (value == "true" || value == "1")))
            // Review round I G5: the Monday pick, one of this week's two goals, once a week
            "weekly" -> {
                if (key != "pick") return@locked LifeResult(accepted = false, reason = "unknown_key")
                val wk = isoWeek(today())
                if (s.weekPick.containsKey(wk) || s.weekDone.containsKey(wk)) return@locked LifeResult(accepted = false, reason = "picked")
                val level = weekLevel(s, wk)
                if (AsaHomeLifeRoundI.options(wk, level).none { it.id == value }) return@locked LifeResult(accepted = false, reason = "unknown_goal")
                s = s.copy(weekPick = s.weekPick.filterKeys { it >= isoWeek(today().minus(DatePeriod(days = 28))) } + (wk to value))
            }
            // Review round F: a story's one choice (key = storyId, value = option index), set once
            "storyChoice" -> {
                // Review round G: "<storyId>#2" is the second choice (chapter 5) of three stories.
                val c = (if (key.endsWith("#2")) AsaHomeLifeRoundG.CHOICES2[key.removeSuffix("#2")] else AsaHomeLifeRoundF.CHOICES[key]) ?: return@locked LifeResult(accepted = false, reason = "unknown_story")
                val opt = value.toIntOrNull()?.takeIf { it in c.options.indices } ?: return@locked LifeResult(accepted = false, reason = "bad_option")
                if (!s.storyChoice.containsKey(key)) s = s.copy(storyChoice = s.storyChoice + (key to opt), flags = s.flags + (AsaHomeLifeRoundJ.storyFlag(key, opt) to true))
            }
            "photos" -> if (s.photos.none { it.id == key }) {
                val parts = value.split('|')
                s = s.copy(photos = s.photos + LifePhoto(key, parts.getOrElse(0) { today().toString() }, parts.getOrElse(1) { "" }))
                if (!value.endsWith("|import")) {
                    s = bumpMonth(s) { it.copy(photos = it.photos + 1) }
                    event = "photo"
                    // review round I G5: a photo on a day a friend is here counts that friend
                    val d0 = today().toString()
                    s.seenVisits.filter { it.substringBefore('|') == d0 }.map { it.substringAfter('|') }.distinct().forEach { k -> s = weekMark(s, "photo|$k") }
                }
            }
            // Review r4: the engine keeps the newest photos on disk; the index follows the files
            // actually there (value = file names, comma separated). Counters and keepsakes stay.
            // Review round E: the player names a guest (text field), and pins a furniture item to save for.
            "guest_names" -> if (key in AsaHomeLifeExtras.ALBUM_KINDS) {
                val n = AsaHomeLifeRoundE.cleanName(value)
                s = s.copy(guestNames = if (n.isEmpty()) s.guestNames - key else s.guestNames + (key to n))
            } else return@locked LifeResult(accepted = false, reason = "unknown_guest")
            "saving" -> {
                val parts = value.split('|')
                s = s.copy(saving = if (parts.firstOrNull().isNullOrBlank()) "" else listOf(parts[0], parts.getOrElse(1) { parts[0] }.take(40), (parts.getOrElse(2) { "0" }.toLongOrNull() ?: 0L).toString()).joinToString("|"))
            }
            "photos_keep" -> {
                val keep = value.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()
                s = s.copy(photos = s.photos.filter { it.id in keep })
            }
            // Review round H: the Christmas tree (hang today's ornament; the star through "flags")
            "xmas" -> {
                if (key != "hang") return@locked LifeResult(accepted = false, reason = "unknown_key")
                val date = today()
                if (!AsaHomeLifeRoundF.inWindow("xmas", date)) return@locked LifeResult(accepted = false, reason = "not_season")
                val ck = AsaHomeLifeRoundG.chainKey(AsaHomeLifeRoundG.xmasYear(date))
                val days = s.xmasDays[ck].orEmpty()
                if (date.toString() in days) return@locked LifeResult(accepted = false, reason = "hung_today")
                if (days.size >= AsaHomeLifeRoundG.ORNAMENT_DAYS) return@locked LifeResult(accepted = false, reason = "full")
                s = s.copy(xmasDays = s.xmasDays + (ck to days + date.toString()))
                val n = days.size + 1
                special = LifeResult(kind = "xmas_hang", chapter = n, line = AsaHomeLifeRoundH.HANG_LINES.getOrNull(n - 1),
                    story = AsaHomeLifeRoundG.XMAS_STORY.firstOrNull { it.at == n && it.at < AsaHomeLifeRoundG.ORNAMENT_DAYS }?.let { listOf(it.title, it.text) }.orEmpty())
            }
            // Review round H: a treat picked from the guest bar (key = kind, value = treat id)
            "treat" -> {
                val menu = AsaHomeLifeRoundH.MENU[key] ?: return@locked LifeResult(accepted = false, reason = "unknown_guest")
                if (value !in menu) return@locked LifeResult(accepted = false, reason = "unknown_treat")
                if (!presentToday(s, key)) return@locked LifeResult(accepted = false, reason = "not_here")   // review round I T5
                val d = today().toString()
                val wk = isoWeek(today())
                val fav = AsaHomeLifeRoundH.favorite(key, d) == value   // review round J G4: re-rolled daily
                val counted = s.favDay[d] ?: 0
                if (fav && counted < AsaHomeLifeRoundH.FAV_PER_DAY) {
                    s = s.copy(favDay = s.favDay.filterKeys { it >= today().minus(DatePeriod(days = 7)).toString() } + (d to counted + 1),
                        favWeek = s.favWeek.filterKeys { it >= isoWeek(today().minus(DatePeriod(days = 21))) } + (wk to (s.favWeek[wk] ?: 0) + 1))
                    // the right treat brings a souvenir (the next one this guest has not given yet)
                    val left = (AsaHomeLifeExtras.guest(key)?.souvenirs.orEmpty()).filter { sv -> s.souvenirs.none { it.id == sv.id } }
                    left.firstOrNull()?.let { sv -> s = s.copy(souvenirs = s.souvenirs + LifeSouvenir(key, sv.id, d)) }
                    special = LifeResult(kind = "treat_fav", line = AsaHomeLifeRoundH.FAV_LINES[key])
                } else {
                    special = LifeResult(kind = if (fav) "treat_fav" else "treat", line = if (fav) AsaHomeLifeRoundH.FAV_LINES[key] else AsaHomeLifeRoundH.wrongLine(key, d))
                }
                // review round M P2 7: a wrong FIRST treat of the day gets a second try (the line carries clue2);
                // the guest is not counted as fed yet
                val tryKey = "$d|$key"
                if (!fav && tryKey !in s.treatTries) {
                    s = s.copy(treatTries = s.treatTries.filter { it.substringBefore('|') >= today().minus(DatePeriod(days = 7)).toString() } + tryKey)
                    special = special!!.copy(kind = "treat_retry")
                } else {
                    event = "treat"
                    s = s.copy(fed = s.fed.filter { it.substringBefore('|') >= today().minus(DatePeriod(days = 7)).toString() } + "$d|$key")
                }
            }
            // Review round H: "Ngồi cạnh bé" (key = kind): bond inside the daily care cap + that guest's talk
            "guestSit" -> {
                if (key !in AsaHomeLifeExtras.ALBUM_KINDS) return@locked LifeResult(accepted = false, reason = "unknown_guest")
                if (!presentToday(s, key)) return@locked LifeResult(accepted = false, reason = "not_here")
                val d = today().toString()
                val bondToday = s.careBondDay[d] ?: 0
                if (bondToday < AsaHomeLifeContent.CARE_BOND_PER_DAY) s = s.copy(careBondDay = s.careBondDay + (d to bondToday + 1), carePoints = s.carePoints + 1)
                val opened = key !in s.guestTalks
                if (opened) s = s.copy(guestTalks = s.guestTalks + key)
                special = LifeResult(kind = "guest_sit", line = AsaHomeLifeRoundH.SIT_LINES[key], talk = if (opened) AsaHomeLifeRoundH.GUEST_TALKS[key]?.ask else null)
            }
            // Review round H: a guest's 3 s play (key = kind, value = tier): counts as greeting it
            "guestPlay" -> {
                if (key !in AsaHomeLifeExtras.ALBUM_KINDS) return@locked LifeResult(accepted = false, reason = "unknown_guest")
                if (!presentToday(s, key)) return@locked LifeResult(accepted = false, reason = "not_here")
                // review round I T5: a few plays a day per species; a play is not a pet (no daily guest task)
                val pk = "${today()}|$key"
                val played = s.playDay[pk] ?: 0
                if (played >= AsaHomeLifeRoundH.PLAYS_PER_DAY) return@locked LifeResult(accepted = false, reason = "played_enough")
                val cutP = today().minus(DatePeriod(days = 7)).toString()
                s = s.copy(guestPlays = s.guestPlays + (key to (s.guestPlays[key] ?: 0) + 1),
                    playDay = s.playDay.filterKeys { it.substringBefore('|') >= cutP } + (pk to played + 1))
                // Review round K: value = "tier" or "tier|round|streak" (rounds of one visit, a good+ run)
                val tier = value.substringBefore('|')
                val streak = value.split('|').getOrNull(2)?.toIntOrNull() ?: 0
                val d = today().toString()
                val gw = (AsaHomeLifeRoundH.GUEST_WORD[key] ?: key).replaceFirstChar { it.uppercase() }
                // a play level's payoff: the first great play at this level (per species) gives its keepsake + line
                val lvl = AsaHomeLifeRoundJ.playLevel(s.guestVisits[key] ?: 0)
                val payKey = "$key|$lvl"
                var payLine: String? = null
                if (tier == "great" && payKey !in s.playPayoffs) {
                    AsaHomeLifeRoundK.LEVEL_PAYOFFS.getOrNull(lvl)?.let { po ->
                        s = s.copy(playPayoffs = s.playPayoffs + payKey)
                        // round L P2 6: the yarn ball / bell / badge is one shelf item: a second species
                        // gets its own line instead of "Asa keeps ..." with nothing new
                        val had = s.keepsakes.containsKey(po.keepsake.id)
                        s = withKeepsake(s, po.keepsake.id)
                        // round M P3 9: ...and its own sticker (something new on the shelf, not just a line)
                        if (had) s = withKeepsake(s, AsaHomeLifeRoundM.sticker(key))
                        payLine = (if (had) AsaHomeLifeRoundL.PAYOFF_AGAIN[lvl].first else po.line).replace("%s", gw)
                    }
                }
                // the streak: every round of a visit good or great (rewards only, once a day per species)
                val stKey = "$d|$key"
                var streakLine: String? = null
                if (streak >= AsaHomeLifeRoundK.ROUNDS_PER_VISIT && tier != "ok" && stKey !in s.playStreaks) {
                    s = s.copy(playStreaks = s.playStreaks.filter { it.substringBefore('|') >= cutP } + stKey)
                    s = withKeepsake(s, AsaHomeLifeRoundK.STREAK_KEEPSAKE.id)
                    streakLine = AsaHomeLifeRoundK.STREAK_LINE.replace("%s", gw)
                }
                // Review round I: a great play counts once a day per species: its own line + a moment unlock step
                special = if (tier == "great" && s.playGreatDay[key] != d) {
                    s = s.copy(playGreatDay = s.playGreatDay + (key to d), playGreats = s.playGreats + (key to (s.playGreats[key] ?: 0) + 1))
                    val (sm, step) = dateMoments(s, key)
                    s = sm
                    LifeResult(kind = "guest_play_great", line = listOfNotNull(AsaHomeLifeRoundH.PLAY_GREAT_LINES[key], payLine, streakLine).joinToString(" "), chapter = step, big = streakLine != null)
                } else LifeResult(kind = "guest_play", line = listOfNotNull(payLine, streakLine).joinToString(" ").ifEmpty { null }, big = streakLine != null)
            }
            // Review round J: the Tết chain (tray = one fruit a day, vase = "x,y", lixi = envelope, choice = option)
            "tet" -> {
                val date = today()
                val tet = AsaHomeLifeRoundJ.tetDate(date) ?: return@locked LifeResult(accepted = false, reason = "not_season")
                val off = AsaHomeLifeRoundJ.tetOffset(date) ?: 0
                val y = tet.year.toString()
                val tk = AsaHomeLifeRoundJ.tetKey(tet.year)
                when (key) {
                    "tray" -> {
                        val days = s.tetDays[tk].orEmpty()
                        if (date.toString() in days) return@locked LifeResult(accepted = false, reason = "tray_today")
                        if (days.size >= AsaHomeLifeRoundJ.TRAY_MAX) return@locked LifeResult(accepted = false, reason = "full")
                        s = s.copy(tetDays = s.tetDays + (tk to days + date.toString()))
                        val n = days.size + 1
                        // review round K: a full tray gives a keepsake (and adds to the lì xì)
                        if (n == AsaHomeLifeRoundJ.TRAY_FULL) s = withKeepsake(s, AsaHomeLifeRoundK.TRAY_KEEPSAKE.id)
                        special = LifeResult(kind = "tet_tray", chapter = n, big = n == AsaHomeLifeRoundJ.TRAY_FULL,
                            line = if (n == AsaHomeLifeRoundJ.TRAY_FULL) AsaHomeLifeRoundJ.FRUITS[n - 1].line + " " + AsaHomeLifeRoundK.TRAY_FULL_LINE else AsaHomeLifeRoundJ.FRUITS[n - 1].line)
                    }
                    "vase" -> {
                        val cell = value.split(',').mapNotNull { it.trim().toIntOrNull() }
                        if (cell.size != 2 || cell.any { it < 0 || it > 64 }) return@locked LifeResult(accepted = false, reason = "bad_cell")
                        s = s.copy(tetVase = s.tetVase + (y to "${cell[0]},${cell[1]}"))
                        special = LifeResult(kind = "tet_vase", line = AsaHomeLifeRoundJ.VASE_LINE)
                    }
                    "lixi" -> {
                        if (off < 0) return@locked LifeResult(accepted = false, reason = "not_yet")
                        if (s.tetLixi.containsKey(y)) return@locked LifeResult(accepted = false, reason = "picked")
                        val env = value.toIntOrNull()?.takeIf { it in AsaHomeLifeRoundJ.ENVELOPES.indices } ?: return@locked LifeResult(accepted = false, reason = "bad_option")
                        s = s.copy(tetLixi = s.tetLixi + (y to env))
                        s = withKeepsake(s, AsaHomeLifeRoundJ.TET_KEEPSAKE.id)
                        val full = s.tetDays[tk].orEmpty().size >= AsaHomeLifeRoundJ.TRAY_FULL
                        val amount = AsaHomeLifeRoundJ.LIXI_COINS_MIN + roll("tet_lixi|$userId|$y").mod(AsaHomeLifeRoundJ.LIXI_COINS_SPAN) +
                            (if (full) AsaHomeLifeRoundK.TRAY_LIXI_BONUS else 0L)
                        val paid = if (grant(userId, AsaHomeLifeRoundJ.lixiKey(userId, tet.year), amount, "tet_lixi_$y")) amount else 0L
                        special = LifeResult(kind = "tet_lixi", coins = paid, line = AsaHomeLifeRoundJ.ENVELOPES[env].line, big = true,
                            story = listOf(AsaHomeLifeRoundJ.TET_CHAPTER_TITLE, AsaHomeLifeRoundJ.TET_CHAPTER))
                    }
                    "choice" -> {
                        if (!s.tetLixi.containsKey(y)) return@locked LifeResult(accepted = false, reason = "not_yet")
                        if (s.tetChoice.containsKey(y)) return@locked LifeResult(accepted = false, reason = "chosen")
                        val opt = value.toIntOrNull()?.takeIf { it in AsaHomeLifeRoundJ.TET_OPTIONS.indices } ?: return@locked LifeResult(accepted = false, reason = "bad_option")
                        s = s.copy(tetChoice = s.tetChoice + (y to opt), flags = s.flags + ("tet_${y}_$opt" to true))
                        special = LifeResult(kind = "tet_choice", line = AsaHomeLifeRoundJ.TET_ECHO[opt])
                    }
                    else -> return@locked LifeResult(accepted = false, reason = "unknown_key")
                }
            }
            // Review round K: Asa worked a project slot by herself (key = "work", value = the slot hour)
            "project" -> {
                // review round N P1 3: the engine played the finish moment of [value] (a "yyyy-MM" month)
                if (key == "finale") {
                    if (!s.projectDone.containsKey(value)) return@locked LifeResult(accepted = false, reason = "not_done")
                    if (s.projectFinale.containsKey(value)) return@locked LifeResult(accepted = false, reason = "seen")
                    s = s.copy(projectFinale = s.projectFinale.filterKeys { it >= month(today().minus(DatePeriod(months = 13))) } + (value to today().toString()))
                    special = LifeResult(kind = "project_finale")
                } else {
                if (key != "work") return@locked LifeResult(accepted = false, reason = "unknown_key")
                val h = value.toIntOrNull() ?: return@locked LifeResult(accepted = false, reason = "bad_hour")
                if (h !in AsaHomeLifeRoundJ.WORK_HOURS) return@locked LifeResult(accepted = false, reason = "not_a_slot")
                // review round L: a slot counts only once its hour has come
                if (h > hour()) return@locked LifeResult(accepted = false, reason = "not_yet")
                if (AsaHomeLifeRoundK.slotKey(today().toString(), h) in s.projectSlots) return@locked LifeResult(accepted = false, reason = "slot_done")
                val mo0 = activeProjectMonth(s)
                val (sp, move) = projectStep(s, h)
                s = sp
                val pj = AsaHomeLifeRoundJ.projectFor(mo0)
                val st = AsaHomeLifeRoundJ.stageOf(s.projectPoints[mo0] ?: 0)
                special = LifeResult(kind = "project_work", project = move, big = move == "done",
                    line = when { move == "done" -> pj.closing; move?.startsWith("stage:") == true -> pj.stageLines.getOrNull(st - 1); else -> null })
                }
            }
            // Review round J G4: the rain-only visitor (key = "frog"), tapped in the garden on a rainy day
            "rainVisit" -> {
                val d0 = today().toString()
                if (key != AsaHomeLifeRoundJ.RAIN_VISITOR) return@locked LifeResult(accepted = false, reason = "unknown_guest")
                if (AsaHomeLifeExtras.weatherFor(d0) != AsaHomeLifeExtras.RAIN) return@locked LifeResult(accepted = false, reason = "not_raining")
                if ("$d0|$key" in s.rainSeen) return@locked LifeResult(accepted = false, reason = "seen_today")
                s = s.copy(rainSeen = s.rainSeen.filter { it.substringBefore('|') >= today().minus(DatePeriod(days = 30)).toString() } + "$d0|$key")
                s = withKeepsake(s, "frog_leaf")
                special = LifeResult(kind = "rain_visit", line = AsaHomeLifeRoundJ.FROG_LINE)
            }
            else -> return@locked LifeResult(accepted = false, reason = "unknown_section")
        }
        // Review round H: putting the star on the tree (flags xmas_star_<year>) pays once and tells chapter 7.
        if (section == "flags" && (value == "true" || value == "1")) {
            val date = today()
            val y = AsaHomeLifeRoundG.xmasYear(date)
            if (key == AsaHomeLifeRoundG.starFlag(y)) {
                val n = s.xmasDays[AsaHomeLifeRoundG.chainKey(y)].orEmpty().size
                if (n < AsaHomeLifeRoundG.ORNAMENT_DAYS) return@locked LifeResult(accepted = false, reason = "not_ready")
                s = withKeepsake(s, "ev_xmas_star")
                val amount = AsaHomeLifeRoundH.STAR_COINS_MIN + roll("xmas_star|$userId|$y").mod(AsaHomeLifeRoundH.STAR_COINS_SPAN)
                val paid = if (grant(userId, AsaHomeLifeRoundH.starKey(userId, y), amount, "xmas_star_$y")) amount else 0L
                special = LifeResult(kind = "xmas_star", coins = paid, chapter = AsaHomeLifeRoundG.ORNAMENT_DAYS, big = true,
                    story = listOf(AsaHomeLifeRoundH.STAR_CHAPTER.title, AsaHomeLifeRoundH.STAR_CHAPTER.text))
            }
        }
        val before = state(userId).keepsakes.keys
        val newSouvenir = s.souvenirs.lastOrNull()?.takeIf { sv -> state(userId).souvenirs.none { it.id == sv.id } }?.id
        var r = LifeResult(
            gift = s.gifts.lastOrNull()?.takeIf { g -> state(userId).gifts.none { it.kind == g.kind && it.milestone == g.milestone } },
            souvenir = newSouvenir,
        )
        if (section == "photos" && value.split('|').getOrNull(1) == "window" && !value.endsWith("|import")) {
            val (s0, er) = onEvent(userId, s, "photo_window")
            s = s0
            r = r.copy(wish = er.wish)
        }
        if (event != null) {
            val (s1, er) = onEvent(userId, s, event)
            s = s1
            r = er.copy(gift = r.gift, wish = er.wish ?: r.wish, souvenir = r.souvenir)
        }
        val (s2, k, g) = awards(userId, s)
        save(userId, s2)
        val out = r.copy(justKeepsakes = k + (s2.keepsakes.keys - before - k), justGoals = g)
        special?.let { sp -> out.copy(kind = sp.kind, line = sp.line ?: out.line, story = sp.story.ifEmpty { out.story }, chapter = sp.chapter ?: out.chapter, coins = out.coins + sp.coins, talk = sp.talk ?: out.talk, big = sp.big || out.big, project = sp.project ?: out.project) } ?: out
    }

    /** Review round I G5: per-week counters and marks for the system goals (kept 3 weeks). */
    private fun weekCount(s: LifeState, metric: String): LifeState {
        val wk = isoWeek(today())
        val cut = isoWeek(today().minus(DatePeriod(days = 21)))
        return s.copy(weekCounts = s.weekCounts.filterKeys { it.substringBefore('|') >= cut } + ("$wk|$metric" to (s.weekCounts["$wk|$metric"] ?: 0) + 1))
    }

    private fun weekMark(s: LifeState, mark: String): LifeState {
        val wk = isoWeek(today())
        val cut = isoWeek(today().minus(DatePeriod(days = 21)))
        val m = "$wk|$mark"
        return if (m in s.weekMarks) s else s.copy(weekMarks = s.weekMarks.filter { it.substringBefore('|') >= cut } + m)
    }

    /** Review round J G2: weeks completed before [wk] (weekDone; legacy weekend gifts count too). */
    private fun weekLevel(s: LifeState, wk: String): Int =
        (s.weekDone.keys + s.weeklyGift.filterValues { it }.keys).count { it < wk }

    /** Review round J G1: dates the album moments as they unlock (one rule: visits + great plays). */
    private fun dateMoments(s0: LifeState, kind: String): Pair<LifeState, Int?> {
        var s = s0
        var newStep: Int? = null
        val seen = (s.guestVisits[kind] ?: 0) + (s.playGreats[kind] ?: 0)
        AsaHomeLifeRoundH.MOMENT_UNLOCKS.forEachIndexed { i, at ->
            val k = "$kind|${i + 1}"
            if (seen >= at && !s.momentDates.containsKey(k)) {
                s = s.copy(momentDates = s.momentDates + (k to today().toString()))
                newStep = i + 1
            }
        }
        return s to newStep
    }

    /**
     * Review round J: Asa's monthly project. Review round K: it is Asa's own: one point per work slot
     * a day ([workHour] = the WORK_HOURS slot she just worked), and the player's care adds a bonus
     * ([workHour] = null, RoundK.CARE_BONUS_PER_DAY a day).
     */
    private fun projectStep(s0: LifeState, workHour: Int?, on: LocalDate = today()): Pair<LifeState, String?> {
        var s = s0
        // review round M P1 2: the project ends when it is complete, not with the calendar month: an
        // unfinished one carries on (points kept) into the next month(s)
        val mo = activeProjectMonth(s)
        val d = on.toString()
        if (s.projectDone.containsKey(mo)) return s to null
        val cut = today().minus(DatePeriod(days = 7)).toString()
        if (workHour != null) {
            val slot = AsaHomeLifeRoundK.slotKey(d, workHour)
            if (workHour !in AsaHomeLifeRoundJ.WORK_HOURS || slot in s.projectSlots) return s to null
            s = s.copy(projectSlots = s.projectSlots.filter { it.substringBefore('|') >= cut } + slot)
        } else {
            val today = s.projectDay[d] ?: 0
            if (today >= AsaHomeLifeRoundK.CARE_BONUS_PER_DAY) return s to null
            s = s.copy(projectDay = s.projectDay.filterKeys { it >= cut } + (d to today + 1))
        }
        val before = s.projectPoints[mo] ?: 0
        val after = before + 1
        val keepFrom = month(today().minus(DatePeriod(months = 13)))
        s = s.copy(projectPoints = s.projectPoints.filterKeys { it >= keepFrom || it == mo } + (mo to after),
            projectSince = s.projectSince.ifEmpty { today().toString() })
        val st0 = AsaHomeLifeRoundJ.stageOf(before)
        val st1 = AsaHomeLifeRoundJ.stageOf(after)
        if (st1 == st0) return s to "point"
        if (st1 >= AsaHomeLifeRoundJ.STAGE_AT.size) {
            s = s.copy(projectDone = s.projectDone + (mo to today().toString()))
            // round L P3 10: a project that comes round again gives its own variant keepsake
            val pj = AsaHomeLifeRoundJ.projectFor(mo)
            s = withKeepsake(s, AsaHomeLifeRoundM.projectKeepsake(pj, s.keepsakes.keys))
            return s to "done"
        }
        return s to "stage:$st1"
    }

    /** Review round M P1 2: the month whose project Asa is on: the oldest unfinished one with points
     *  (within [AsaHomeLifeRoundM.CARRY_MONTHS]), else this month's. */
    private fun activeProjectMonth(s: LifeState, d: LocalDate = today()): String {
        val cur = month(d)
        // the day a carried project finishes it stays on show (its closing line, the keepsake); Asa rests
        s.projectDone.entries.firstOrNull { (m, on) -> m < cur && on == d.toString() }?.let { return it.key }
        // review round N P2 8: no cut-off: the oldest unfinished project with points stays Asa's until done
        return s.projectPoints.filter { (m, p) -> m < cur && p > 0 && !s.projectDone.containsKey(m) }.keys.minOrNull() ?: cur
    }

    /** Review round L: today's WORK_HOURS slots that passed and Asa has not been credited for.
     *  Review round M: the slot of the CURRENT hour is left to the engine (Asa works it live, on screen),
     *  and yesterday's missed slots count too (Asa works every day; a morning player still finishes). */
    private fun creditPassedSlots(s0: LifeState): Pair<LifeState, List<String>> {
        var s = s0
        val d = today().toString()
        val now = hour()
        val moves = mutableListOf<String>()
        // review round N P2 8: Asa works every day; the missed days of the last week count (a once-a-week
        // player's project keeps moving instead of being cut off at yesterday)
        // (never days on or before the last finish: a new project does not inherit the old one's days)
        val lastDone = s.projectDone.values.maxOrNull()
        val days = buildList {
            for (back in AsaHomeLifeRoundN.CREDIT_BACK_DAYS downTo 1) {
                val y = today().minus(DatePeriod(days = back))
                if (s.projectSince.isNotEmpty() && y.toString() >= s.projectSince && (lastDone == null || y.toString() > lastDone)) AsaHomeLifeRoundJ.WORK_HOURS.forEach { add(y to it) }
            }
            AsaHomeLifeRoundJ.WORK_HOURS.filter { it < now }.forEach { add(today() to it) }
        }
        for ((day, h) in days) {
            if (AsaHomeLifeRoundK.slotKey(day.toString(), h) in s.projectSlots) continue
            val (sp, move) = projectStep(s, h, day)
            if (move == null) break   // the project is done
            s = sp
            moves += move
        }
        if (s.projectSince.isEmpty()) s = s.copy(projectSince = d)
        if (moves.isNotEmpty()) {
            val prev = s.projectAway.takeIf { it.substringBefore('|') == d }?.substringAfter('|')?.toIntOrNull() ?: 0
            s = s.copy(projectAway = "$d|${prev + moves.size}")
        }
        return s to moves
    }

    /** Review round I G5: a furniture place or move the host accepted (the decorate goal). */
    suspend fun noteDecorate(userId: String): LifeResult = locked {
        val s1 = weekCount(state(userId), "decorate")
        val (s2, k, g) = awards(userId, s1)
        save(userId, s2)
        LifeResult(justKeepsakes = k, justGoals = g)
    }

    /** Review round I T5: the treat / sit / play act on a guest the player saw here today. */
    private fun presentToday(s: LifeState, kind: String): Boolean =
        "${today()}|$kind" in s.seenVisits ||
            // review round J T3: the live stay counts across midnight (an arrival at 23:59 is still here)
            (s.stays[kind]?.substringAfter('|', "")?.toLongOrNull()?.let { nowMs() - it in 0..STAY_PRESENT_MS } == true)

    /** Review round H: a visit the player saw live (engine arrival or the napping guest), for the weekly goal. */
    private fun seen(s: LifeState, kind: String): LifeState {
        val cut = today().minus(DatePeriod(days = 14)).toString()
        val v = "${today()}|$kind"
        // review round J T3: at most COUNTED_VISITS_PER_DAY per guest per day (a re-sent arrival does not inflate the goal)
        if (s.seenVisits.count { it == v } >= AsaHomeLifeExtras.COUNTED_VISITS_PER_DAY) return s.copy(seenVisits = s.seenVisits.filter { it.substringBefore('|') >= cut })
        return s.copy(seenVisits = s.seenVisits.filter { it.substringBefore('|') >= cut } + v)
    }

    /** Review round H: this week's seen visits and the goal level (weeks completed before this one). */
    private fun weeklyState(s: LifeState, wk: String): Triple<AsaHomeLifeRoundH.WeeklyGoal, Int, List<String>> {
        val level = weekLevel(s, wk)
        // review round I G5: the picked goal (guest or system); the guest goal until a pick
        val goal = AsaHomeLifeRoundI.options(wk, level).firstOrNull { it.id == s.weekPick[wk] } ?: AsaHomeLifeRoundH.weeklyGoal(level)
        val visits = s.seenVisits.filter { v -> runCatching { isoWeek(LocalDate.parse(v.substringBefore('|'))) }.getOrNull() == wk }
        val kinds = visits.map { it.substringAfter('|') }.distinct().sorted()
        val have = when (goal.metric) {
            "kinds" -> kinds.size
            "visits" -> visits.size
            "fav" -> s.favWeek[wk] ?: 0
            "tea_perfect" -> s.weekCounts["$wk|tea_perfect"] ?: 0
            "decorate" -> s.weekCounts["$wk|decorate"] ?: 0
            "read_days" -> s.weekMarks.count { it.startsWith("$wk|read|") }
            "photo_guests" -> s.weekMarks.count { it.startsWith("$wk|photo|") }
            else -> 0
        }
        return Triple(goal, have, kinds)
    }

    // ------------------------------------------------------------------ guests (review r2)

    private fun visitOnce(userId: String, s0: LifeState, kind: String): LifeState {
        var s = s0
        // Review r4: at most 2 visits per guest per day count toward the milestones.
        val dayKey = "$kind|${today()}"
        val counted = s.visitDay[dayKey] ?: 0
        if (counted >= AsaHomeLifeExtras.COUNTED_VISITS_PER_DAY) return s
        val weekAgo = today().minus(DatePeriod(days = 7)).toString()
        s = s.copy(visitDay = s.visitDay.filterKeys { it.substringAfter('|') >= weekAgo } + (dayKey to counted + 1))
        val n = (s.guestVisits[kind] ?: 0) + 1
        s = s.copy(guestVisits = s.guestVisits + (kind to n), lastGuest = "$kind|${today()}", guestLast = s.guestLast + (kind to today().toString()))
        s = bumpMonth(s) { it.copy(guests = it.guests + 1) }
        if (n in AsaHomeLifeExtras.GUEST_MILESTONES && s.gifts.none { it.kind == kind && it.milestone == n }) {
            s = s.copy(gifts = s.gifts + LifeGift(kind, n, AsaHomeLifeExtras.milestoneCoins(n)))
        }
        // Review round G: a met taste (decor no lure asks for) makes a special visit 3x as likely and
        // leaves a small gift once a week per species.
        val week = isoWeek(today())
        val tasteMet = AsaHomeLifeRoundF.tasteFor(kind, week)?.let { AsaHomeLifeRoundF.tasteMet(it, lastPlaced) } == true
        if (tasteMet && s.tasteGift[kind] != week) {
            val m = AsaHomeLifeRoundG.tasteGiftMilestone(week)
            s = s.copy(tasteGift = s.tasteGift + (kind to week))
            if (s.gifts.none { it.kind == kind && it.milestone == m }) s = s.copy(gifts = s.gifts + LifeGift(kind, m, AsaHomeLifeRoundG.TASTE_GIFT_COINS))
        }
        // Review r4: about 5% of counted visits are special and bring a souvenir (deterministic).
        val left = AsaHomeLifeExtras.guest(kind)?.souvenirs.orEmpty().filter { sv -> s.souvenirs.none { it.id == sv.id } }
        val specialPct = AsaHomeLifeExtras.SPECIAL_VISIT_PCT * if (tasteMet) AsaHomeLifeRoundG.TASTE_SPECIAL_MULT else 1
        if (left.isNotEmpty() && roll("special|$userId|$kind|$n") < specialPct) {
            s = s.copy(souvenirs = s.souvenirs + LifeSouvenir(kind, left.first().id, today().toString()))
        }
        return s
    }

    /** Tap to pet a guest: the only thing that counts the "guest" task (and the "pet the kitty" wish). */
    suspend fun pet(userId: String, kind: String): LifeResult = locked {
        if (kind !in AsaHomeLifeExtras.ALBUM_KINDS) return@locked LifeResult(accepted = false, reason = "unknown_guest")
        var s = state(userId)
        s = s.copy(petCount = s.petCount + (kind to (s.petCount[kind] ?: 0) + 1), lastGuest = "$kind|${today()}")
        val (s1, r) = onEvent(userId, s, "guest")
        val (s2, r2) = onEvent(userId, s1, "pet_$kind")
        val before = state(userId).keepsakes.keys
        val (s3, k, g) = awards(userId, s2)
        save(userId, s3)
        r.copy(justTasks = r.justTasks + r2.justTasks, coins = r.coins + r2.coins, wish = r.wish ?: r2.wish, justKeepsakes = k + (s3.keepsakes.keys - before - k), justGoals = g)
    }

    /** The sparkle gift on the rug: 5-10 coins once per guest milestone (ledger key per kind + milestone). */
    suspend fun openGift(userId: String, kind: String, milestone: Int): LifeResult = locked {
        var s = state(userId)
        val g = s.gifts.firstOrNull { it.kind == kind && it.milestone == milestone } ?: return@locked LifeResult(accepted = false, reason = "no_gift")
        if (g.opened) return@locked LifeResult(accepted = false, reason = "opened")
        var coins = 0L
        if (grant(userId, guestGiftKey(userId, kind, milestone), g.coins, "guest_gift_$kind")) coins = g.coins
        val opened = g.copy(opened = true)
        s = s.copy(gifts = s.gifts.map { if (it === g) opened else it })
        save(userId, s)
        LifeResult(coins = coins, gift = opened, story = AsaHomeLifeRoundE.milestoneStory(kind, milestone))
    }

    /** Review round E memory: the last thing bought (shop purchase accepted by Kotlin). */
    suspend fun notePurchase(userId: String, furnitureId: String, name: String): LifeResult = locked {
        val s = state(userId)
        var next = s.copy(lastPurchase = listOf(furnitureId, name.replace('|', ' ').take(40), today().toString()).joinToString("|"))
        // Bought what we were saving for: the goal is reached and cleared.
        if (s.saving.substringBefore('|') == furnitureId) next = next.copy(saving = "")
        save(userId, next)
        LifeResult()
    }

    /** Review round E: a cat visit waits today (the worker's honest "cat" copy). Same roll as [arrive]. */
    private fun catWaiting(userId: String, s: LifeState, date: LocalDate): Boolean {
        val d = date.toString()
        if (s.away.any { it.kind == "cat" && it.date == d && !it.shown }) return true
        if (s.nap.split('|').let { it.size >= 2 && it[0] == "cat" && it[1] == d }) return true
        if ("cat" !in s.lastLures || s.awayDay["cat"] == d) return false
        val raining = AsaHomeLifeExtras.weatherFor(d) == AsaHomeLifeExtras.RAIN
        if (!AsaHomeLifeExtras.guestWeatherOk("cat", raining)) return false
        return roll("away|$userId|cat|$d") < AsaHomeLifeExtras.AWAY_PCT
    }

    /** Review round E: today's arrival callback from what Kotlin remembers (null when nothing fits). */
    fun callbackFor(userId: String, s: LifeState, date: LocalDate, placed: List<String>? = null): Pair<String, String>? {
        val facts = mutableSetOf<String>()
        val yMood = s.mood[date.minus(DatePeriod(days = 1)).toString()].orEmpty()
        when (yMood) {
            "sad" -> facts += "mood_low"
            "stressed" -> { facts += "mood_stressed"; facts += "mood_low" }
            "tired" -> facts += "mood_tired"
            "happy" -> facts += "mood_happy"
            "ok" -> facts += "mood_ok"
        }
        // Review round F: {item} only when it is placed in the room and was bought within 7 days.
        val lp = s.lastPurchase.split('|')
        val boughtOn = lp.getOrNull(2)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        val recent = boughtOn != null && date.toEpochDays() - boughtOn.toEpochDays() in 0..AsaHomeLifeRoundF.ITEM_RECENT_DAYS
        val isPlaced = placed?.contains(lp.getOrNull(0).orEmpty()) == true
        val item = lp.getOrNull(1).orEmpty().takeIf { recent && isPlaced }.orEmpty()
        if (item.isNotEmpty()) facts += "item"
        if (s.streak >= AsaHomeLifeRoundF.DAILY_STREAK) facts += "streak_${AsaHomeLifeRoundF.DAILY_STREAK}"
        s.prefs.forEach { (k, v) -> facts += "pref:$k=$v" }
        val gk = s.lastGuest.substringBefore('|')
        val guest = s.guestNames[gk] ?: AsaHomeLifeExtras.guest(gk)?.let { GUEST_VI[gk] }.orEmpty()
        if (guest.isNotEmpty()) facts += "guest"
        val story = s.stories.entries.filter { it.value.doneDate.isNotEmpty() }.maxByOrNull { it.value.doneDate }
            ?.let { e -> AsaHomeLifeContent.STORIES.firstOrNull { it.id == e.key }?.name }.orEmpty()
        if (story.isNotEmpty()) facts += "story"
        // Review round G: a story finished 2-10 days ago with a pick -> Asa recalls the pick.
        var picked = ""
        var pickedStory = ""
        s.storyFinished.entries.filter { (k, v) -> s.storyChoice.containsKey(k) && runCatching { LocalDate.parse(v) }.getOrNull()?.let { (date.toEpochDays() - it.toEpochDays()).toInt() in AsaHomeLifeRoundG.STORY_CALLBACK_MIN_DAYS..AsaHomeLifeRoundG.STORY_CALLBACK_MAX_DAYS } == true }
            .maxByOrNull { it.value }?.let { e ->
                picked = AsaHomeLifeRoundF.CHOICES[e.key]?.options?.getOrNull(s.storyChoice[e.key] ?: -1).orEmpty()
                pickedStory = AsaHomeLifeContent.STORIES.firstOrNull { it.id == e.key }?.name.orEmpty()
                if (picked.isNotEmpty() && pickedStory.isNotEmpty()) facts += "story_choice"
            }
        when {
            s.daysAway >= 7 -> facts += "days_7"
            s.daysAway >= 3 -> facts += "days_3"
            s.daysAway == 2 -> facts += "days_2"
            s.daysAway == 1 -> facts += "days_1"
        }
        val used = s.callbacks.values.map { it.substringBefore('|') }.toSet()
        val fits = (AsaHomeLifeRoundE.CALLBACKS + AsaHomeLifeRoundF.PREF_CALLBACKS + AsaHomeLifeRoundG.STORY_CALLBACK).filter { facts.containsAll(it.needs) }
        if (fits.isEmpty()) return null
        // Feelings first (a low mood or a long absence), then a fresh memory over a repeated one.
        val ranked = fits.sortedWith(compareBy({ if (it.needs.any { n -> n == "mood_low" || n == "mood_stressed" || n == "days_3" || n == "days_7" }) 0 else 1 }, { if (it.id in used) 1 else 0 }))
        val top = ranked.takeWhile { a -> ranked.first().let { b -> (a.id in used) == (b.id in used) && a.needs.any { n -> n.startsWith("mood_l") || n.startsWith("mood_s") || n == "days_3" || n == "days_7" } == b.needs.any { n -> n.startsWith("mood_l") || n.startsWith("mood_s") || n == "days_3" || n == "days_7" } } }
        val pick = top[seedOf("cb|$userId|$date").mod(top.size)]
        val text = pick.text.replace("{mood}", AsaHomeLifeRoundE.MOOD_WORD[yMood].orEmpty()).replace("{item}", item)
            .replace("{guest}", guest).replace("{choice}", picked).replace("{story}", if (pick.id == AsaHomeLifeRoundG.STORY_CALLBACK.id) pickedStory else story).replace("{days}", s.daysAway.toString())
        return pick.id to text.replaceFirstChar { it.uppercase() }
    }

    /** Review round E: today's 3 sit exchanges (not heard lately, seeded per day). */
    fun talksFor(userId: String, s: LifeState, date: LocalDate): List<AsaHomeLifeRoundE.Talk> {
        // Review round F: ~60 exchanges; a follow-up whose earlier answer is known comes first.
        val open = AsaHomeLifeRoundF.TALKS_F.filter { it.after.isNotEmpty() && AsaHomeLifeRoundF.prefMet(s.prefs, it.after) && it.talk.id !in s.talkSeen }.map { it.talk }
        val plain = (AsaHomeLifeRoundE.TALKS + AsaHomeLifeRoundF.TALKS_F.filter { it.after.isEmpty() }.map { it.talk })
        val fresh = plain.filter { it.id !in s.talkSeen }.ifEmpty { plain }
        val rng = Random(seedOf("talk|$userId|$date|${s.talkSeen.size}"))
        // Review round H: a talk about a guest you sat with comes first until it is answered.
        val guest = s.guestTalks.mapNotNull { AsaHomeLifeRoundH.GUEST_TALKS[it] }.filter { it.id !in s.talkSeen }.take(1)
        return (guest + open.shuffled(rng).take(1) + fresh.shuffled(rng)).distinctBy { it.id }.take(3)
    }

    /**
     * Entering the room: offline guest visits and the "Hôm nay Asa đã…" return card, both
     * deterministic from (user, date, clock, lures). Runs in Kotlin only; the engine is not needed.
     * [lures] = guest kinds whose furniture is in the room; [slot] = the app schedule slot name.
     */
    suspend fun arrive(userId: String, lures: Set<String>, slot: String = "", caps: Set<String>? = null, placed: List<String>? = null): LifeResult = locked {
        var s = state(userId)
        val now = nowMs()
        val date = today()
        val d = date.toString()
        // Review r3: the first arrive of the day fixes today's tasks for what this room can do.
        // Review r4: Kotlin computes today's weather (same date hash as the engine) and filters on it.
        val raining = AsaHomeLifeExtras.weatherFor(d) == AsaHomeLifeExtras.RAIN
        // Review round G: placed decor first, so this arrive's visits already see the guest tastes.
        if (placed != null) lastPlaced = placed
        // Review round E memory: days since the previous visit, fixed at today's first arrive.
        if (s.lastVisitDate != d) {
            val prev = s.lastVisitDate.takeIf { it.isNotEmpty() }?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            val gap = prev?.let { (date.toEpochDays() - it.toEpochDays()).toInt().coerceAtLeast(0) } ?: 0
            // Review round F: a real streak (days in a row) for cb_daily_2.
            s = s.copy(lastVisitDate = d, daysAway = gap, streak = if (gap == 1) s.streak + 1 else 1)
        }
        // Review round F: a seasonal event running today gives its keepsake on any visit (reward only).
        AsaHomeLifeRoundF.eventOn(date)?.let { ev ->
            if (!s.seasonEvents.containsKey(ev.id + "|" + date.year)) s = s.copy(seasonEvents = s.seasonEvents + ((ev.id + "|" + date.year) to d))
            // Review round H: the tree-top star is earned by placing it, not by visiting.
            if (ev.id != "xmas") s = withKeepsake(s, ev.keepsake.id)
            // Review round G: each season unlocks its own diary page on a visit during it.
            // review round K: the Tết page waits for mùng 1 (no page dated before Tết)
            val tetOk = ev.id != "tet" || (AsaHomeLifeRoundJ.tetOffset(date) ?: 0) >= 0
            AsaHomeLifeRoundG.EVENT_PAGES[ev.id]?.let { pg -> if (pg.id !in s.pages && tetOk) s = s.copy(pages = s.pages + (pg.id to d)) }
        }
        // Review round H: the Christmas chain moves by a tap on the tree (LOCAL_SET xmas/hang), not on arrive.
        s = s.copy(lastLures = lures.sorted())
        val needTasks = caps != null && !s.taskSet.containsKey(d)
        val last = s.lastSeenMs
        val awayKinds = mutableListOf<String>()
        if (last > 0L && now - last >= AsaHomeLifeExtras.AWAY_MIN_MS) {
            // Review round F: the away loop order is a seeded draw weighted toward the least recently seen.
            for (kind in AsaHomeLifeRoundF.lruOrder(lures.sorted(), s.guestLast, date, seedOf("awayorder|$userId|$d"))) {
                if (s.awayDay[kind] == d) continue
                s = s.copy(awayDay = s.awayDay + (kind to d))
                if (!AsaHomeLifeExtras.guestWeatherOk(kind, raining)) continue
                val pct = AsaHomeLifeExtras.AWAY_PCT + if (kind == "rabbit" && caps != null && "rabbit_plant" in caps) AsaHomeLifeExtras.RABBIT_PLANT_BONUS else 0
                if (roll("away|$userId|$kind|$d") >= pct) continue
                s = visitOnce(userId, s, kind)
                if (!s.guests.containsKey(kind)) s = s.copy(guests = s.guests + (kind to d))
                AsaHomeLifeExtras.guest(kind)?.keepsake?.takeIf { it.isNotEmpty() }?.let { s = withKeepsake(s, it) }
                s = s.copy(away = s.away + LifeAway(kind, d))
                awayKinds += kind
            }
        }
        if (last > 0L && now - last >= 2L * 60 * 60 * 1000 && !s.returnCards.containsKey(d)) {
            val zone = time.snapshot().zone
            val fromMs = maxOf(last, now - 18L * 60 * 60 * 1000)
            val buckets = mutableListOf<String>()
            var t = fromMs
            while (t <= now) {
                val b = AsaHomeLifeExtras.bucketOf(kotlinx.datetime.Instant.fromEpochMilliseconds(t).toLocalDateTime(zone).hour)
                if (b !in buckets) buckets += b
                t += 60L * 60 * 1000
            }
            // Review r3: only what the room supports; a clear and a rainy line per bucket ("clear/rain"
            // when they differ), the engine shows the one that matches its weather.
            val ids = buckets.takeLast(3).map { b ->
                val seed = seedOf("did|$userId|$d|$b")
                val clear = AsaHomeLifeExtras.didPool(b, caps, raining = false).let { it[seed.mod(it.size)].id }
                val rain = AsaHomeLifeExtras.didPool(b, caps, raining = true).let { it[seed.mod(it.size)].id }
                if (clear == rain) clear else "$clear/$rain"
            }.toMutableList()
            if (slot.uppercase().let { "WORK" in it || "OFFICE" in it } && ids.size < 3) ids += AsaHomeLifeExtras.DID_WORK.id
            if (ids.isNotEmpty()) s = s.copy(returnCards = s.returnCards + (d to ids))
        }
        // Review round E: one guaranteed live meeting a day. A lure in the room and a guest that just
        // visited (this arrive) or can come now: it stays napping when the room opens.
        if (lures.isNotEmpty() && s.nap.split('|').getOrNull(1) != d) {
            val kind = awayKinds.firstOrNull() ?: AsaHomeLifeRoundF.lruOrder(lures.sorted(), s.guestLast, date, seedOf("nap|$userId|$d")).firstOrNull { k ->
                AsaHomeLifeExtras.guestWeatherOk(k, raining) && AsaHomeLifeExtras.guestTimeOk(k, io.github.tavantuan24.asalife.asahome.bridge.AsaHomeAmbient.lighting(hour())) &&
                    AsaHomeLifeExtras.guest(k)?.hasSprite != false
            }
            if (kind != null) {
                if (kind !in awayKinds) {
                    s = visitOnce(userId, s, kind)
                    if (!s.guests.containsKey(kind)) s = s.copy(guests = s.guests + (kind to d))
                }
                s = s.copy(nap = "$kind|$d|${now + AsaHomeLifeRoundE.NAP_WINDOW_MS}", lastGuest = "$kind|$d")
                s = seen(s, kind)   // review round H: the napping guest is met live when the room opens
            }
        }
        if (needTasks) {
            val done = s.tasksDone[d] ?: emptyList()
            val guestNow = s.nap.split('|').getOrNull(1) == d || awayKinds.isNotEmpty()
            s = s.copy(taskSet = s.taskSet + (d to tasksFor(userId, date, caps, hour(), done, raining, guestNow).map { it.id }))
        }
        // Review round H: the wish is fixed after the tasks, so it never repeats one of them.
        if (caps != null && !s.wishSet.containsKey(d)) {
            val busy = todaysTasks(userId, s, date).map { it.event }.toSet()
            s = s.copy(wishSet = (s.wishSet.filterKeys { it >= date.minus(DatePeriod(days = 7)).toString() }) + (d to wishFor(userId, date, caps, hour(), raining, busy).id))
        }
        if (!s.callbacks.containsKey(d)) {
            callbackFor(userId, s, date, placed)?.let { (id, text) ->
                s = s.copy(callbacks = (s.callbacks.filterKeys { it >= date.minus(DatePeriod(days = 14)).toString() }) + (d to "$id|$text"))
            }
        }
        // Review round L: Asa works whether or not the app is open; on open / sync Kotlin credits today's
        // slots whose hour has come (up to WORK_HOURS.size) and remembers how many for the away line.
        val (sw, credited) = creditPassedSlots(s)
        s = sw
        val before = state(userId).keepsakes.keys
        val (s2, k, g) = awards(userId, s)
        save(userId, s2)
        LifeResult(away = awayKinds, justKeepsakes = k + (s2.keepsakes.keys - before - k), justGoals = g,
            project = credited.lastOrNull { it == "done" || it.startsWith("stage:") } ?: credited.lastOrNull())
    }

    /** The engine showed the "Lúc bạn vắng…" message. */
    suspend fun awaySeen(userId: String): LifeResult = locked {
        val s = state(userId)
        save(userId, s.copy(away = s.away.map { it.copy(shown = true) }))
        LifeResult()
    }

    // ------------------------------------------------------------------ operation ids (review r2)

    /** A result already produced for [op] (engine resend after a reconnect), or null. */
    suspend fun replay(userId: String, op: String): LifeResult? = locked {
        if (op.isBlank()) return@locked null
        state(userId).ops.lastOrNull { it.id == op }?.let { resultFromJson(it.result) }
    }

    /**
     * Review r3: the action and its op id are applied in ONE locked save. A resend of [op] gets
     * the cached answer; otherwise [action] runs with its saves held in memory, the op is
     * recorded, and the file is written once. If that write fails nothing is kept (memory is
     * rolled back, the op is not recorded) and the engine gets `reason = "io"` so a resend
     * applies cleanly. Wallet grants are idempotent by ledger key, so a retry never pays twice.
     */
    suspend fun applyOnce(userId: String, op: String?, action: suspend () -> LifeResult): LifeResult = locked {
        // Review round E (tech 1): while the store cannot be read nothing may run, or the action would
        // live only in memory and be lost. The engine keeps the op and retries later.
        load()
        if (writesBlocked) return@locked LifeResult(accepted = false, reason = "storage")
        if (op.isNullOrBlank()) return@locked action()
        state(userId).ops.lastOrNull { it.id == op }?.let { cached -> resultFromJson(cached.result)?.let { return@locked it } }
        val before = file
        batch++
        val r = try {
            action()
        } catch (e: Throwable) {
            file = before
            throw e
        } finally {
            batch--
        }
        val s = state(userId)
        try {
            // Review round E: the write is not abandoned half way by a cancelled caller.
            withContext(kotlinx.coroutines.NonCancellable) { save(userId, s.copy(ops = (s.ops + LifeOp(op, resultJson(r).toString())).takeLast(MAX_OPS))) }
            r
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            log("life: save failed, action rolled back (${e.message})")
            file = before
            LifeResult(accepted = false, reason = "io")
        }
    }

    @Deprecated("Review r3: use applyOnce (one save for the action and its op)")
    suspend fun remember(userId: String, op: String, r: LifeResult) = locked {
        if (op.isBlank()) return@locked
        val s = state(userId)
        if (s.ops.any { it.id == op }) return@locked
        save(userId, s.copy(ops = (s.ops + LifeOp(op, resultJson(r).toString())).takeLast(MAX_OPS)))
    }

    suspend fun setShelf(userId: String, ids: List<String>): LifeResult = locked {
        val s = state(userId)
        val keep = ids.distinct().filter { it in s.keepsakes }.take(AsaHomeLifeContent.SHELF_SLOTS)
        save(userId, s.copy(shelf = keep))
        LifeResult()
    }

    /** Opening a month's memory book page (the first one ever gives the "memory book" keepsake). */
    suspend fun openMemory(userId: String, month: String): LifeResult = locked {
        var s = state(userId)
        val m = s.months[month] ?: return@locked LifeResult(accepted = false, reason = "empty")
        s = s.copy(months = s.months + (month to m.copy(opened = true)))
        // Review r3: the keepsake is for looking back, so only a month that is over counts.
        if (month < month(today())) s = withKeepsake(s, "memory_book")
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
        // review round J G3: perfect teas unlock the recipe card and the tea set
        if ((s.perfectCount["tea"] ?: 0) >= AsaHomeLifeRoundJ.TEA_CARD_AT) s = withKeepsake(s, "card_tea_lotus")
        if ((s.perfectCount["tea"] ?: 0) >= AsaHomeLifeRoundJ.TEA_SET_AT) s = withKeepsake(s, "tea_set_porcelain")
        if (bondLevel(userId, s.carePoints) >= 7) s = withKeepsake(s, "star_jar")
        // Review r2: endless season levels after bond level 7, every 60 points (diary page or line, no coins).
        val season = AsaHomeLifeExtras.seasonOf(bondPoints(userId, s.carePoints))
        while (s.season < season) {
            val n = s.season + 1
            // Review r4: every season level also unlocks a line pool Asa really uses.
            val pool = AsaHomeLifeExtras.seasonPoolFor(n).id
            if (pool !in s.seasonPools) s = s.copy(seasonPools = s.seasonPools + pool)
            s = if (n % 2 == 1) {
                s.copy(season = n, pages = s.pages + ("season_$n" to today().toString()))
            } else {
                val lines = AsaHomeLifeExtras.SEASON_LINES
                s.copy(season = n, seasonLines = s.seasonLines + (n.toString() to lines[(n / 2 - 1).mod(lines.size)]))
            }
        }
        // Review round G: the new three get a second keepsake at their 10th visit.
        AsaHomeLifeRoundG.SECOND_KEEPSAKE.forEach { (kind, k) -> if ((s.guestVisits[kind] ?: 0) >= AsaHomeLifeRoundG.SECOND_KEEPSAKE_AT) s = withKeepsake(s, k) }
        // Review round G: 3 different species this ISO week -> a gift on the weekend.
        val today = today()
        val wk = isoWeek(today)
        // Review round H: the goal escalates week by week and counts only visits the player saw.
        val (goal, have, _) = weeklyState(s, wk)
        // Review round I G5: a completed goal (any day) gives the week's stamp and the next set piece.
        if (have >= goal.need && !s.weekDone.containsKey(wk)) {
            val n = s.weekDone.values.count { it.isNotEmpty() }
            // review round J G2: after the reading nook the sets rotate (tea corner, rain nook)
            val piece = AsaHomeLifeRoundJ.pieceFor(n)
            val ok = piece.isNotEmpty() && runCatching { grantFurniture(userId, AsaHomeLifeRoundI.grantId(wk), piece) }.getOrDefault(false)
            s = s.copy(weekDone = s.weekDone + (wk to if (ok) piece else ""), weekGoal = s.weekGoal + (wk to goal.metric))
        }
        // review round J G2: the gift comes when the goal completes, any day (it waits unopened
        // until the next visit); weekday players are no longer left out.
        if (have >= goal.need && s.weeklyGift[wk] != true) {
            val m = AsaHomeLifeRoundG.weeklyGiftMilestone(wk)
            val level = weekLevel(s, wk)
            s = s.copy(weeklyGift = s.weeklyGift + (wk to true))
            if (s.gifts.none { it.kind == AsaHomeLifeRoundG.WEEKLY_GIFT_KIND && it.milestone == m }) s = s.copy(gifts = s.gifts + LifeGift(AsaHomeLifeRoundG.WEEKLY_GIFT_KIND, m, AsaHomeLifeRoundH.weeklyCoins(level)))
        }
        val care = c.values.sum()
        val goals = mutableMapOf<String, Boolean>(
            "care_10" to (care >= 10), "care_50" to (care >= 50), "care_100" to (care >= 100),
            "tea_25" to ((c["tea"] ?: 0) >= 25), "cook_15" to ((c["cook"] ?: 0) >= 15),
            "read_25" to ((c["read"] ?: 0) >= 25), "sit_25" to ((c["sit"] ?: 0) >= 25),
            "photo_25" to (s.months.values.sumOf { it.photos } >= 25 || s.photos.size >= 25),
            // review round H: "Gặp đủ 3 vị khách" retired (guests_6 covers it)
            "guests_6" to (s.guests.keys.containsAll(AsaHomeLifeRoundG.SIX_KINDS)),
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

    /** Review r4: the guest rules as data (needs, hours, rain), the engine's single source when present. */
    private fun guestRulesJson(): JsonObject = buildJsonObject {
        AsaHomeLifeExtras.GUESTS.forEach { g ->
            put(g.kind, buildJsonObject {
                put("hours", buildJsonArray { g.hours.sorted().forEach { add(JsonPrimitive(it)) } })
                put("rainOk", g.rainOk)
                put("sprite", g.hasSprite)
                g.needs?.let { needs ->
                    put("needs", buildJsonArray {
                        needs.forEach { n ->
                            add(buildJsonObject {
                                put("prefixes", buildJsonArray { n.prefixes.forEach { add(JsonPrimitive(it)) } })
                                put("min", n.min)
                                put("exclude", buildJsonArray { n.exclude.forEach { add(JsonPrimitive(it)) } })
                            })
                        }
                    })
                }
            })
        }
    }

    /** Round G: chapter text with both choices' echoes. */
    private fun chapterTextG(s: LifeState, storyId: String, i: Int, base: String): String {
        // Review round H: a branch replaces the chapter for the first choice's pick (the teapot is found where you guessed).
        val pick = s.storyChoice[storyId] ?: -1
        val t = AsaHomeLifeRoundH.branchText(storyId, i, pick) ?: AsaHomeLifeRoundF.chapterText(storyId, i, base, pick)
        val e2 = AsaHomeLifeRoundG.echo2(storyId, i, s.storyChoice[AsaHomeLifeRoundG.choice2Key(storyId)] ?: -1)
        return if (e2.isEmpty()) t else "$t $e2"
    }

    /** Round F: the furniture placed at the last arrive (guest tastes, {item}); memory only. */
    @Volatile var lastPlaced: List<String> = emptyList()

    /** Round F: the player's pick in a story's one choice (LOCAL_SET section "storyChoice"). */
    suspend fun storyChoice(userId: String, storyId: String, option: Int): LifeResult = locked {
        val c = (if (storyId.endsWith("#2")) AsaHomeLifeRoundG.CHOICES2[storyId.removeSuffix("#2")] else AsaHomeLifeRoundF.CHOICES[storyId]) ?: return@locked LifeResult(accepted = false, reason = "unknown_story")
        if (option !in c.options.indices) return@locked LifeResult(accepted = false, reason = "bad_option")
        val s = state(userId)
        if (s.storyChoice.containsKey(storyId)) return@locked LifeResult(accepted = false, reason = "chosen")
        save(userId, s.copy(storyChoice = s.storyChoice + (storyId to option), flags = s.flags + (AsaHomeLifeRoundJ.storyFlag(storyId, option) to true)))
        LifeResult()
    }

    suspend fun snapshot(userId: String): JsonObject = locked {
        var s = state(userId)
        val date = today()
        val week = isoWeek(date)
        val sid = currentStoryId(s)
        val st = s.stories[sid] ?: LifeStory()
        val story = AsaHomeLifeContent.STORIES.first { it.id == sid }
        val wish = todaysWish(userId, s, date)
        buildJsonObject {
            put("storage", if (writesBlocked) "blocked" else "ok")   // review r3: the engine shows a note
            // review r4: Kotlin's weather for today and the guest rules, so both sides agree
            put("weather", AsaHomeLifeExtras.weatherFor(date.toString()))
            put("guestRules", guestRulesJson())
            put("souvenirs", buildJsonArray {
                s.souvenirs.forEach { sv ->
                    val def = AsaHomeLifeExtras.guest(sv.kind)?.souvenirs?.firstOrNull { it.id == sv.id }
                    add(buildJsonObject { put("id", sv.id); put("kind", sv.kind); put("date", sv.date); put("name", def?.name ?: sv.id); put("nameEn", def?.nameEn ?: sv.id) })
                }
            })
            put("seasonPools", buildJsonArray {
                s.seasonPools.forEach { id ->
                    AsaHomeLifeExtras.SEASON_POOLS.firstOrNull { it.id == id }?.let { p ->
                        add(buildJsonObject {
                            put("id", p.id); put("name", p.name); put("nameEn", p.nameEn)
                            put("lines", buildJsonArray { p.lines.forEach { add(JsonPrimitive(it)) } })
                            put("linesEn", buildJsonArray { p.linesEn.forEach { add(JsonPrimitive(it)) } })
                        })
                    }
                }
            })
            put("date", date.toString())
            // review round F: preferences, the seasonal event, guest tastes this week
            put("prefs", JsonObject(s.prefs.mapValues { JsonPrimitive(it.value) }))
            put("streak", s.streak)
            AsaHomeLifeRoundF.eventOn(date)?.let { ev ->
                put("event", buildJsonObject {
                    // review round K: before mùng 1 it is "Sắp Tết" and no line says Tết is here already
                    val soon = ev.id == "tet" && (AsaHomeLifeRoundJ.tetOffset(date) ?: 0) < 0
                    put("id", ev.id); put("name", if (soon) AsaHomeLifeRoundK.TET_SOON_NAME else ev.name); put("nameEn", if (soon) AsaHomeLifeRoundK.TET_SOON_NAME_EN else ev.nameEn); put("decor", ev.decor)
                    put("soon", soon)
                    put("lines", buildJsonArray { ev.lines.filterIndexed { i, l -> !soon || AsaHomeLifeRoundK.tetLineOk(l) }.forEach { add(JsonPrimitive(it)) } })
                    put("linesEn", buildJsonArray { ev.linesEn.filterIndexed { i, _ -> !soon || AsaHomeLifeRoundK.tetLineOk(ev.lines.getOrElse(i) { "" }) }.forEach { add(JsonPrimitive(it)) } })
                    put("keepsake", ev.keepsake.id); put("wish", ev.wish.id)
                    // review round H: day index (rain: inside the spell) and whether today is the event wish's day
                    val day = AsaHomeLifeRoundF.eventDay(ev.id, date)
                    put("day", day); put("wishDay", AsaHomeLifeRoundH.eventWishDay(day))
                })
            }
            put("guestTastes", buildJsonArray {
                AsaHomeLifeExtras.VISIBLE_GUESTS.forEach { g ->
                    AsaHomeLifeRoundF.tasteFor(g.kind, week)?.let { tt ->
                        add(buildJsonObject {
                            put("kind", g.kind); put("id", tt.id); put("text", tt.text); put("line", tt.met)
                            put("met", AsaHomeLifeRoundF.tasteMet(tt, lastPlaced))
                            put("stayMult", AsaHomeLifeRoundG.TASTE_STAY_MULT)
                        })
                    }
                }
            })
            // review round E: memory, sit exchanges, names, the live meeting, the saving goal
            s.callbacks[date.toString()]?.let { c -> put("callback", buildJsonObject { put("id", c.substringBefore('|')); put("text", c.substringAfter('|')) }) }
            put("daysAway", s.daysAway)
            s.mood[date.minus(DatePeriod(days = 1)).toString()]?.let { put("moodYesterday", it) }
            put("talks", buildJsonArray {
                talksFor(userId, s, date).forEach { tk ->
                    add(buildJsonObject {
                        put("id", tk.id); put("ask", tk.ask)
                        put("replies", buildJsonArray { tk.replies.forEach { r -> add(buildJsonObject { put("text", r.text); put("answer", r.answer) }) } })
                    })
                }
            })
            put("guestNames", JsonObject(s.guestNames.mapValues { JsonPrimitive(it.value) }))
            s.nap.split('|').takeIf { it.size == 3 && it[1] == date.toString() }?.let { n ->
                put("napping", buildJsonObject { put("kind", n[0]); put("untilMs", n[2].toLongOrNull() ?: 0L) })
            }
            s.saving.split('|').takeIf { it.size == 3 }?.let { sv ->
                put("saving", buildJsonObject { put("id", sv[0]); put("name", sv[1]); put("price", sv[2].toLongOrNull() ?: 0L) })
            }
            s.lastPurchase.split('|').takeIf { it.size == 3 }?.let { lp -> put("lastPurchase", buildJsonObject { put("id", lp[0]); put("name", lp[1]); put("date", lp[2]) }) }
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
                todaysTasks(userId, s, date).forEach { t ->
                    add(buildJsonObject {
                        put("id", t.id); put("name", t.name); put("nameEn", t.nameEn); put("reward", t.reward)
                        put("done", taskDone(userId, s, date, t.id)); put("action", AsaHomeLifeExtras.actionFor(t.id))
                    })
                }
            })
            put("quest", buildJsonObject {
                val arc = arcOf(s, story.id)
                put("week", week); put("story", story.id); put("name", arc?.name ?: story.name); put("nameEn", arc?.nameEn ?: story.nameEn)
                arc?.let { put("arc", it.id) }
                put("read", st.read); put("total", chaptersOf(s, story.id)); put("reward", AsaHomeLifeContent.QUEST_REWARD)
                // review round J: cycle 2 = one epilogue chapter per story, remembering choices across stories
                put("epilogue", epilogue(s, story.id))
                put("rewarded", st.rewarded); put("canRead", canReadChapter(s)); put("keepsake", story.keepsake)
                put("readToday", s.storyDay[date.toString()] ?: 0); put("perDay", chaptersPerDay(date)); put("cycle", st.cycle)
                // review round F: the second story of a week pays about half; one choice; two beats
                put("secondReward", AsaHomeLifeRoundF.SECOND_STORY_REWARD)
                if (arc == null) AsaHomeLifeRoundF.CHOICES[story.id]?.let { c ->
                    put("choice", buildJsonObject {
                        put("at", c.at); put("ask", c.ask)
                        put("options", buildJsonArray { c.options.forEach { add(JsonPrimitive(it)) } })
                        s.storyChoice[story.id]?.let { put("picked", it) }
                    })
                }
                if (arc == null) AsaHomeLifeRoundG.CHOICES2[story.id]?.let { c ->
                    put("choice2", buildJsonObject {
                        put("at", c.at); put("ask", c.ask); put("key", AsaHomeLifeRoundG.choice2Key(story.id))
                        put("options", buildJsonArray { c.options.forEach { add(JsonPrimitive(it)) } })
                        s.storyChoice[AsaHomeLifeRoundG.choice2Key(story.id)]?.let { put("picked", it) }
                    })
                }
                put("beats", buildJsonArray {
                    if (arc == null) AsaHomeLifeRoundF.BEATS[story.id].orEmpty().forEach { b -> add(buildJsonObject { put("chapter", b.chapter); put("prop", b.prop); put("pose", b.pose) }) }
                })
                // Review r3: no 60 xu promise when this ISO week already paid; the story finished
                // today stays readable until tomorrow; every finished story can be read again.
                put("weekPaid", granted(questKey(userId, week)))
                // review round E: the next story waits for the next ISO Monday (rereading stays open)
                if (!storyOpen(s, date)) put("nextRelease", s.storyRelease)
                s.stories.entries.firstOrNull { it.value.doneDate == date.toString() && it.key != story.id }?.let { put("finishedToday", it.key) }
                put("finished", buildJsonArray {
                    AsaHomeLifeContent.STORIES.filter { f -> (s.stories[f.id]?.let { it.rewarded || it.doneDate.isNotEmpty() || it.cycle > 0 }) == true }.forEach { f ->
                        add(buildJsonObject {
                            put("id", f.id); put("name", f.name); put("nameEn", f.nameEn); put("keepsake", f.keepsake)
                            s.stories[f.id]?.doneDate?.takeIf { it.isNotEmpty() }?.let { put("date", it) }
                            put("chapters", buildJsonArray {
                                f.chapters.forEachIndexed { i, ch -> add(buildJsonObject { put("title", ch.title); put("titleEn", ch.titleEn); put("text", chapterTextG(s, f.id, i, ch.text)); put("textEn", ch.textEn) }) }
                            })
                            // review round J: a cycle-2 story keeps its epilogue (with the remembered choices)
                            if (epilogue(s, f.id) && (s.stories[f.id]?.read ?: 0) >= 1) AsaHomeLifeRoundJ.EPILOGUES[f.id]?.let { e ->
                                val shown = epilogueShown(s, f.id)
                                put("epilogue", buildJsonObject { put("title", shown[0]); put("titleEn", shown[1]); put("text", shown[2]) })
                            }
                        })
                    }
                })
                put("chapters", buildJsonArray {
                    if (arc != null) {
                        arc.chapters.take(st.read).forEach { ch -> add(buildJsonObject { put("title", ch.title); put("titleEn", ch.titleEn); put("text", ch.text); put("textEn", ch.textEn); put("arc", true) }) }
                    } else if (epilogue(s, story.id)) {
                        AsaHomeLifeRoundJ.EPILOGUES[story.id]?.let { e -> if (st.read >= 1) { val shown = epilogueShown(s, story.id); add(buildJsonObject { put("title", shown[0]); put("titleEn", shown[1]); put("text", shown[2]); put("textEn", ""); put("epilogue", true) }) } }
                    } else story.chapters.take(st.read).forEachIndexed { i, ch ->
                        add(buildJsonObject { put("title", ch.title); put("titleEn", ch.titleEn); put("text", chapterTextG(s, story.id, i, ch.text)); put("textEn", ch.textEn) })
                    }
                })
            })
            put("keepsakes", buildJsonArray {
                AsaHomeLifeContent.KEEPSAKES.forEach { k ->
                    add(buildJsonObject {
                        put("id", k.id); put("name", k.name); put("nameEn", k.nameEn); put("hint", k.hint); put("hintEn", k.hintEn)
                        s.keepsakes[k.id]?.let { put("date", it) }
                        // Review round G: a story keepsake comes in the variant its choice picked.
                        AsaHomeLifeContent.STORIES.firstOrNull { it.keepsake == k.id }?.let { st0 ->
                            s.storyChoice[st0.id]?.let { v -> put("variant", v); AsaHomeLifeRoundG.VARIANT_NAMES[k.id]?.getOrNull(v)?.let { put("variantName", it) } }
                        }
                    })
                }
            })
            put("shelf", buildJsonArray { s.shelf.forEach { add(JsonPrimitive(it)) } })
            // review round G: the Christmas chain and the weekly goal
            if (AsaHomeLifeRoundF.inWindow("xmas", date) || s.xmasDays.containsKey(AsaHomeLifeRoundG.chainKey(date.year))) {
                val y = AsaHomeLifeRoundG.xmasYear(date)
                val n = s.xmasDays[AsaHomeLifeRoundG.chainKey(y)].orEmpty().size.coerceAtMost(AsaHomeLifeRoundG.ORNAMENT_DAYS)
                put("xmas", buildJsonObject {
                    put("ornaments", n); put("total", AsaHomeLifeRoundG.ORNAMENT_DAYS); put("active", AsaHomeLifeRoundF.inWindow("xmas", date))
                    put("starReady", n >= AsaHomeLifeRoundG.ORNAMENT_DAYS); put("starFlag", AsaHomeLifeRoundG.starFlag(y))
                    put("starPlaced", s.flags[AsaHomeLifeRoundG.starFlag(y)] == true)
                    // review round H: one ornament per tap on the tree per day; chapter 7 comes with the star
                    val hung = date.toString() in s.xmasDays[AsaHomeLifeRoundG.chainKey(y)].orEmpty()
                    put("hungToday", hung)
                    put("canHang", AsaHomeLifeRoundF.inWindow("xmas", date) && !hung && n < AsaHomeLifeRoundG.ORNAMENT_DAYS)
                    put("starCoins", "${AsaHomeLifeRoundH.STAR_COINS_MIN}-${AsaHomeLifeRoundH.STAR_COINS_MIN + AsaHomeLifeRoundH.STAR_COINS_SPAN - 1}")
                    val placed = s.flags[AsaHomeLifeRoundG.starFlag(y)] == true
                    put("chapters", buildJsonArray {
                        AsaHomeLifeRoundG.XMAS_STORY.filter { it.at <= n && it.at < AsaHomeLifeRoundG.ORNAMENT_DAYS }.forEach { c -> add(buildJsonObject { put("at", c.at); put("title", c.title); put("text", c.text) }) }
                        if (placed) AsaHomeLifeRoundH.STAR_CHAPTER.let { c -> add(buildJsonObject { put("at", c.at); put("title", c.title); put("text", c.text) }) }
                    })
                })
            }
            // review round J: the Tết chain
            AsaHomeLifeRoundJ.tetDate(date)?.let { tet ->
                val off = AsaHomeLifeRoundJ.tetOffset(date) ?: 0
                val y = tet.year.toString()
                val days = s.tetDays[AsaHomeLifeRoundJ.tetKey(tet.year)].orEmpty()
                put("tet", buildJsonObject {
                    put("active", true); put("date", tet.toString()); put("offset", off)
                    put("label", AsaHomeLifeRoundJ.lunarLabel(off)); put("labelEn", AsaHomeLifeRoundJ.lunarLabelEn(off))
                    put("fruits", days.size); put("full", AsaHomeLifeRoundJ.TRAY_FULL); put("max", AsaHomeLifeRoundJ.TRAY_MAX)
                    put("fruitIds", buildJsonArray { AsaHomeLifeRoundJ.FRUITS.take(days.size).forEach { add(JsonPrimitive(it.id)) } })
                    put("fruitNames", buildJsonArray { AsaHomeLifeRoundJ.FRUITS.take(days.size).forEach { add(JsonPrimitive(it.name)) } })
                    put("trayToday", date.toString() in days); put("canTray", date.toString() !in days && days.size < AsaHomeLifeRoundJ.TRAY_MAX)
                    s.tetVase[y]?.let { put("vase", it) }
                    put("lixiOpen", off >= 0 && !s.tetLixi.containsKey(y))
                    s.tetLixi[y]?.let { put("lixi", it) }
                    put("envelopes", buildJsonArray { AsaHomeLifeRoundJ.ENVELOPES.forEach { e -> add(buildJsonObject { put("id", e.id); put("name", e.name); put("nameEn", e.nameEn) }) } })
                    put("coins", "${AsaHomeLifeRoundJ.LIXI_COINS_MIN}-${AsaHomeLifeRoundJ.LIXI_COINS_MIN + AsaHomeLifeRoundJ.LIXI_COINS_SPAN - 1}")
                    put("chapter", buildJsonObject {
                        put("title", AsaHomeLifeRoundJ.TET_CHAPTER_TITLE); put("text", AsaHomeLifeRoundJ.TET_CHAPTER); put("ask", AsaHomeLifeRoundJ.TET_ASK)
                        put("options", buildJsonArray { AsaHomeLifeRoundJ.TET_OPTIONS.forEach { add(JsonPrimitive(it)) } })
                        put("open", s.tetLixi.containsKey(y) && !s.tetChoice.containsKey(y))
                        s.tetChoice[y]?.let { put("picked", it); put("echo", AsaHomeLifeRoundJ.TET_ECHO[it]) }
                    })
                    put("lines", buildJsonArray { AsaHomeLifeRoundJ.tetLines(off).forEach { add(JsonPrimitive(it)) } })
                })
            }
            // review round J: Asa's monthly project
            run {
                val mo = activeProjectMonth(s, date)
                val pj = AsaHomeLifeRoundJ.projectFor(mo)
                val pts = s.projectPoints[mo] ?: 0
                val stage = AsaHomeLifeRoundJ.stageOf(pts)
                put("project", buildJsonObject {
                    put("id", pj.id); put("name", pj.name); put("nameEn", pj.nameEn); put("month", mo)
                    put("points", pts); put("stage", stage); put("stages", pj.stages.size)
                    put("stageName", pj.stages[(stage - 1).coerceIn(0, pj.stages.size - 1)]); put("stageNameEn", pj.stagesEn[(stage - 1).coerceIn(0, pj.stages.size - 1)])
                    put("stageNames", buildJsonArray { pj.stages.forEach { add(JsonPrimitive(it)) } })
                    put("next", AsaHomeLifeRoundJ.STAGE_AT.getOrNull(stage) ?: pts)
                    put("done", s.projectDone.containsKey(mo))
                    // round L P3 10: the keepsake this month's finish gave (the variant on a repeat)
                    val doneOn = s.projectDone[mo]
                    put("keepsake", AsaHomeLifeRoundM.projectChain(pj).lastOrNull { doneOn != null && s.keepsakes[it.id] == doneOn }?.id ?: pj.keepsake.id)
                    put("line", if (s.projectDone.containsKey(mo)) pj.closing else pj.stageLines.getOrNull(stage - 1).orEmpty())
                    put("closing", pj.closing)
                    put("prop", pj.prop); put("pose", pj.pose); put("emote", pj.emote)
                    // review round O P2 4 / P2 6: a sub-stage every ~4 points, and what Asa shows on a visit
                    val sub = AsaHomeLifeRoundO.subOf(pts, stage)
                    put("sub", sub); put("subs", AsaHomeLifeRoundO.subsOf(stage))
                    put("show", AsaHomeLifeRoundO.showLine(pj.id, stage, sub, s.projectDone.containsKey(mo), false))
                    put("showEn", AsaHomeLifeRoundO.showLine(pj.id, stage, sub, s.projectDone.containsKey(mo), true))
                    // review round N P1 3: the finish moment (played live, or on the next open when the
                    // finish was credited while away), the keepsake handed over, then a side project
                    val ksId = AsaHomeLifeRoundM.projectChain(pj).lastOrNull { doneOn != null && s.keepsakes[it.id] == doneOn }?.id ?: pj.keepsake.id
                    AsaHomeLifeRoundN.keepsakeOf(pj, ksId)?.let { put("keepsakeName", it.name); put("keepsakeNameEn", it.nameEn) }
                    if (doneOn != null) {
                        put("finalePending", !s.projectFinale.containsKey(mo))
                        val f = AsaHomeLifeRoundN.finish(pj.id)
                        put("finish", buildJsonObject { put("act", f.act); put("emote", f.emote); put("line", f.line); put("lineEn", f.lineEn) })
                        if (mo == month(date)) AsaHomeLifeRoundO.sideFor(mo, pj).let { sp ->
                            put("side", buildJsonObject {
                                put("id", sp.id); put("prop", sp.prop); put("pose", sp.pose); put("emote", sp.emote)
                                put("status", sp.status); put("statusEn", sp.statusEn); put("line", sp.line); put("lineEn", sp.lineEn)
                                put("hours", buildJsonArray { AsaHomeLifeRoundJ.WORK_HOURS.forEach { add(JsonPrimitive(it)) } })
                            })
                        }
                    }
                    put("hours", buildJsonArray { AsaHomeLifeRoundJ.WORK_HOURS.forEach { add(JsonPrimitive(it)) } })
                    // review round K: Asa's own slots (worked today), the care bonus left, the status strip line
                    val worked = s.projectSlots.filter { it.substringBefore('|') == date.toString() }.mapNotNull { it.substringAfter('|').toIntOrNull() }
                    put("worked", buildJsonArray { worked.sorted().forEach { add(JsonPrimitive(it)) } })
                    put("careLeft", (AsaHomeLifeRoundK.CARE_BONUS_PER_DAY - (s.projectDay[date.toString()] ?: 0)).coerceAtLeast(0))
                    put("leftToday", (AsaHomeLifeRoundJ.PROJECT_PER_DAY - worked.size - (s.projectDay[date.toString()] ?: 0)).coerceAtLeast(0))
                    put("status", AsaHomeLifeRoundK.status(pj.id)); put("statusEn", AsaHomeLifeRoundK.statusEn(pj.id))
                    // review round L: slots Kotlin credited on open today ("while you were away Asa knitted…")
                    val away = s.projectAway.takeIf { it.substringBefore('|') == date.toString() }?.substringAfter('|')?.toIntOrNull() ?: 0
                    put("awaySlots", away)
                    // review round M P1 1: this hour's slot, not yet worked: the engine plays it live
                    val nowH = hour()
                    // review round O P1 2: after the finish the slot plays the side project live
                    if (nowH in AsaHomeLifeRoundJ.WORK_HOURS && (s.projectDone.containsKey(mo) || nowH !in worked)) put("liveSlot", nowH)
                    put("carried", mo != month(date))
                    // review round O P2 3: the away line names what changed (project, stage, date: 4 frames)
                    if (away > 0) {
                        // review round P GAME P2: the same stage AND sub-step as the visit line ("show")
                        // review round S GAME P2 2: a session count that did not reach a new part says so (no "changed" claim)
                        val moved = AsaHomeLifeRoundO.awayMoved(pts, away, stage)
                        put("awayMoved", moved)
                        put("awayLine", AsaHomeLifeRoundO.awayLine(pj.id, away, stage, date, sub = sub, moved = moved) ?: AsaHomeLifeRoundL.awayLine(pj.id, away))
                        put("awayLineEn", AsaHomeLifeRoundO.awayLine(pj.id, away, stage, date, en = true, sub = sub, moved = moved) ?: AsaHomeLifeRoundL.awayLineEn(pj.id, away))
                    }
                })
            }
            // review round O P2 4: a "today" beat every day (guest memory, diary photo or weekly step)
            run {
                val (goal, have, _) = weeklyState(s, week)
                val yest = date.minus(DatePeriod(days = 1)).toString()
                val prev = s.todayBeats[yest] ?: ""
                val avoidKind = prev.substringBefore('|', "")
                val avoidLine = if ('|' in prev) prev.substringAfter('|') else ""
                val extras = beatExtras(s, date)
                val t = AsaHomeLifeRoundO.todayBeat(date, s.guestLast, s.guestNames, s.photos, goal.name, goal.nameEn, have.coerceAtMost(goal.need), goal.need, avoidKind, avoidLine, extras)
                val rec = "${t.kind}|${t.line}"
                val ds = date.toString()
                if (s.todayBeats[ds] != rec) {
                    val keep = date.minus(DatePeriod(days = 21)).toString()
                    s = s.copy(todayBeats = s.todayBeats.filterKeys { it >= keep } + (ds to rec))
                    // snapshot is a read, but today's beat kind must survive a restart (tomorrow avoids it): keep it in
                    // the in-memory file AND write it once (the beat changes about once a day). review round R tech P3:
                    // a flaky disk must not fail the snapshot, so the write is guarded and never throws.
                    val base = load(); val next = base.copy(users = base.users + (userId to s)); file = next
                    if (batch == 0 && !writesBlocked) runCatching { store.write(json.encodeToString(LifeFile.serializer(), next)) }
                }
                put("today", buildJsonObject { put("kind", t.kind); put("line", t.line); put("lineEn", t.lineEn); put("date", ds); if (t.who.isNotEmpty()) put("guest", t.who) })
            }
            // review round J G3: skill counters and what they unlock next
            put("skills", buildJsonObject {
                put("teaPerfect", s.perfectCount["tea"] ?: 0)
                put("teaNext", listOf(AsaHomeLifeRoundJ.TEA_CARD_AT, AsaHomeLifeRoundJ.TEA_SET_AT).firstOrNull { it > (s.perfectCount["tea"] ?: 0) } ?: 0)
                put("cookPerfect", s.perfectCount["cook"] ?: 0)
                val run = s.cookStreak.substringAfter('|', "0").toIntOrNull() ?: 0
                // round L P2 7: the progress toward the next dish (a gap no longer resets the run, so no "alive" reset)
                put("cookStreak", run % AsaHomeLifeRoundJ.COOK_STREAK_STEP); put("cookRun", run); put("cookStep", AsaHomeLifeRoundJ.COOK_STREAK_STEP)
                val tn = listOf(AsaHomeLifeRoundJ.TEA_CARD_AT, AsaHomeLifeRoundJ.TEA_SET_AT).firstOrNull { it > (s.perfectCount["tea"] ?: 0) } ?: 0
                if (tn > 0) { put("teaNextName", AsaHomeLifeRoundL.teaRewardName(tn, false)); put("teaNextNameEn", AsaHomeLifeRoundL.teaRewardName(tn, true)) }
                put("dishes", buildJsonArray { s.dishes.forEach { id -> AsaHomeLifeRoundJ.DISHES.firstOrNull { it.id == id }?.let { add(JsonPrimitive(it.name)) } } })
            })
            // review round J G2: the stamp album page (names, not week numbers)
            put("stamps", buildJsonArray {
                s.weekDone.keys.sorted().forEach { w ->
                    add(buildJsonObject { put("week", w); put("name", AsaHomeLifeRoundJ.stampName(s.weekGoal[w] ?: "kinds", w)); put("nameEn", AsaHomeLifeRoundJ.stampNameEn(s.weekGoal[w] ?: "kinds", w)); s.weekDone[w]?.takeIf { it.isNotEmpty() }?.let { put("piece", it) } })
                }
            })
            // review round J G4: the rain-only visitor (code-drawn frog until art)
            if (AsaHomeLifeExtras.weatherFor(date.toString()) == AsaHomeLifeExtras.RAIN) {
                put("rainVisitor", buildJsonObject { put("kind", AsaHomeLifeRoundJ.RAIN_VISITOR); put("seen", "${date}|${AsaHomeLifeRoundJ.RAIN_VISITOR}" in s.rainSeen); put("line", AsaHomeLifeRoundJ.FROG_LINE) })
            }
            put("weekly", buildJsonObject {
                // review round H: an escalating goal over the visits the player saw
                val wk = week
                val (goal, have, kinds) = weeklyState(s, wk)
                val level = weekLevel(s, wk)
                put("id", goal.id); put("name", goal.name); put("nameEn", goal.nameEn); put("metric", goal.metric)
                put("need", goal.need); put("have", have.coerceAtMost(goal.need)); put("level", level)
                put("kinds", buildJsonArray { kinds.forEach { add(JsonPrimitive(it)) } })
                // review round S GAME P2 5: a guest napping in the room right now is counted (the player met it live) but has
                // not finished its visit: "live" says how many of [have] are such guests, "haveDone" the finished ones, so the
                // first open reads "1/2 (1 still visiting)" instead of an unexplained 1/2
                val napKind = s.nap.split('|').takeIf { it.size == 3 && it[1] == date.toString() && (it[2].toLongOrNull() ?: 0L) > nowMs() }?.get(0).orEmpty()
                val liveGuests = if (napKind.isNotEmpty() && goal.metric in setOf("kinds", "visits") &&
                    s.seenVisits.count { it == "$date|$napKind" } == 1 && s.seenVisits.count { it.substringAfter('|') == napKind && runCatching { isoWeek(LocalDate.parse(it.substringBefore('|'))) }.getOrNull() == wk } == 1) 1 else 0
                put("live", liveGuests); put("liveKind", if (liveGuests > 0) napKind else "")
                put("haveDone", (have - liveGuests).coerceIn(0, goal.need))
                put("gift", s.weeklyGift[wk] == true); put("coins", AsaHomeLifeRoundH.weeklyCoins(level))
                // review round I G5: the two goals, the pick (Monday card), the reward
                put("options", buildJsonArray { AsaHomeLifeRoundI.options(wk, level).forEach { o -> add(buildJsonObject { put("id", o.id); put("name", o.name); put("nameEn", o.nameEn); put("metric", o.metric); put("need", o.need) }) } })
                put("picked", s.weekPick[wk].orEmpty())
                put("pickOpen", date.dayOfWeek.isoDayNumber == 1 && !s.weekPick.containsKey(wk) && !s.weekDone.containsKey(wk))
                put("done", s.weekDone.containsKey(wk))
                // review round K: one stamp name everywhere (the goal's named stamp, not "Tem tuần N")
                put("stamp", AsaHomeLifeRoundJ.stampName(s.weekGoal[wk] ?: goal.metric, wk)); put("stampEn", AsaHomeLifeRoundJ.stampNameEn(s.weekGoal[wk] ?: goal.metric, wk))
                val got = s.weekDone.values.count { it.isNotEmpty() }
                val idx = (got - if (s.weekDone[wk]?.isNotEmpty() == true) 1 else 0).coerceAtLeast(0)
                val set = AsaHomeLifeRoundJ.setFor(idx)
                put("set", buildJsonObject {
                    // review round J G2: the sets rotate after the reading nook (tea corner, rain nook)
                    put("id", set.id); put("name", set.name); put("nameEn", set.nameEn)
                    put("got", idx.mod(4) + if (s.weekDone[wk]?.isNotEmpty() == true) 1 else 0); put("of", set.pieces.size)
                    put("piece", AsaHomeLifeRoundJ.pieceFor(idx))   // this week's piece (or the one just granted)
                })
                put("stampName", AsaHomeLifeRoundJ.stampName(s.weekGoal[wk] ?: goal.metric, wk))
            })
            // review round H: the guest bar's treats (2-3) and this week's favourite hint for the album
            put("treats", buildJsonArray {
                AsaHomeLifeExtras.VISIBLE_GUESTS.forEach { g ->
                    AsaHomeLifeRoundH.MENU[g.kind]?.let { m ->
                        add(buildJsonObject {
                            put("kind", g.kind); put("hint", AsaHomeLifeRoundH.hint(g.kind, date.toString())); put("hintEn", AsaHomeLifeRoundH.hintEn(g.kind, date.toString()))
                            // round L P2 5: the second clue, said later (a wrong treat / a wait) with the lean
                            put("clue2", AsaHomeLifeRoundH.clue2(g.kind, date.toString())); put("clue2En", AsaHomeLifeRoundH.clue2En(g.kind, date.toString()))
                            // review round I: the in-room riddle (Asa says it as the guest sniffs the treats)
                            put("clue", AsaHomeLifeRoundH.riddle(g.kind, date.toString())); put("clueEn", AsaHomeLifeRoundH.riddleEn(g.kind, date.toString()))
                            // review round J G4: the clue is observed: the guest sniffs toward this option's floor prop
                            AsaHomeLifeRoundH.favorite(g.kind, date.toString())?.let { fv -> put("sniff", m.indexOf(fv)) }
                            put("playLevel", AsaHomeLifeRoundJ.playLevel(s.guestVisits[g.kind] ?: 0))
                            put("fedToday", "$date|${g.kind}" in s.fed)
                            // review round J G1: one rule (visits + great plays vs momentAt), real dates, a line per step
                            put("momentList", buildJsonArray {
                                AsaHomeLifeRoundH.MOMENT_UNLOCKS.forEachIndexed { i, at ->
                                    val seenN = (s.guestVisits[g.kind] ?: 0) + (s.playGreats[g.kind] ?: 0)
                                    add(buildJsonObject {
                                        put("step", i + 1); put("at", at); put("got", seenN >= at)
                                        s.momentDates["${g.kind}|${i + 1}"]?.let { put("date", it) }
                                        put("line", AsaHomeLifeRoundJ.MOMENT_LINES[g.kind]?.getOrNull(i).orEmpty())
                                    })
                                }
                            })
                            put("name", (AsaHomeLifeRoundH.GUEST_WORD[g.kind] ?: g.kind).replaceFirstChar { it.uppercase() }); put("nameEn", AsaHomeLifeRoundH.GUEST_WORD_EN[g.kind] ?: g.kind)
                            put("visits", s.guestVisits[g.kind] ?: 0); put("moments", AsaHomeLifeRoundH.momentsUnlocked(s.guestVisits[g.kind] ?: 0, s.playGreats[g.kind] ?: 0))
                            put("playGreats", s.playGreats[g.kind] ?: 0)
                            put("momentAt", buildJsonArray { AsaHomeLifeRoundH.MOMENT_UNLOCKS.forEach { add(JsonPrimitive(it)) } })
                            // review round I GAME 3: the album page of this species: its souvenirs, got or not
                            put("souvenirs", buildJsonArray { g.souvenirs.forEach { sv -> add(buildJsonObject { put("id", sv.id); put("name", sv.name); put("nameEn", sv.nameEn); put("got", s.souvenirs.any { it.id == sv.id }) }) } })
                            put("talkOpen", g.kind in s.guestTalks)
                            put("options", buildJsonArray { m.forEach { id -> AsaHomeLifeRoundH.treat(id)?.let { t -> add(buildJsonObject { put("id", t.id); put("name", t.name); put("nameEn", t.nameEn) }) } } })
                        })
                    }
                }
            })
            put("favLeftToday", (AsaHomeLifeRoundH.FAV_PER_DAY - (s.favDay[date.toString()] ?: 0)).coerceAtLeast(0))
            // review round H: the week's recap card (weekend: this week; Monday: the week before)
            run {
                val dow = date.dayOfWeek.isoDayNumber
                val rw = when { dow >= 6 -> week; dow == 1 -> isoWeek(date.minus(DatePeriod(days = 1))); else -> null }
                if (rw != null) {
                    val kinds = s.seenVisits.filter { runCatching { isoWeek(LocalDate.parse(it.substringBefore('|'))) }.getOrNull() == rw }.map { it.substringAfter('|') }.distinct()
                    val care = s.weekCare[rw] ?: 0
                    val chapters = s.weekChapters[rw] ?: 0
                    val ks = s.keepsakes.filterValues { runCatching { isoWeek(LocalDate.parse(it)) }.getOrNull() == rw }.keys
                    put("recap", buildJsonObject {
                        put("week", rw); put("care", care); put("chapters", chapters); put("fav", s.favWeek[rw] ?: 0)
                        put("kinds", buildJsonArray { kinds.forEach { add(JsonPrimitive(it)) } })
                        put("keepsakes", buildJsonArray { ks.forEach { k -> AsaHomeLifeContent.KEEPSAKES.firstOrNull { it.id == k }?.let { add(JsonPrimitive(it.name)) } } })
                        put("line", AsaHomeLifeRoundH.recapLine(kinds.size, care, chapters))
                        put("flag", "recap_$rw")
                        // review round I G4: next week's goal (the system one: the guest one escalates), the story, the stamp
                        val nwk = if (rw == week) isoWeek(date.plus(DatePeriod(days = 7))) else week
                        AsaHomeLifeRoundI.systemGoal(nwk).let { g -> put("nextGoal", g.name); put("nextGoalEn", g.nameEn) }
                        put("story", story.name); put("storyEn", story.nameEn)
                        if (s.weekDone.containsKey(rw)) { put("stamp", AsaHomeLifeRoundJ.stampName(s.weekGoal[rw] ?: "kinds", rw)); put("stampEn", AsaHomeLifeRoundJ.stampNameEn(s.weekGoal[rw] ?: "kinds", rw)) }
                    })
                }
            }
            // review r2
            put("wish", buildJsonObject {
                // review round F: the tea wish remembers how you like your tea
                val wName = if (wish.id == "w_tea_together") s.prefs["t_tea"]?.let { AsaHomeLifeRoundF.TEA_WISH_NAME[it] } ?: wish.name else wish.name
                put("id", wish.id); put("name", wName); put("nameEn", wish.nameEn); put("action", wish.action)
                put("reward", wish.reward); put("title", AsaHomeLifeRoundE.WISH_TITLE)
                put("done", s.wishDone[date.toString()] == wish.id)
            })
            put("petCount", JsonObject(s.petCount.mapValues { JsonPrimitive(it.value) }))
            put("lures", buildJsonArray {
                AsaHomeLifeExtras.LURES.forEach { l ->
                    add(buildJsonObject {
                        put("kind", l.kind); put("text", l.text); put("textEn", l.textEn)
                        put("visits", s.guestVisits[l.kind] ?: 0)
                        put("next", AsaHomeLifeExtras.GUEST_MILESTONES.firstOrNull { it > (s.guestVisits[l.kind] ?: 0) } ?: 0)
                        s.guestNames[l.kind]?.let { put("name", it) }
                        put("stories", buildJsonArray {
                            AsaHomeLifeExtras.GUEST_MILESTONES.filter { m -> s.gifts.any { it.kind == l.kind && it.milestone == m && it.opened } }.forEach { m ->
                                add(buildJsonObject { put("milestone", m); put("lines", buildJsonArray { AsaHomeLifeRoundE.milestoneStory(l.kind, m).forEach { add(JsonPrimitive(it)) } }) })
                            }
                        })
                    })
                }
            })
            put("gifts", buildJsonArray {
                s.gifts.filter { !it.opened }.forEach { g -> add(buildJsonObject { put("kind", g.kind); put("milestone", g.milestone); put("coins", g.coins) }) }
            })
            put("away", buildJsonArray { s.away.filter { !it.shown }.forEach { add(buildJsonObject { put("kind", it.kind); put("date", it.date) }) } })
            put("returnCards", buildJsonArray {
                s.returnCards.entries.sortedByDescending { it.key }.take(7).forEach { (d, ids) ->
                    add(buildJsonObject {
                        put("date", d)
                        put("items", buildJsonArray {
                            ids.forEach { pair ->
                                val clear = didOf(pair.substringBefore('/'))
                                val rain = if ('/' in pair) didOf(pair.substringAfter('/')) else null
                                clear?.let {
                                    add(buildJsonObject {
                                        put("id", it.id); put("text", it.text); put("textEn", it.textEn)
                                        rain?.let { r -> put("rain", buildJsonObject { put("id", r.id); put("text", r.text); put("textEn", r.textEn) }) }
                                    })
                                }
                            }
                        })
                    })
                }
            })
            put("pages", buildJsonArray {
                s.pages.entries.sortedByDescending { it.value }.forEach { (id, d) ->
                    pageOf(id)?.let { pg ->
                        // review round K: the Tết page reads the chapter's choice back (tet_<year>_<opt>)
                        val echo = if (id == "p_ev_tet") (0..1).firstOrNull { o -> s.flags["tet_${d.take(4)}_$o"] == true }?.let { AsaHomeLifeRoundK.TET_PAGE_ECHO[it] } else null
                        add(buildJsonObject { put("id", id); put("title", pg.title); put("text", if (echo != null) "${pg.text} $echo" else pg.text); put("date", d) })
                    }
                }
            })
            put("season", s.season)
            put("proposalsLeft", (AsaHomeLifeExtras.PROPOSALS_PER_DAY - (s.proposalsDay[date.toString()] ?: 0)).coerceAtLeast(0))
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
        const val MAX_OPS = 64
        /** Review round J T3: a stay keeps the guest "here" this long after its arrival (across midnight). */
        const val STAY_PRESENT_MS = 3 * 60 * 60 * 1000L
        /** Review r3: derived events that must not open a second chapter (pet_* too). */
        val NOT_ALLOWANCE = setOf("visit", "story", "care_sit_evening", "photo_window")
        /** Review r3: bounded read retries, and how often a blocked store is tried again. */
        const val READ_TRIES = 3
        const val READ_RETRY_MS = 10_000L
        fun guestGiftKey(userId: String, kind: String, milestone: Int) = "asahome:guest_gift:$userId:$kind:$milestone"

        fun didOf(id: String): AsaHomeLifeExtras.Did? =
            if (id == AsaHomeLifeExtras.DID_WORK.id) AsaHomeLifeExtras.DID_WORK else AsaHomeLifeExtras.DID.values.flatten().firstOrNull { it.id == id }

        fun pageOf(id: String): AsaHomeLifeExtras.Page? {
            AsaHomeLifeExtras.SECRET_PAGES.firstOrNull { it.id == id }?.let { return it }
            AsaHomeLifeRoundG.EVENT_PAGES.values.firstOrNull { it.id == id }?.let { return it }
            val n = id.removePrefix("season_").toIntOrNull() ?: return null
            val pages = AsaHomeLifeExtras.SEASON_PAGES
            return AsaHomeLifeExtras.Page(id, "Mùa thứ $n", pages[(n - 1).mod(pages.size)])
        }

        fun roll(seed: String): Int = seedOf(seed).mod(100)
        fun taskKey(userId: String, date: String, id: String) = "asahome:daily_task:$userId:$id:$date"
        fun questKey(userId: String, isoWeek: String) = "asahome:weekly_story:$userId:$isoWeek"
        fun questKey2(userId: String, isoWeek: String) = "asahome:weekly_story2:$userId:$isoWeek"
        /** Review round E: the same key as the C1 wishes (AsaHomeDailyRewards.Keys.wish). */
        fun wishKey(userId: String, date: String, id: String) = "asahome:wish:$userId:$date:$id"
        val GUEST_VI = mapOf("cat" to "bé mèo", "rabbit" to "bé thỏ", "bird" to "bạn chim", "puppy" to "cún con", "hamster" to "bé hamster", "squirrel" to "bé sóc")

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
            r.moment?.let { put("moment", it) }
            r.page?.let { put("page", it) }
            r.line?.let { put("line", it) }
            r.suggest?.let { put("suggest", it) }
            r.gift?.let { g -> put("gift", buildJsonObject { put("kind", g.kind); put("milestone", g.milestone); put("coins", g.coins); put("opened", g.opened) }) }
            if (r.away.isNotEmpty()) put("away", buildJsonArray { r.away.forEach { add(JsonPrimitive(it)) } })
            r.season?.let { put("season", it) }
            r.wish?.let { put("wish", it) }
            r.souvenir?.let { put("souvenir", it) }
            r.seasonPool?.let { put("seasonPool", it) }
            if (r.story.isNotEmpty()) put("story", buildJsonArray { r.story.forEach { add(JsonPrimitive(it)) } })
            r.talk?.let { put("talk", it) }
            r.kind?.let { put("kind", it) }
            r.project?.let { put("project", it) }
            if (r.big) put("big", true)
            if (r.replayed) put("replayed", true)
        }

        fun resultFromJson(text: String): LifeResult? = runCatching {
            val o = Json.parseToJsonElement(text) as JsonObject
            fun str(k: String) = (o[k] as? JsonPrimitive)?.content
            fun set(k: String) = (o[k] as? kotlinx.serialization.json.JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.content }?.toSet() ?: emptySet()
            LifeResult(
                accepted = str("accepted") == "true", reason = str("reason"), care = str("care"),
                chapter = str("chapter")?.toIntOrNull(), coins = 0L, justTasks = set("justTasks"),
                justKeepsakes = set("justKeepsakes"), justGoals = set("justGoals"), moment = str("moment"),
                page = str("page"), line = str("line"), suggest = str("suggest"), replayed = true,
                souvenir = str("souvenir"), wish = str("wish"), talk = str("talk"), kind = str("kind"), project = str("project"), big = str("big") == "true",
                story = (o["story"] as? kotlinx.serialization.json.JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.content } ?: emptyList(),
            )
        }.getOrNull()
    }
}
