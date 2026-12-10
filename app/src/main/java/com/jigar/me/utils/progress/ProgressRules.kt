package com.jigar.me.utils.progress

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.jigar.me.data.pref.AppPreferencesHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

/*
 * The plain rules of the progress call (no screens, no network), checked by ProgressRulesTest. Same rules as the iPhone's
 * ProgressRules.swift:
 * - ProgressThrottle: at most one send every 5 minutes, at once when the app goes to the background
 * - LevelRound / RoundQueue: finished Level 3 / Level 4 rounds, kept on the phone until the server confirms them
 * - ProgressAck: which parts the server confirmed (an older server lists none: then only the parts it always saved)
 * - LessonParts: the Learn / Practice parts of Level 1 / Level 2 lessons and the Level 2 chapter 5 reading
 * - WorksheetCounts: worksheets printed or shared, per card (written by the worksheet maker)
 * - MinuteLog: seconds per day -> minutes per day (Free Mode), the same rules as the time in the app
 * - MinuteRule: when the minutes per day go again (every 3 hours, a new day, a new student, or now for the parent report)
 * - StreakMerge: the phone's streak and the saved one at login, combined the way the server does it
 * - StarMap: the 50-level maps (Cross Math, Number Path, Kakuro) level by level, sent and brought back at login
 * JSON is read and written by hand (Gson trees, no reflection), so a release build's shrinking cannot rename anything.
 */

object ProgressThrottle {
    const val GAP_MS = 5 * 60 * 1000L
    const val WAIT_MS = 10_000L

    /**
     * When a send asked for at [now] may go: at once when [urgent] (the app goes to the background), otherwise 10 s from now
     * but never sooner than 5 minutes after the last send (and never later than 5 minutes from now, even when the phone's
     * clock was moved back).
     */
    fun nextSendAt(lastSentAt: Long?, now: Long, urgent: Boolean): Long {
        if (urgent) return now
        val soonest = now + WAIT_MS
        return if (lastSentAt == null) soonest else maxOf(soonest, minOf(lastSentAt, now) + GAP_MS)
    }
}

/** [part]: the Grade Test part ("visual", "mental", "muldiv", "flash", "listen"); null (left out of the JSON) for every other round. */
data class RoundQuestion(val que: String, val user_answer: String, val is_correct: Boolean, val index: Int, val part: String? = null)

/** One finished Level 3 / Level 4 round (type "level3" / "level4", label = the mode, level = the settings text). */
data class LevelRound(
    val id: String,
    val student: String,
    val type: String,
    val label: String,
    val level: String?,
    val questions: List<RoundQuestion>?,
    val no_of_questions: Int,
    val no_of_right_answers: Int,
    val total_time_taken: Int,
    val played_at: String,
) {
    /** The round as the server takes it (no student: the server knows who is logged in). */
    fun body(): Map<String, Any> {
        val out = linkedMapOf<String, Any>(
            "id" to id, "type" to type, "label" to label, "no_of_questions" to no_of_questions,
            "no_of_right_answers" to no_of_right_answers, "total_time_taken" to total_time_taken, "played_at" to played_at,
        )
        level?.let { out["level"] = it }
        questions?.let { list ->
            out["questions"] = list.map { q ->
                val m = linkedMapOf<String, Any>("que" to q.que, "user_answer" to q.user_answer, "is_correct" to q.is_correct, "index" to q.index)
                q.part?.let { m["part"] = it }   // Grade Test only: Level 3 / 4 questions stay exactly as before
                m
            }
        }
        return out
    }

    companion object {
        // the server's limits: longer text or more questions would make it skip the round
        const val MAX_QUESTIONS = 300
        const val MAX_QUESTION_TEXT = 200
        const val MAX_ANSWER_TEXT = 50

        /**
         * A new round played now (or at [playedAt]). [total] defaults to the number of questions (a score-only round, like
         * Speed Drill, gives its count and no questions).
         */
        fun make(
            student: String, type: String, label: String, level: String?, questions: List<RoundQuestion>?,
            total: Int? = null, right: Int, seconds: Int, playedAt: Long = System.currentTimeMillis(),
        ): LevelRound {
            val kept = questions?.take(MAX_QUESTIONS)?.map {
                it.copy(que = it.que.take(MAX_QUESTION_TEXT), user_answer = it.user_answer.take(MAX_ANSWER_TEXT))
            }
            val count = maxOf(total ?: questions?.size ?: 0, 0)
            return LevelRound(
                id = UUID.randomUUID().toString().uppercase(Locale.US), student = student, type = type, label = label,
                level = level, questions = kept?.takeIf { it.isNotEmpty() }, no_of_questions = count,
                no_of_right_answers = right.coerceIn(0, count), total_time_taken = seconds.coerceIn(0, 86_400),
                played_at = isoTime(playedAt),
            )
        }

        private fun isoTime(millis: Long): String = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
            .apply { timeZone = TimeZone.getTimeZone("UTC") }
            .format(Date(millis))
    }
}

object RoundQueue {
    const val PER_CALL = 100
    const val KEEP = 500
    const val KEY = "progress_round_queue"
    private val lock = Any()

    fun adding(round: LevelRound, list: List<LevelRound>): List<LevelRound> = (list + round).takeLast(KEEP)

    /** The rounds to send now: the logged-in student's, oldest first, at most 100. */
    fun batch(list: List<LevelRound>, student: String): List<LevelRound> = list.filter { it.student == student }.take(PER_CALL)

    fun removing(ids: List<String>, list: List<LevelRound>): List<LevelRound> {
        val done = ids.map { it.lowercase(Locale.US) }.toHashSet()
        return list.filter { it.id.lowercase(Locale.US) !in done }
    }

    fun encode(list: List<LevelRound>): String {
        val array = JsonArray()
        list.forEach { round ->
            val item = JsonObject()
            item.addProperty("id", round.id)
            item.addProperty("student", round.student)
            item.addProperty("type", round.type)
            item.addProperty("label", round.label)
            round.level?.let { item.addProperty("level", it) }
            round.questions?.let { questions ->
                val qs = JsonArray()
                questions.forEach { q ->
                    qs.add(JsonObject().apply {
                        addProperty("que", q.que); addProperty("user_answer", q.user_answer)
                        addProperty("is_correct", q.is_correct); addProperty("index", q.index)
                        q.part?.let { addProperty("part", it) }
                    })
                }
                item.add("questions", qs)
            }
            item.addProperty("no_of_questions", round.no_of_questions)
            item.addProperty("no_of_right_answers", round.no_of_right_answers)
            item.addProperty("total_time_taken", round.total_time_taken)
            item.addProperty("played_at", round.played_at)
            array.add(item)
        }
        return array.toString()
    }

    /** The saved queue; anything unreadable is dropped (never a crash). */
    fun decode(text: String): List<LevelRound> = try {
        JsonParser.parseString(text.ifBlank { "[]" }).asJsonArray.mapNotNull { element ->
            val o = element.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
            LevelRound(
                id = o.str("id") ?: return@mapNotNull null,
                student = o.str("student") ?: return@mapNotNull null,
                type = o.str("type") ?: return@mapNotNull null,
                label = o.str("label") ?: return@mapNotNull null,
                level = o.str("level"),
                questions = o.get("questions")?.takeIf { it.isJsonArray }?.asJsonArray?.mapNotNull { qe ->
                    val q = qe.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
                    RoundQuestion(q.str("que") ?: "", q.str("user_answer") ?: "", q.bool("is_correct"), q.int("index"), q.str("part"))
                },
                no_of_questions = o.int("no_of_questions"),
                no_of_right_answers = o.int("no_of_right_answers"),
                total_time_taken = o.int("total_time_taken"),
                played_at = o.str("played_at") ?: return@mapNotNull null,
            )
        }
    } catch (e: Exception) {
        emptyList()
    }

    fun load(prefs: AppPreferencesHelper): List<LevelRound> = synchronized(lock) { decode(prefs.getCustomParam(KEY, "")) }

    fun add(prefs: AppPreferencesHelper, round: LevelRound) = synchronized(lock) {
        prefs.setCustomParam(KEY, encode(adding(round, decode(prefs.getCustomParam(KEY, "")))))
    }

    fun forget(prefs: AppPreferencesHelper, ids: List<String>) {
        if (ids.isEmpty()) return
        synchronized(lock) { prefs.setCustomParam(KEY, encode(removing(ids, decode(prefs.getCustomParam(KEY, ""))))) }
    }
}

object ProgressAck {
    /** The parts every server version saves (from before 2026-12). */
    val OLD_PARTS = setOf("learning_path", "streak", "games", "usage")

    data class Reply(val accepted: List<String>?, val roundsDone: List<String>)

    /**
     * The sent parts whose marker may be saved: the ones the server listed as saved, or with an older server (no list) the
     * parts it always saved. A part not confirmed is sent again on the next check.
     */
    fun confirmed(sent: List<String>, accepted: List<String>?): List<String> {
        val ok = accepted?.toSet() ?: OLD_PARTS
        return sent.filter { it in ok }
    }

    /** How long the new parts wait after an older server's reply (it does not save them, so sending them again is wasted). */
    const val OLD_SERVER_PAUSE_MS = 6 * 60 * 60 * 1000L

    /**
     * The new parts (rounds, Free Mode minutes, worksheets) are left out, and send nothing on their own, for 6 hours after an
     * older server answered at [oldServerAt] (a clock moved back ends the wait).
     */
    fun newPartsPaused(oldServerAt: Long?, now: Long): Boolean =
        oldServerAt != null && now - oldServerAt in 0 until OLD_SERVER_PAUSE_MS

    /** The `data` of the server's answer: { saved, accepted?, rounds_done? }. */
    fun parse(data: JsonObject?): Reply {
        fun list(name: String): List<String>? = data?.get(name)?.takeIf { it.isJsonArray }?.asJsonArray
            ?.mapNotNull { e -> e.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }?.asString }
        return Reply(list("accepted"), list("rounds_done") ?: emptyList())
    }
}

object LessonParts {
    /** Level 2 chapter 5 (Meet Formulas) is reading only. */
    const val READ_KEY = "l2_read_5"
    private val LESSONS = listOf(1 to 5, 2 to 10)

    fun learnKey(level: Int, lesson: Int) = "l${level}_learn_done_$lesson"
    fun practiceKey(level: Int, lesson: Int) = "l${level}_practice_done_$lesson"

    fun markLearn(prefs: AppPreferencesHelper, level: Int, lesson: Int) = prefs.setCustomParamInt(learnKey(level, lesson), 1)
    fun markPractice(prefs: AppPreferencesHelper, level: Int, lesson: Int) = prefs.setCustomParamInt(practiceKey(level, lesson), 1)
    fun markRead(prefs: AppPreferencesHelper) = prefs.setCustomParamInt(READ_KEY, 1)

    /**
     * { "level1": { "1": { "learn": 1, "practice": 1 } }, "level2": { "5": { "read": 1 } } } with only what was done; empty
     * when nothing was (then the learning path is sent exactly as before). [saved] reads one Int key.
     */
    fun read(saved: (String) -> Int): Map<String, Map<String, Map<String, Int>>> {
        val out = linkedMapOf<String, Map<String, Map<String, Int>>>()
        LESSONS.forEach { (level, count) ->
            val lessons = linkedMapOf<String, Map<String, Int>>()
            for (lesson in 1..count) {
                val part = linkedMapOf<String, Int>()
                if (saved(learnKey(level, lesson)) > 0) part["learn"] = 1
                if (saved(practiceKey(level, lesson)) > 0) part["practice"] = 1
                if (level == 2 && lesson == 5 && saved(READ_KEY) > 0) part["read"] = 1
                if (part.isNotEmpty()) lessons[lesson.toString()] = part
            }
            if (lessons.isNotEmpty()) out["level$level"] = lessons
        }
        return out
    }
}

object WorksheetCounts {
    const val KEY = "worksheet_downloads"

    /** { "<card>": { "n": count, "d": "yyyy-MM-dd" } } for the cards made at least once. */
    fun read(text: String): Map<String, Map<String, Any>> = try {
        val json = JsonParser.parseString(text.ifBlank { "{}" }).asJsonObject
        val out = linkedMapOf<String, Map<String, Any>>()
        json.entrySet().forEach { (card, value) ->
            val entry = value.takeIf { it.isJsonObject }?.asJsonObject ?: return@forEach
            val n = entry.get("n")?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isNumber }?.asInt ?: return@forEach
            if (n <= 0) return@forEach
            val kept = linkedMapOf<String, Any>("n" to n)
            entry.str("d")?.let { kept["d"] = it }
            out[card] = kept
        }
        out
    } catch (e: Exception) {
        emptyMap()
    }
}

/** When the minutes per day (time in the app, Free Mode) go again: at most every 3 hours, or on a new day (so yesterday's
 *  total is complete), or for a new student; [force] = at once (the parent report is opening). */
object MinuteRule {
    const val EVERY_MS = 3 * 60 * 60 * 1000L

    /** [stamp] = "<student>|<epoch ms>|<day>" of the last confirmed send. */
    fun due(stamp: String?, student: String, nowMs: Long, today: String, force: Boolean): Boolean {
        if (force) return true
        val parts = (stamp ?: "").split("|")
        if (parts.size < 3 || parts[0] != student) return true
        val at = parts[1].toLongOrNull() ?: return true
        return parts[2] != today || nowMs - at >= EVERY_MS
    }
}

object MinuteLog {
    /** A single stretch longer than this is a phone left on with the screen open, not use. */
    const val MAX_STRETCH_SECONDS = 3 * 60 * 60L

    /** The days after a stretch of [seconds] that ended on [day]: added to that day; days before [oldest] are dropped. */
    fun adding(seconds: Long, day: String, oldest: String, days: Map<String, Long>): Map<String, Long> {
        val counted = seconds.coerceIn(0L, MAX_STRETCH_SECONDS)
        if (counted <= 0L) return days
        val out = days.toMutableMap()
        out[day] = (out[day] ?: 0L) + counted
        return out.filterKeys { it >= oldest }
    }

    /** Minutes per day from [oldest] on (days under half a minute are left out, a day is at most 1440 minutes). */
    fun minutes(days: Map<String, Long>, oldest: String): Map<String, Int> =
        days.filter { it.key >= oldest && it.value >= 30L }.mapValues { ((it.value + 30L) / 60L).toInt().coerceAtMost(1440) }.toSortedMap()

    /** { "yyyy-MM-dd": seconds } saved as JSON text. */
    fun decode(text: String): Map<String, Long> = try {
        val json = JsonParser.parseString(text.ifBlank { "{}" }).asJsonObject
        json.entrySet().mapNotNull { (day, v) ->
            v.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isNumber }?.let { day to it.asLong }
        }.toMap()
    } catch (e: Exception) {
        emptyMap()
    }

    fun encode(days: Map<String, Long>): String = JsonObject().apply { days.toSortedMap().forEach { (d, s) -> addProperty(d, s) } }.toString()
}

private fun JsonObject.str(name: String): String? = get(name)?.takeIf { it.isJsonPrimitive }?.asString
private fun JsonObject.int(name: String): Int = get(name)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isNumber }?.asInt ?: 0
private fun JsonObject.bool(name: String): Boolean = get(name)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isBoolean }?.asBoolean ?: false

/**
 * The streak at login: the phone's (a guest's play before the login, or nothing after a logout) and the saved one, combined
 * the way the server does it (backend progress-rules.js mergeStreak, 2026-12-07): the newer last day wins; a shorter phone
 * streak that reaches back to the saved one's last day or the day after it carries it on by the phone's days after the saved
 * last day; a phone with at least the saved count keeps its own count and shields (a day saved by a shield adds 1, not 2);
 * the same day: the higher. Impossible days and days after tomorrow (a phone clock set ahead) count as none, numbers are
 * capped at MAX_COUNT. Same as the iPhone's StreakMerge.
 */
object StreakMerge {
    /** last: "yyyy-MM-dd", "" = no day finished yet */
    data class Value(val current: Int, val last: String, val shields: Int)

    /** numbers above this are capped, so odd saved data can never wrap or crash */
    const val MAX_COUNT = 100_000

    /** [today]: the phone's own day ("yyyy-MM-dd"); a last day after today + 1 counts as none */
    fun merge(saved: Value, mine: Value, today: String = localToday()): Value {
        val limit = ZoneDay.index(today)?.plus(1)
        val s = clean(saved, limit)
        val m = clean(mine, limit)
        if (m.last > s.last) {
            // a shorter phone streak whose days reach back to the saved last day or the day after it: the saved streak goes on
            // by the phone's days after the saved last day
            val savedLast = ZoneDay.index(s.last)
            val myLast = ZoneDay.index(m.last)
            val carriesOn = savedLast != null && myLast != null && s.current > 0 && m.current > 0 && m.current <= s.current &&
                myLast - (m.current - 1) <= savedLast + 1
            if (!carriesOn) return m
            val newDays = minOf(m.current.toLong(), myLast!! - savedLast!!)
            return Value((s.current + newDays).coerceAtMost(MAX_COUNT.toLong()).toInt(), m.last, maxOf(s.shields, m.shields))
        }
        if (m.last == s.last) return if (m.current >= s.current) m else s
        return s
    }

    /** an impossible day ("2026-12-32") or one after [limit] counts as none; numbers 0..MAX_COUNT */
    private fun clean(v: Value, limit: Long?): Value {
        val day = ZoneDay.index(v.last)
        val last = if (day != null && (limit == null || day <= limit)) v.last else ""
        return Value(v.current.coerceIn(0, MAX_COUNT), last, v.shields.coerceIn(0, MAX_COUNT))
    }

    private fun localToday(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
}

/**
 * The Game Zone daily challenge keeps its last day as a day number (days since 1970, UTC, as the games count them); the
 * progress call sends it as "yyyy-MM-dd". Same as the iPhone's ZoneDay.
 */
object ZoneDay {
    private fun format() = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC"); isLenient = false }

    fun date(index: Long): String = format().format(Date(index * 86_400_000L))

    fun index(date: String): Long? {
        val d = try { format().parse(date) } catch (e: Exception) { null } ?: return null
        if (format().format(d) != date) return null
        return Math.floorDiv(d.time, 86_400_000L)
    }
}

/**
 * A 50-level map as the games keep it ("3,2,0,...": stars 0..3 per level, level 1 first) and as the progress call sends it:
 * { "<level>": stars } for the levels with stars (owner 2026-12-07: the maps come back after a new login). Same as the
 * iPhone's StarMap.
 */
object StarMap {
    fun levels(csv: String): Map<String, Int> {
        if (csv.isEmpty()) return emptyMap()
        val out = linkedMapOf<String, Int>()
        csv.split(",").forEachIndexed { i, text ->
            val n = text.trim().toIntOrNull() ?: return@forEachIndexed
            if (n > 0) out["${i + 1}"] = minOf(n, 3)
        }
        return out
    }

    /** The phone's map with the saved levels put back: each level keeps its higher stars (never lowered). */
    fun merged(csv: String, saved: Map<String, Int>): String {
        val stars = if (csv.isEmpty()) mutableListOf() else csv.split(",").map { (it.trim().toIntOrNull() ?: 0).coerceIn(0, 3) }.toMutableList()
        saved.forEach { (text, value) ->
            val level = text.toIntOrNull()?.takeIf { it in 1..500 } ?: return@forEach
            if (value <= 0) return@forEach
            while (stars.size < level) stars.add(0)
            stars[level - 1] = maxOf(stars[level - 1], minOf(value, 3))
        }
        return stars.joinToString(",")
    }
}
