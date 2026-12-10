package com.jigar.me.utils.progress

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.jigar.me.data.model.MainAPIResponse
import com.jigar.me.data.pref.AppPreferencesHelper
import com.jigar.me.utils.ApiErrors
import com.jigar.me.utils.AppConstants
import com.jigar.me.utils.Resource
import kotlinx.coroutines.withTimeoutOrNull

/*
 * Log out and log in (owner, 2026-12-05: "when user login all data is new user's data"). Same rules as the iPhone's
 * ChildRestore and ProgressSync.sendAllBeforeLogout, checked by ChildRestoreTest:
 * - LogoutSend: the Log out button sends everything still waiting first (until nothing waits, at most 8 sends; the parent
 *   waits at most 20 s in all).
 * - The child's data is then cleared with the rest of the preferences (AppPreferencesHelper.clearPref keeps only the
 *   phone's own settings and timers, and the Level 3 / Level 4 rounds still waiting, which only their own student sends;
 *   the streak is cleared too).
 * - ChildRestore: at login the child's progress saved on the server comes back to this phone, never lowering what it has.
 * - SavedProgress: the server's answer to GET student/progress.
 */

/** The few reads and writes ChildRestore needs: the app's preferences (a plain map in the tests). */
interface ChildStore {
    fun int(key: String): Int
    fun setInt(key: String, value: Int)
    fun string(key: String): String
    fun setString(key: String, value: String)
    /** a yes mark (the level-complete cards keep a Boolean) */
    fun setFlag(key: String)
}

class PrefsChildStore(private val prefs: AppPreferencesHelper) : ChildStore {
    // an Int that may be missing or (from an older build) kept as text
    override fun int(key: String): Int = try {
        prefs.getCustomParamInt(key, 0)
    } catch (e: ClassCastException) {
        prefs.getCustomParam(key, "0").toIntOrNull() ?: 0
    }
    override fun setInt(key: String, value: Int) = prefs.setCustomParamInt(key, value)
    override fun string(key: String): String = try { prefs.getCustomParam(key, "") } catch (e: ClassCastException) { "" }
    override fun setString(key: String, value: String) = prefs.setCustomParam(key, value)
    override fun setFlag(key: String) = prefs.setCustomParamBoolean(key, true)
}

/**
 * Login: puts the child's progress saved on the server (GET application/v2/student/progress) back on this phone, never
 * lowering what the phone has: lesson stars and parts, the streak (the server's when its last day is newer; longest and
 * active days the higher; badges up to the longest streak marked as earned so their popups do not open again), Game Zone
 * best scores / best times / solved / opened counts, worksheet counts, and the level-complete card marks for levels already
 * done, the 50-level star maps (Cross Math, Number Path, Kakuro) level by level, the Game Zone daily challenge, buddy,
 * games played (Trophy Room) and recently played row, and this week's numbers (Parent screen). The streak, the daily
 * challenge and the week are combined the way the server combines them (StreakMerge; the week: the later one wins, the same
 * week keeps the higher problems and every day). Not brought back: minutes (only the report uses them; the server keeps them).
 */
object ChildRestore {
    private const val LEVEL1_DONE = "l1_complete_card_shown"
    private const val LEVEL2_FREE_DONE = "l2_free_card_shown"
    private const val LEVEL2_ALL_DONE = "l2_done_card_shown"
    private const val OPEN_STATS_KEY = "gameZoneOpenStats"
    // the Game Zone's own keys (ZoneDailyChallenge, ZoneBuddy, MathGameZoneViewModel)
    private const val DAILY_DAY = "dailyChallengeLastDay"
    private const val DAILY_STREAK = "dailyChallengeStreak"
    private const val BUDDY = "zoneBuddy"
    private const val PLAYED = "gameZonePlayedGames"
    private const val RECENT = "gameZoneRecentGames"

    /** [zoneGames]: shared game id -> this app's name in the games-played list; [buddies]: the Game Zone buddies there are. */
    fun apply(
        progress: JsonObject, store: ChildStore, today: String, milestones: IntArray,
        zoneGames: Map<String, String> = emptyMap(), buddies: List<String> = emptyList(),
    ) {
        fun raise(key: String, value: JsonElement?) {
            val n = number(value) ?: return
            if (n > store.int(key)) store.setInt(key, n)
        }

        // lesson stars and parts
        val path = progress.child("learning_path")
        listOf("level1" to "l1", "level2" to "l2").forEach { (level, prefix) ->
            path?.child(level)?.entrySet()?.forEach { (lesson, stars) -> raise("${prefix}_quiz_stars_$lesson", stars) }
            path?.child("parts")?.child(level)?.entrySet()?.forEach { (lesson, value) ->
                val part = value.asChild() ?: return@forEach
                raise("${prefix}_learn_done_$lesson", part.get("learn"))
                raise("${prefix}_practice_done_$lesson", part.get("practice"))
                if (level == "level2" && lesson == "5") raise(LessonParts.READ_KEY, part.get("read"))
            }
        }

        // streak
        progress.child("streak")?.let { streak ->
            val serverLast = streak.text("last_day") ?: ""
            // combined the way the server combines it: a guest's days before the login carry the saved streak on, an older
            // phone never lowers it (StreakMerge)
            val mine = StreakMerge.Value(store.int(AppConstants.Streak.currentStreak), store.string(AppConstants.Streak.lastActivityDate),
                store.int(AppConstants.Streak.streakShields))
            val merged = StreakMerge.merge(
                StreakMerge.Value(number(streak.get("current")) ?: 0, serverLast, number(streak.get("shields")) ?: 0), mine, today)
            if (merged != mine) {
                store.setInt(AppConstants.Streak.currentStreak, merged.current)
                store.setString(AppConstants.Streak.lastActivityDate, merged.last)
                store.setInt(AppConstants.Streak.streakShields, merged.shields)
            }
            raise(AppConstants.Streak.longestStreak, streak.get("longest"))
            raise(AppConstants.Streak.longestStreak, streak.get("current"))
            if (merged.current > store.int(AppConstants.Streak.longestStreak)) store.setInt(AppConstants.Streak.longestStreak, merged.current)
            raise(AppConstants.Streak.totalActiveDays, streak.get("active_days"))
            val problems = number(streak.get("today_problems"))
            if (serverLast == today && problems != null) {
                val mine = if (store.string(AppConstants.Streak.todayDate) == today) store.int(AppConstants.Streak.todayProblems) else 0
                store.setString(AppConstants.Streak.todayDate, today)
                store.setInt(AppConstants.Streak.todayProblems, maxOf(mine, problems))
            }
            val longest = store.int(AppConstants.Streak.longestStreak)
            val claimed = store.string(AppConstants.Streak.claimedRewards).split(",").mapNotNull { it.trim().toIntOrNull() }.toMutableSet()
            claimed.addAll(milestones.filter { it <= longest })
            if (claimed.isNotEmpty()) store.setString(AppConstants.Streak.claimedRewards, claimed.sorted().joinToString(","))

            // the Game Zone daily challenge, combined like the streak, and the buddy (a buddy chosen on the phone is kept)
            streak.child("daily_challenge")?.let { daily ->
                val savedLast = daily.text("last_day")?.takeIf { ZoneDay.index(it) != null } ?: return@let
                val myDay = store.string(DAILY_DAY).toLongOrNull()?.let { ZoneDay.date(it) } ?: ""
                val mine = StreakMerge.Value(if (myDay.isEmpty()) 0 else store.int(DAILY_STREAK), myDay, 0)
                val merged = StreakMerge.merge(StreakMerge.Value(number(daily.get("current")) ?: 0, savedLast, 0), mine, today)
                val index = ZoneDay.index(merged.last)
                if (merged != mine && index != null) {
                    store.setString(DAILY_DAY, index.toString())
                    store.setInt(DAILY_STREAK, merged.current)
                }
            }
            streak.text("buddy")?.takeIf { it in buddies && store.string(BUDDY).isBlank() }?.let { store.setString(BUDDY, it) }

            // the "This Week" numbers on the Parent screen, combined like the server: the later week wins, the same week keeps
            // the higher problems and every active day; a week ending after today + 7 or a day after tomorrow (a phone clock
            // set ahead) counts as none (2026-12-07)
            streak.child("weekly")?.let { weekly ->
                val week = weekly.text("week")?.takeIf { upTo(it, today, 7) } ?: return@let
                val myWeek = store.string(AppConstants.WeeklySummary.weekStartDate)
                if (week < myWeek) return@let
                val savedDays = weekly.texts("days").filter { upTo(it, today, 1) }.distinct().take(7)
                val problems = maxOf(number(weekly.get("problems")) ?: 0, 0)
                if (week > myWeek) {
                    store.setString(AppConstants.WeeklySummary.weekStartDate, week)
                    store.setInt(AppConstants.WeeklySummary.weeklyProblems, problems)
                    store.setString(AppConstants.WeeklySummary.weeklyActiveDates, savedDays.joinToString(","))
                } else {
                    val days = store.string(AppConstants.WeeklySummary.weeklyActiveDates).split(",").filter { it.isNotBlank() }
                    val added = savedDays.filter { it !in days }
                    if (problems > store.int(AppConstants.WeeklySummary.weeklyProblems)) store.setInt(AppConstants.WeeklySummary.weeklyProblems, problems)
                    if (added.isNotEmpty()) store.setString(AppConstants.WeeklySummary.weeklyActiveDates, (days + added).joinToString(","))
                }
            }
            // the Game Zone's recently played row: the phone's own first (played here before the login), then the saved ones
            if (streak.has("recent_games")) {
                val mine = store.string(RECENT).split(",").filter { it.isNotBlank() }
                val merged = (mine + streak.texts("recent_games").mapNotNull { zoneGames[it] }).distinct().take(3)
                if (merged != mine) store.setString(RECENT, merged.joinToString(","))
            }
        }

        // Game Zone
        val games = progress.child("games")
        fun tiers(id: String, name: String) = games?.child(id)?.child(name)?.entrySet() ?: emptySet()
        ProgressSummary.BEST.forEach { (id, prefix) -> tiers(id, "best").forEach { (tier, n) -> raise("${prefix}_$tier", n) } }
        ProgressSummary.BEST_TIME.forEach { (id, prefix) ->
            tiers(id, "best_time").forEach { (tier, value) ->
                val n = number(value)?.takeIf { it > 0 } ?: return@forEach
                val key = "${prefix}_$tier"
                val mine = store.int(key)
                if (mine <= 0 || n < mine) store.setInt(key, n)
            }
        }
        ProgressSummary.SOLVED.forEach { (id, keyAndTiers) ->
            val (prefix, tierKeys) = keyAndTiers
            tiers(id, "solved").forEach { (tier, n) -> tierKeys[tier]?.let { own -> raise("${prefix}_$own", n) } }
        }
        ProgressSummary.STARS.forEach { (id, prefix) ->
            tiers(id, "levels").forEach { (tier, value) ->
                val saved = value.asChild()?.entrySet()?.mapNotNull { (level, n) -> number(n)?.let { level to it } }?.toMap()
                if (saved.isNullOrEmpty()) return@forEach
                val key = "${prefix}_$tier"
                val phone = store.string(key)
                val merged = StarMap.merged(phone, saved)
                if (merged != phone) store.setString(key, merged)
            }
        }
        // games played (the Trophy Room's Explorer / All-Rounder): every game played or opened, in this app's names
        val played = store.string(PLAYED).split(",").filter { it.isNotBlank() }
        val added = games?.entrySet().orEmpty().mapNotNull { (id, value) ->
            val game = value.asChild() ?: return@mapNotNull null
            val own = zoneGames[id] ?: return@mapNotNull null
            own.takeIf { (number(game.get("played")) ?: 0) > 0 || (number(game.get("opened")) ?: 0) > 0 }
        }.filter { it !in played }.distinct().sorted()
        if (added.isNotEmpty()) store.setString(PLAYED, (played + added).joinToString(","))
        val opened = JsonObject()
        games?.entrySet()?.forEach { (id, value) ->
            val game = value.asChild() ?: return@forEach
            val n = number(game.get("opened")) ?: return@forEach
            opened.add(id, JsonObject().apply {
                addProperty("n", n)
                game.text("last_opened")?.let { addProperty("d", it) }
            })
        }
        mergeCounts(OPEN_STATS_KEY, opened, store)

        // worksheets made
        progress.child("worksheets")?.let { mergeCounts(WorksheetCounts.KEY, it, store) }

        // the level-complete cards of levels already done do not open again
        fun done(prefix: String, ids: List<Int>) = ids.all { store.int("${prefix}_quiz_stars_$it") >= 1 }
        if (done("l1", (1..5).toList())) store.setFlag(LEVEL1_DONE)
        if (done("l2", listOf(1, 2, 3))) store.setFlag(LEVEL2_FREE_DONE)
        if (done("l2", listOf(1, 2, 3, 4, 6, 7, 8, 9, 10))) store.setFlag(LEVEL2_ALL_DONE)
    }

    /** { "<name>": { "n": count, "d": "yyyy-MM-dd" } } kept as JSON text under [key]: the higher count and the later day win. */
    private fun mergeCounts(key: String, saved: JsonObject, store: ChildStore) {
        if (saved.size() == 0) return
        val mine = try {
            JsonParser.parseString(store.string(key).ifBlank { "{}" }).asJsonObject
        } catch (e: Exception) {
            JsonObject()
        }
        saved.entrySet().forEach { (name, value) ->
            val entry = value.asChild() ?: return@forEach
            val n = number(entry.get("n"))?.takeIf { it > 0 } ?: return@forEach
            val kept = mine.child(name) ?: JsonObject()
            kept.addProperty("n", maxOf(number(kept.get("n")) ?: 0, n))
            val day = entry.text("d")
            if (day != null && day > (kept.text("d") ?: "")) kept.addProperty("d", day)
            mine.add(name, kept)
        }
        store.setString(key, mine.toString())
    }

    /** [day] is a real day at most [ahead] days after [today] */
    private fun upTo(day: String, today: String, ahead: Int): Boolean {
        val index = ZoneDay.index(day) ?: return false
        val limit = ZoneDay.index(today) ?: return true
        return index <= limit + ahead
    }

    private fun number(value: JsonElement?): Int? {
        val p = value?.takeIf { it.isJsonPrimitive }?.asJsonPrimitive ?: return null
        return when {
            p.isNumber -> p.asDouble.toInt()
            p.isString -> p.asString.trim().toIntOrNull()
            else -> null
        }
    }
}

/** The server's answer to GET student/progress: `{ status, data: { progress: {...} | null } }`. */
sealed class SavedProgress {
    /**
     * the saved progress, or null when the student has nothing saved yet. [grades]: the Grade Test passes (`data.grades`, next
     * to `progress`), null when the server did not send the key (an older server): then the phone's passes stay as they are.
     */
    data class Saved(val progress: JsonObject?, val grades: com.google.gson.JsonElement? = null) : SavedProgress()
    /** a server from before this address (its plain "Cannot GET" 404 page): nothing to bring back, sending goes on */
    object Unavailable : SavedProgress()
    /** no internet, a server error or a refused answer: tried again before the next send */
    object Failed : SavedProgress()

    companion object {
        fun from(answer: Resource<MainAPIResponse>): SavedProgress = when (answer) {
            is Resource.Success ->
                if (answer.value.status == AppConstants.APIStatus.SUCCESS) {
                    Saved(answer.value.data?.child("progress"), answer.value.data?.get("grades")?.takeIf { it.isJsonArray })
                } else Failed
            // the old server's "Cannot GET" page: not our JSON, so the network layer reports it as its own CLIENT_SERVER answer
            // and keeps the 404 (RemoteDataSource.unreadableReply); a 404 with none of our codes counts the same
            is Resource.Failure ->
                if (!answer.isNetworkError && answer.errorCode == 404 && (answer.errorType == null || answer.errorType == ApiErrors.CODE_SERVER)) {
                    Unavailable
                } else {
                    Failed
                }
            else -> Failed
        }
    }
}

/**
 * Which student's saved progress is settled on this phone (asked once per login). The server's answer settles it for good;
 * an old server's answer (no address yet, or a wrong page during a deploy) only until the app closes, so the next launch
 * asks again and brings the progress back once the server has it (it never lowers what the phone has).
 */
class RestoreMark(private val store: ChildStore) {
    @Volatile private var oldServerFor: String? = null

    fun settled(student: String): Boolean = store.string(KEY) == student || oldServerFor == student

    fun settle(student: String, saved: SavedProgress) {
        when (saved) {
            is SavedProgress.Saved -> store.setString(KEY, student)
            SavedProgress.Unavailable -> oldServerFor = student
            SavedProgress.Failed -> Unit
        }
    }

    /** Log out: the saved mark goes with the preferences; this one is kept in memory. */
    fun forget() {
        oldServerFor = null
    }

    companion object {
        const val KEY = "progress_restored_for"
    }
}

/**
 * What a child had not sent yet when the server stopped taking their login (401: e.g. the same account logged in on another
 * phone), kept aside for that child's next login (owner 2026-12-07: keep it; a DIFFERENT child's login deletes it). The
 * phone is cleared as before (clearPref keeps only this key). When the same child logs in again it is combined right after
 * their saved copy comes back (ChildRestore, like a second saved copy: nothing goes down), the minute logs keep the larger
 * value per day, and the usual send then takes it all to the server. Level 3 / 4 rounds wait in RoundQueue. Same as the
 * iPhone's WaitingProgress.
 */
object WaitingProgress {
    const val KEY = "progress_waiting"
    /** the minute logs, { "yyyy-MM-dd": seconds } as JSON text (AppUsageTracker, FreeModeTimer) */
    val MINUTE_KEYS = listOf("app_usage_seconds", "free_mode_seconds")

    class Kept(val progress: JsonObject, val minutes: Map<String, Map<String, Long>>)

    /** Keeps [progress] (learning_path, streak, games, worksheets, as sent) and the phone's minute logs for [student]. */
    fun save(store: ChildStore, student: String, progress: JsonObject) {
        val minutes = JsonObject()
        MINUTE_KEYS.forEach { key ->
            minutes.add(key, JsonObject().apply { days(store.string(key)).forEach { (day, seconds) -> addProperty(day, seconds) } })
        }
        val parcel = JsonObject()
        parcel.addProperty("student", student)
        parcel.add("progress", progress)
        parcel.add("minutes", minutes)
        store.setString(KEY, parcel.toString())
    }

    /** A login of [student]: what was kept for them (taken off the phone), else null. Kept for another child: deleted. */
    fun take(store: ChildStore, student: String): Kept? {
        val text = store.string(KEY).ifEmpty { return null }
        store.setString(KEY, "")
        val json = try { JsonParser.parseString(text).asChild() } catch (e: Exception) { null } ?: return null
        if (json.text("student") != student) return null
        val minutes = json.child("minutes")
        return Kept(json.child("progress") ?: JsonObject(), MINUTE_KEYS.associateWith { key -> days(minutes?.get(key)?.toString() ?: "") })
    }

    /** The kept minutes back into the phone's logs: the larger value per day. */
    fun putBack(store: ChildStore, minutes: Map<String, Map<String, Long>>) {
        MINUTE_KEYS.forEach { key ->
            val kept = minutes[key].orEmpty().ifEmpty { return@forEach }
            val merged = days(store.string(key)).toMutableMap()
            kept.forEach { (day, seconds) -> merged[day] = maxOf(merged[day] ?: 0L, seconds) }
            store.setString(key, JsonObject().apply { merged.forEach { (day, seconds) -> addProperty(day, seconds) } }.toString())
        }
    }

    /** { "yyyy-MM-dd": seconds } from JSON text; anything else counts as none. */
    fun days(text: String): Map<String, Long> = try {
        JsonParser.parseString(text.ifBlank { "{}" }).asChild()?.entrySet().orEmpty().mapNotNull { (day, value) ->
            val seconds = value.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isNumber }?.asLong ?: 0L
            if (seconds > 0L) day to seconds else null
        }.toMap()
    } catch (e: Exception) {
        emptyMap()
    }
}

/** What one progress check did. */
enum class SyncOutcome { NOTHING, SENT, FAILED }

/** The Log out button: sends until nothing waits. True when the server has it all; false when a send failed (the parent is asked). */
object LogoutSend {
    const val MAX_SENDS = 8

    suspend fun run(send: suspend () -> SyncOutcome): Boolean {
        repeat(MAX_SENDS) {
            when (send()) {
                SyncOutcome.NOTHING -> return true
                SyncOutcome.SENT -> Unit
                SyncOutcome.FAILED -> return false
            }
        }
        return false
    }

    /** the parent waits at most this long for the whole log-out send (on bad Wi-Fi one call may take 2 minutes), 2026-12-07 */
    const val WAIT_MS = 20_000L

    /** [wait]'s answer, or false (not saved: the parent is asked) when it takes longer than [limitMs]. */
    suspend fun within(limitMs: Long = WAIT_MS, wait: suspend () -> Boolean): Boolean = withTimeoutOrNull(limitMs) { wait() } ?: false
}

private fun JsonObject.child(name: String): JsonObject? = get(name)?.asChild()
private fun JsonElement.asChild(): JsonObject? = takeIf { it.isJsonObject }?.asJsonObject
private fun JsonObject.text(name: String): String? = get(name)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }?.asString

/** the texts in a list (anything else in it, or no list, is skipped) */
private fun JsonObject.texts(name: String): List<String> = get(name)?.takeIf { it.isJsonArray }?.asJsonArray
    ?.mapNotNull { it.takeIf { e -> e.isJsonPrimitive && e.asJsonPrimitive.isString }?.asString } ?: emptyList()
