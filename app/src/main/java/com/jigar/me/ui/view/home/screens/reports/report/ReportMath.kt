package com.jigar.me.ui.view.home.screens.reports.report

import com.google.gson.JsonObject
import com.google.gson.JsonPrimitive
import com.jigar.me.R
import com.jigar.me.ui.view.home.screens.reports.viewmodels.DateFilterType
import com.jigar.me.utils.StreakManager
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.roundToInt

/*
 * The parent report's plain rules (no screens, no network), checked by ParentReportTest. Same rules as the iPhone's
 * ReportMath.swift: which activity a result belongs to, bars per day / week / month, right %, lessons, streak, games,
 * worksheets, the dates sent to the server, and the sample report a free parent sees when their child has nothing yet.
 */

/** The activities a parent sees, one row each (older result names merged). */
enum class ReportActivity {
    EXAM, EXERCISE, CCM, PRACTICE, LEVEL3, LEVEL4, GRADE;

    companion object {
        fun from(type: String?): ReportActivity? = when (type?.lowercase(Locale.ROOT)) {
            "exam" -> EXAM
            "exercise" -> EXERCISE
            "ccm" -> CCM
            "formal_answer", "final_answer", "step_by_step_answer" -> PRACTICE
            "level3" -> LEVEL3
            "level4" -> LEVEL4
            "grade" -> GRADE   // Grade Test (2026-12-09)
            else -> null
        }
    }
}

/** One bar covers a day, a week or a month, so a long date range still fits its card. */
enum class BarStep {
    DAY, WEEK, MONTH;

    companion object {
        fun step(filter: DateFilterType): BarStep = when (filter) {
            DateFilterType.LAST_3_MONTH, DateFilterType.LAST_6_MONTH -> WEEK
            DateFilterType.LAST_1_YEAR -> MONTH
            else -> DAY
        }
    }
}

data class ReportBar(
    /** The first day of the period ("2026-12-05", the week's first day, or "2026-12-01"). */
    val start: String,
    val right: Int,
    val wrong: Int,
    val freeMinutes: Int,
    val otherMinutes: Int,
) {
    val questions: Int get() = right + wrong
    val minutes: Int get() = freeMinutes + otherMinutes
}

data class ActivityRow(val activity: ReportActivity, val sessions: Int, val questions: Int, val rightAnswers: Int, val seconds: Int)

/** A Level 1 lesson / Level 2 chapter: quiz stars (null = no quiz played), Learn and Practice done, chapter 5 read. */
data class ReportLesson(val number: Int, val stars: Int?, val learn: Boolean, val practice: Boolean, val read: Boolean)

sealed class GameBest {
    data class Score(val value: Int) : GameBest()
    data class Time(val seconds: Int) : GameBest()
    data class Stars(val count: Int) : GameBest()
    data class Solved(val count: Int) : GameBest()
}

data class ReportGame(val id: String, val opened: Int, val lastOpened: String?, val best: GameBest?)

data class ReportWorksheet(val card: String, val count: Int, val day: String?)

object ReportMath {
    /** The report call's time limit (the default is about a minute): on Wi-Fi without internet "Try again" shows sooner. */
    const val CALL_TIMEOUT_MS = 20_000L

    /** [call]'s answer, or null when it takes longer than [limitMs] (the call is then cancelled). */
    suspend fun <T> withinCallLimit(limitMs: Long = CALL_TIMEOUT_MS, call: suspend () -> T): T? = withTimeoutOrNull(limitMs) { call() }

    /** The Needs practice card with no topic: "great work" when the dates had enough answers, else "not enough answers yet". */
    fun needsPracticeEmptyText(enough: Boolean): Int =
        if (enough) R.string.report_needs_practice_great else R.string.report_needs_practice_empty

    /** Right answers in % (rounded), null when there were no questions. */
    fun accuracy(right: Int, questions: Int): Int? =
        if (questions <= 0) null else (right * 100.0 / questions).roundToInt()

    /** One row per activity, most questions first; result types the app does not know are left out. */
    fun activities(rows: List<ReportTypeRow>): List<ActivityRow> {
        val sums = linkedMapOf<ReportActivity, IntArray>()
        for (row in rows) {
            val activity = ReportActivity.from(row.type) ?: continue
            val s = sums.getOrPut(activity) { IntArray(4) }
            s[0] += row.sessions; s[1] += row.questions; s[2] += row.rightAnswers; s[3] += row.seconds
        }
        return ReportActivity.entries.mapNotNull { a -> sums[a]?.let { ActivityRow(a, it[0], it[1], it[2], it[3]) } }
            .sortedByDescending { it.questions }
    }

    /**
     * (current, best) days. The current one as Home shows it (StreakManager.displayStreak): the saved one while it is alive
     * (its last day is [today] or yesterday, or the day before with a shield), 0 once broken (2026-12-07).
     */
    fun streak(value: JsonObject?, today: String = StreakManager.today()): Pair<Int, Int> {
        val last = value?.str("last_day").orEmpty()
        val shields = value?.get("shields").intOrNull() ?: 0
        fun back(days: Int) = utcDay(today)?.let { text(it.apply { add(Calendar.DAY_OF_MONTH, -days) }) }
        val alive = last.isNotEmpty() && (last == today || last == back(1) || (last == back(2) && shields > 0))
        return (if (alive) value?.get("current").intOrNull() ?: 0 else 0) to (value?.get("longest").intOrNull() ?: 0)
    }

    /** Lessons 1..[count] of Level [level] (1 or 2) from the learning path the app sent. */
    fun lessons(level: Int, count: Int, learningPath: JsonObject?): List<ReportLesson> {
        val stars = learningPath?.obj("level$level")
        val parts = learningPath?.obj("parts")?.obj("level$level")
        return (1..maxOf(count, 1)).map { n ->
            val part = parts?.obj("$n")
            ReportLesson(
                number = n,
                stars = stars?.get("$n").intOrNull(),
                learn = (part?.get("learn").intOrNull() ?: 0) > 0,
                practice = (part?.get("practice").intOrNull() ?: 0) > 0,
                read = (part?.get("read").intOrNull() ?: 0) > 0,
            )
        }
    }

    /** The games the child played, most played first. */
    fun games(value: JsonObject?): List<ReportGame> {
        val all = value ?: return emptyList()
        return all.entrySet().mapNotNull { (id, element) ->
            val game = element as? JsonObject ?: return@mapNotNull null
            val opened = game.get("opened").intOrNull() ?: 0
            val best = gameBest(game)
            if (opened <= 0 && best == null) return@mapNotNull null
            ReportGame(id, opened, game.str("last_opened"), best)
        }.sortedWith(compareByDescending<ReportGame> { it.opened }.thenBy { it.id })
    }

    /** A game's best: the highest score of any level, else the fastest time, else its stars, else the puzzles solved. */
    fun gameBest(game: JsonObject?): GameBest? {
        fun numbers(key: String): List<Int> = game?.obj(key)?.entrySet()?.mapNotNull { it.value.intOrNull() }.orEmpty()
        numbers("best").maxOrNull()?.let { return GameBest.Score(it) }
        numbers("best_time").filter { it > 0 }.minOrNull()?.let { return GameBest.Time(it) }
        // stars come per tier ({"easy": 3, "hard": 2}); a single number is read too
        val stars = game?.obj("stars")?.let { numbers("stars").sum() } ?: game?.get("stars").intOrNull()
        stars?.takeIf { it > 0 }?.let { return GameBest.Stars(it) }
        val solved = numbers("solved").sum()
        return if (solved > 0) GameBest.Solved(solved) else null
    }

    /** Worksheets printed or shared per card, in the maker's card order. */
    fun worksheets(value: JsonObject?): List<ReportWorksheet> {
        val order = listOf("addSub", "multiply", "divide")
        return value?.entrySet().orEmpty().mapNotNull { (card, element) ->
            val entry = element as? JsonObject ?: return@mapNotNull null
            val n = entry.get("n").intOrNull()?.takeIf { it > 0 } ?: return@mapNotNull null
            ReportWorksheet(card, n, entry.str("d"))
        }.sortedWith(compareBy<ReportWorksheet> { order.indexOf(it.card).let { i -> if (i < 0) 99 else i } }.thenBy { it.card })
    }

    /** Minutes per day ("2026-12-05" to 12). */
    fun minutes(value: JsonObject?): Map<String, Int> =
        value?.entrySet().orEmpty().mapNotNull { (day, v) -> v.intOrNull()?.let { day to maxOf(it, 0) } }.toMap()

    /** The parent's whole days [fromDay]..[toDay] as the exact times the server takes ("2026-12-01T00:00:00+05:30"). */
    fun instants(fromDay: String, toDay: String, zone: TimeZone): Pair<String, String> {
        val start = calendarAt(fromDay, zone)
        val end = calendarAt(toDay, zone).apply {
            set(Calendar.HOUR_OF_DAY, 23); set(Calendar.MINUTE, 59); set(Calendar.SECOND, 59)
        }
        return iso(start) to iso(end)
    }

    /**
     * One bar per period of [fromDay]..[toDay] (empty periods as zeros): right and wrong answers, and the minutes in the
     * app split into Free Mode and the rest. Weeks start on [firstDayOfWeek] (Calendar.SUNDAY..SATURDAY, the phone's own).
     */
    fun bars(
        daily: List<ReportDailyRow>, usage: Map<String, Int>, freeMode: Map<String, Int>,
        fromDay: String, toDay: String, step: BarStep, firstDayOfWeek: Int,
    ): List<ReportBar> {
        val first = utcDay(fromDay) ?: return emptyList()
        val last = utcDay(toDay) ?: return emptyList()
        if (first.after(last)) return emptyList()

        val right = HashMap<String, Int>()
        val questions = HashMap<String, Int>()
        for (row in daily) {
            right[row.day] = (right[row.day] ?: 0) + row.rightAnswers
            questions[row.day] = (questions[row.day] ?: 0) + row.questions
        }

        val sums = linkedMapOf<String, IntArray>()
        val date = first.clone() as Calendar
        while (!date.after(last)) {
            val key = text(date)
            val period = periodStart(date, step, firstDayOfWeek)
            val s = sums.getOrPut(period) { IntArray(4) }
            val inApp = usage[key] ?: 0
            val free = minOf(freeMode[key] ?: 0, inApp)
            s[0] += right[key] ?: 0
            s[1] += questions[key] ?: 0
            s[2] += free
            s[3] += inApp - free
            date.add(Calendar.DAY_OF_MONTH, 1)
        }
        return sums.map { (start, s) -> ReportBar(start, s[0], maxOf(s[1] - s[0], 0), s[2], maxOf(s[3], 0)) }
    }

    /**
     * True when the report has nothing to show: no results in the dates and nothing "so far" (no lesson progress, streak,
     * game, worksheet or finished practice set). A free parent then sees the sample under the lock instead of an empty page.
     * Both apps always send the learning path and streak, so a progress row with only zeros counts as nothing.
     */
    fun nothingYet(report: ParentReport): Boolean {
        if (report.summary.sessions > 0) return false
        val progress = report.progress
        val lessons = lessons(1, 5, progress?.learningPath) + lessons(2, 10, progress?.learningPath)
        val (current, best) = streak(progress?.streak)
        return lessons.none { (it.stars ?: 0) > 0 || it.learn || it.practice || it.read } &&
            current <= 0 && best <= 0 &&
            games(progress?.games).isEmpty() &&
            worksheets(progress?.worksheets).isEmpty() &&
            report.practice.none { it.done > 0 }
    }

    /** A made-up report for a free parent whose child has nothing yet (shown blurred under the lock card). */
    fun sample(toDay: String): ParentReport {
        val last = utcDay(toDay) ?: utcToday()
        val pattern = listOf(12, 0, 18, 9, 24, 0, 15, 20, 6, 0, 22, 14, 10, 26)
        val daily = pattern.mapIndexedNotNull { i, count ->
            if (count <= 0) return@mapIndexedNotNull null
            val date = (last.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, i - pattern.size + 1) }
            ReportDailyRow(text(date), if (i % 2 == 0) "Exam" else "level3", count, count * 4 / 5)
        }
        val q = daily.sumOf { it.questions }
        val r = daily.sumOf { it.rightAnswers }
        fun obj(vararg pairs: Pair<String, Any>): JsonObject = JsonObject().apply {
            for ((k, v) in pairs) when (v) {
                is JsonObject -> add(k, v)
                is Number -> add(k, JsonPrimitive(v))
                else -> add(k, JsonPrimitive(v.toString()))
            }
        }
        val usage = JsonObject().apply { daily.forEach { add(it.day, JsonPrimitive(10 + it.questions)) } }
        val freeMode = JsonObject().apply { daily.take(5).forEach { add(it.day, JsonPrimitive(6)) } }
        val progress = ReportProgress(
            learningPath = obj(
                "level1" to obj("1" to 3, "2" to 3, "3" to 2),
                "level2" to obj("1" to 2),
                "parts" to obj("level1" to obj("1" to obj("learn" to 1, "practice" to 1), "2" to obj("learn" to 1, "practice" to 1))),
            ),
            // last day today, so the sample's streak shows as alive
            streak = obj("current" to 5, "longest" to 12, "last_day" to StreakManager.today()),
            games = obj(
                "balloon_pop" to obj("opened" to 8, "best" to obj("easy" to 42)),
                "sudoku" to obj("opened" to 3, "best_time" to obj("easy" to 260)),
            ),
            usage = usage,
            freeMode = freeMode,
            worksheets = obj("addSub" to obj("n" to 4, "d" to toDay)),
        )
        return ParentReport(
            summary = ReportSummary(sessions = daily.size, questions = q, rightAnswers = r, seconds = q * 9, activeDays = daily.size),
            daily = daily,
            byType = listOf(
                ReportTypeRow("Exam", 6, q / 2, r / 2, q * 4),
                ReportTypeRow("level3", daily.size - 6, q - q / 2, r - r / 2, q * 5),
            ),
            needsPractice = listOf(
                ReportTopicRow("level3", mode = "flash", questions = 20, rightAnswers = 11),
                ReportTopicRow("level4", mode = "fill_blank", level = "Table 7", questions = 15, rightAnswers = 10),
            ),
            progress = progress,
            practice = listOf(ReportPracticeLevel("Level 1", 20, 14), ReportPracticeLevel("Level 2", 20, 3)),
            needsPracticeEnough = true,
        )
    }

    // --- days ("2026-12-05") as calendars

    private val UTC: TimeZone = TimeZone.getTimeZone("UTC")

    private fun parts(text: String): List<Int>? =
        text.take(10).split("-").mapNotNull { it.toIntOrNull() }.takeIf { it.size == 3 }

    /** Midnight of [text] in [zone] (Gregorian). */
    private fun calendarAt(text: String, zone: TimeZone): Calendar {
        val p = parts(text)
        return Calendar.getInstance(zone, Locale.US).apply {
            clear()
            if (p != null) set(p[0], p[1] - 1, p[2], 0, 0, 0) else timeInMillis = System.currentTimeMillis()
        }
    }

    private fun utcDay(text: String): Calendar? = parts(text)?.let { calendarAt(text, UTC) }

    private fun utcToday(): Calendar = Calendar.getInstance(UTC, Locale.US).apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }

    private fun text(c: Calendar): String =
        String.format(Locale.US, "%04d-%02d-%02d", c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))

    /** "2026-12-01T00:00:00+05:30" (or "...Z" in UTC), digits always 0-9. */
    private fun iso(c: Calendar): String {
        val offsetMin = c.timeZone.getOffset(c.timeInMillis) / 60_000
        val zone = if (offsetMin == 0) "Z" else String.format(
            Locale.US, "%s%02d:%02d", if (offsetMin < 0) "-" else "+", abs(offsetMin) / 60, abs(offsetMin) % 60,
        )
        return String.format(
            Locale.US, "%04d-%02d-%02dT%02d:%02d:%02d%s",
            c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH),
            c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), c.get(Calendar.SECOND), zone,
        )
    }

    private fun periodStart(date: Calendar, step: BarStep, firstDayOfWeek: Int): String = when (step) {
        BarStep.DAY -> text(date)
        BarStep.WEEK -> {
            val back = (date.get(Calendar.DAY_OF_WEEK) - firstDayOfWeek + 7) % 7
            text((date.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, -back) })
        }
        BarStep.MONTH -> String.format(Locale.US, "%04d-%02d-01", date.get(Calendar.YEAR), date.get(Calendar.MONTH) + 1)
    }
}

/** Each report ask gets a number; an answer that is not for the newest ask is dropped (the parent changed the dates). */
class ReportRequestGate {
    private var newest = 0

    fun next(): Int = ++newest

    fun isLatest(n: Int): Boolean = n == newest
}
