package com.jigar.me

import com.google.gson.JsonParser
import com.jigar.me.ui.view.home.screens.reports.report.BarStep
import com.jigar.me.ui.view.home.screens.reports.report.GameBest
import com.jigar.me.ui.view.home.screens.reports.report.ParentReport
import com.jigar.me.ui.view.home.screens.reports.report.ParentReportParser
import com.jigar.me.ui.view.home.screens.reports.report.ReportActivity
import com.jigar.me.ui.view.home.screens.reports.report.ReportMath
import com.jigar.me.ui.view.home.screens.reports.report.ReportRequestGate
import com.jigar.me.ui.view.home.screens.reports.viewmodels.DateFilterType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import java.util.Calendar
import java.util.TimeZone

/** The parent report's plain rules (same checks as the iPhone's Scripts/ReportCheck). */
class ParentReportTest {
    private fun parse(text: String): ParentReport = ParentReportParser.parse(JsonParser.parseString(text).asJsonObject)

    private val full = parse(
        """
        {"time_zone":"Asia/Kolkata","summary":{"sessions":3,"questions":30,"right_answers":24,"seconds":600,"active_days":2,"last_at":"2026-12-05T10:00:00.000Z"},
         "daily":[{"day":"2026-12-04","type":"Exam","questions":10,"right_answers":8},{"day":"2026-12-05","type":"exercise","questions":20,"right_answers":16}],
         "by_type":[{"type":"Exam","sessions":1,"questions":10,"right_answers":8,"seconds":60},{"type":"exam","sessions":1,"questions":5,"right_answers":5,"seconds":30},
                    {"type":"final_answer","sessions":2,"questions":20,"right_answers":10,"seconds":90},{"type":"puzzle","sessions":1,"questions":99,"right_answers":1,"seconds":1}],
         "needs_practice":[{"type":"level4","name":null,"mode":"fill_blank","level":"Table 7","questions":12,"right_answers":5}],
         "progress":{"learning_path":{"level1":{"1":3,"2":1},"level2":{"1":2},"parts":{"level1":{"1":{"learn":1,"practice":1}},"level2":{"5":{"read":1}}}},
           "streak":{"current":4,"longest":9,"last_day":"2026-12-05"},"games":{"sudoku":{"opened":5,"best_time":{"easy":300,"hard":200}},"balloon_pop":{"opened":2,"best":{"easy":10,"hard":40}},"cross_math":{"opened":1,"stars":{"easy":3,"hard":2},"levels_done":{"easy":1,"hard":1}},"kakuro":"bad"},
           "usage":{"2026-12-05":50},"free_mode":{"2026-12-05":70},"worksheets":{"divide":{"n":2,"d":"2026-12-05"},"addSub":{"n":5}}},
         "practice":[{"id":"c1","name":"Level 3","sets":20,"done":5,"pages":[]}]}
        """
    )

    // --- a child with no results and no progress: parses, everything empty

    @Test fun `an empty answer gives empty lists and no progress`() {
        val r = parse("""{"summary":{"sessions":0},"progress":null}""")
        assertEquals(0, r.summary.sessions)
        assertTrue(r.daily.isEmpty() && r.byType.isEmpty() && r.needsPractice.isEmpty() && r.practice.isEmpty())
        assertNull(r.progress)
    }

    @Test fun `no summary at all gives zeros`() = assertEquals(0, parse("{}").summary.questions)

    @Test fun `a null answer gives an empty report`() = assertEquals(0, ParentReportParser.parse(null).summary.sessions)

    @Test fun `numbers sent as text are read`() =
        assertEquals(12, parse("""{"summary":{"questions":"12","right_answers":7.6}}""").summary.questions)

    @Test fun `an odd row is skipped, the rest kept`() =
        assertEquals(1, parse("""{"daily":[{"type":"exam"},{"day":"2026-12-05","type":"exam","questions":3,"right_answers":2},5]}""").daily.size)

    // --- a full answer

    @Test fun `topic fields`() {
        val topic = full.needsPractice.single()
        assertEquals("fill_blank", topic.mode)
        assertEquals("Table 7", topic.level)
        assertNull(topic.name)
    }

    // the server says whether the dates had enough answers (old servers send nothing: the old "not enough answers" line stays)
    @Test fun `enough answers flag is read, missing or odd means no`() {
        assertTrue(parse("""{"needs_practice_enough":true}""").needsPracticeEnough)
        assertFalse(parse("{}").needsPracticeEnough)
        assertFalse(parse("""{"needs_practice_enough":"yes"}""").needsPracticeEnough)
        assertFalse(parse("""{"needs_practice_enough":null}""").needsPracticeEnough)
    }

    @Test fun `empty needs practice text`() {
        assertEquals(com.jigar.me.R.string.report_needs_practice_great, ReportMath.needsPracticeEmptyText(enough = true))
        assertEquals(com.jigar.me.R.string.report_needs_practice_empty, ReportMath.needsPracticeEmptyText(enough = false))
    }

    @Test fun `practice level`() {
        val level = full.practice.single()
        assertEquals("Level 3", level.name)
        assertEquals(5, level.done)
        assertEquals(20, level.sets)
    }

    @Test fun `streak`() = assertEquals(4 to 9, ReportMath.streak(full.progress?.streak, today = "2026-12-05"))

    // the current streak as Home shows it: alive when the last day is today or yesterday, or the day before with a shield;
    // 0 once broken, the best stays (review 2026-12-07)
    private fun streakOn(today: String, text: String) = ReportMath.streak(JsonParser.parseString(text).asJsonObject, today)

    @Test fun `streak - alive today or yesterday`() {
        assertEquals(12 to 15, streakOn("2026-12-07", """{"current":12,"longest":15,"last_day":"2026-12-07","shields":0}"""))
        assertEquals(12 to 15, streakOn("2026-12-07", """{"current":12,"longest":15,"last_day":"2026-12-06","shields":0}"""))
        assertEquals(3 to 3, streakOn("2027-01-01", """{"current":3,"longest":3,"last_day":"2026-12-31","shields":0}"""))
    }

    @Test fun `streak - the day before yesterday only with a shield`() {
        assertEquals(12 to 15, streakOn("2026-12-07", """{"current":12,"longest":15,"last_day":"2026-12-05","shields":1}"""))
        assertEquals(0 to 15, streakOn("2026-12-07", """{"current":12,"longest":15,"last_day":"2026-12-05","shields":0}"""))
    }

    @Test fun `streak - a broken one shows 0, the best stays`() {
        assertEquals(0 to 15, streakOn("2026-12-07", """{"current":12,"longest":15,"last_day":"2026-12-01","shields":2}"""))
        assertEquals(0 to 15, streakOn("2026-12-07", """{"current":12,"longest":15,"last_day":""}"""))
        assertEquals(0 to 15, streakOn("2026-12-07", """{"current":12,"longest":15}"""))
    }

    @Test fun `streak - the sample's streak is alive`() =
        assertEquals(5 to 12, ReportMath.streak(ReportMath.sample("2026-12-05").progress?.streak))

    @Test fun `level 1 lessons`() {
        val l1 = ReportMath.lessons(1, 5, full.progress?.learningPath)
        assertEquals(5, l1.size)
        assertEquals(3, l1[0].stars)
        assertTrue(l1[0].learn && l1[0].practice)
        assertFalse(l1[1].learn)
        assertEquals(1, l1[1].stars)
        assertNull(l1[4].stars)
    }

    @Test fun `level 2 chapter 5 read`() {
        val l2 = ReportMath.lessons(2, 10, full.progress?.learningPath)
        assertTrue(l2[4].read)
        assertFalse(l2[0].read)
    }

    @Test fun `games - played ones, most played first, a value that is not an object is skipped`() =
        assertEquals(listOf("sudoku", "balloon_pop", "cross_math"), ReportMath.games(full.progress?.games).map { it.id })

    @Test fun `game best - stars as the apps send them (per tier) are added up`() =
        assertEquals(GameBest.Stars(5), ReportMath.games(full.progress?.games).single { it.id == "cross_math" }.best)

    @Test fun `game best - lowest time, highest score`() {
        val games = ReportMath.games(full.progress?.games)
        assertEquals(GameBest.Time(200), games.single { it.id == "sudoku" }.best)
        assertEquals(GameBest.Score(40), games.single { it.id == "balloon_pop" }.best)
    }

    @Test fun `worksheets in card order`() =
        assertEquals(listOf("addSub", "divide"), ReportMath.worksheets(full.progress?.worksheets).map { it.card })

    @Test fun `minutes per day`() = assertEquals(mapOf("2026-12-05" to 50), ReportMath.minutes(full.progress?.usage))

    // --- activities: one row per activity, older names merged, unknown types left out

    @Test fun `activity names`() {
        assertEquals(ReportActivity.EXAM, ReportActivity.from("EXAM"))
        assertEquals(ReportActivity.PRACTICE, ReportActivity.from("final_answer"))
        assertEquals(ReportActivity.PRACTICE, ReportActivity.from("step_by_step_answer"))
        assertNull(ReportActivity.from("puzzle"))
        assertNull(ReportActivity.from(null))
    }

    @Test fun `activities merged, most questions first, unknown left out`() {
        val rows = ReportMath.activities(full.byType)
        assertEquals(listOf(ReportActivity.PRACTICE, ReportActivity.EXAM), rows.map { it.activity })
        assertEquals(15, rows.last().questions)
        assertEquals(2, rows.last().sessions)
    }

    // --- right %

    @Test fun `no questions gives no percent`() = assertNull(ReportMath.accuracy(0, 0))
    @Test fun `percent is rounded`() = assertEquals(67, ReportMath.accuracy(2, 3))

    // --- bars: every period of the dates, empty ones as zeros

    private val usage = mapOf("2026-12-05" to 50)
    private val freeMode = mapOf("2026-12-05" to 70)

    @Test fun `30 days give 30 bars, a day without practice is zero`() {
        val days = ReportMath.bars(full.daily, usage, freeMode, "2026-11-06", "2026-12-05", BarStep.DAY, Calendar.MONDAY)
        assertEquals(30, days.size)
        assertEquals("2026-11-06", days.first().start)
        assertEquals(0, days.first().right + days.first().wrong)
        assertEquals(16, days.last().right)
        assertEquals(4, days.last().wrong)
    }

    @Test fun `Free Mode is never more than the time in the app`() {
        val last = ReportMath.bars(full.daily, usage, freeMode, "2026-11-06", "2026-12-05", BarStep.DAY, Calendar.MONDAY).last()
        assertEquals(50, last.freeMinutes)
        assertEquals(0, last.otherMinutes)
    }

    @Test fun `a year by month`() {
        val months = ReportMath.bars(full.daily, emptyMap(), emptyMap(), "2025-12-06", "2026-12-05", BarStep.MONTH, Calendar.MONDAY)
        assertEquals(13, months.size)
        assertEquals("2025-12-01", months.first().start)
        assertEquals(24, months.last().right)
    }

    @Test fun `weeks start on the phone's first weekday`() {
        val weeks = ReportMath.bars(full.daily, emptyMap(), emptyMap(), "2026-11-06", "2026-12-05", BarStep.WEEK, Calendar.MONDAY)
        assertEquals("2026-11-02", weeks.first().start)
        assertEquals("2026-11-30", weeks.last().start)
    }

    @Test fun `bar size per date choice`() {
        assertEquals(BarStep.DAY, BarStep.step(DateFilterType.LAST_30_DAYS))
        assertEquals(BarStep.WEEK, BarStep.step(DateFilterType.LAST_3_MONTH))
        assertEquals(BarStep.WEEK, BarStep.step(DateFilterType.LAST_6_MONTH))
        assertEquals(BarStep.MONTH, BarStep.step(DateFilterType.LAST_1_YEAR))
        assertEquals(BarStep.DAY, BarStep.step(DateFilterType.THIS_MONTH))
    }

    // --- the dates sent to the server: the parent's whole days, with their offset

    @Test fun `instants with offset`() = assertEquals(
        "2026-12-01T00:00:00+05:30" to "2026-12-05T23:59:59+05:30",
        ReportMath.instants("2026-12-01", "2026-12-05", TimeZone.getTimeZone("Asia/Kolkata")),
    )

    @Test fun `instants in UTC end in Z`() = assertEquals(
        "2026-12-01T00:00:00Z" to "2026-12-01T23:59:59Z",
        ReportMath.instants("2026-12-01", "2026-12-01", TimeZone.getTimeZone("UTC")),
    )

    @Test fun `instants west of UTC`() = assertEquals(
        "2026-07-01T00:00:00-04:00" to "2026-07-02T23:59:59-04:00",
        ReportMath.instants("2026-07-01", "2026-07-02", TimeZone.getTimeZone("America/New_York")),
    )

    // --- the sample report for a free child with nothing yet: "nothing yet" = no results AND nothing so far to show.
    // Both apps always send learning_path and streak, so a progress row with only zeros is still "nothing yet".

    private val zerosOnly = parse(
        """{"summary":{"sessions":0},"progress":{"learning_path":{"level1":{"1":0,"2":0},"level2":{"1":0}},"streak":{"current":0,"longest":0}},"practice":[{"name":"Level 1","sets":20,"done":0}]}"""
    )

    @Test fun `a child with no results and only zeros has nothing yet`() = assertTrue(ReportMath.nothingYet(zerosOnly))

    @Test fun `a child with no progress row at all has nothing yet`() = assertTrue(ReportMath.nothingYet(parse("""{"summary":{"sessions":0},"progress":null}""")))

    @Test fun `results in the dates are something`() = assertFalse(ReportMath.nothingYet(full))

    @Test fun `no results but a streak is something`() = assertFalse(
        ReportMath.nothingYet(parse("""{"summary":{"sessions":0},"progress":{"streak":{"current":0,"longest":4}}}"""))
    )

    @Test fun `no results but a played game is something`() = assertFalse(
        ReportMath.nothingYet(parse("""{"summary":{"sessions":0},"progress":{"games":{"sudoku":{"opened":1}}}}"""))
    )

    @Test fun `no results but a finished practice set is something`() = assertFalse(
        ReportMath.nothingYet(parse("""{"summary":{"sessions":0},"practice":[{"name":"Level 1","sets":20,"done":1}]}"""))
    )

    @Test fun `the sample has numbers`() {
        val sample = ReportMath.sample("2026-12-05")
        assertTrue(sample.summary.sessions > 0)
        assertTrue(sample.daily.isNotEmpty())
        assertTrue(sample.progress != null)
    }

    // --- fast date changes: only the answer for the last chosen dates is shown

    @Test fun `an older answer is dropped`() {
        val gate = ReportRequestGate()
        val first = gate.next()
        val second = gate.next()
        assertFalse(gate.isLatest(first))
        assertTrue(gate.isLatest(second))
    }

    // the report call gives up after 20 s (the default is about a minute): on Wi-Fi without internet "Try again" shows sooner
    @Test fun `report call - gives up after its time limit`() = runBlocking {
        assertEquals(20_000L, ReportMath.CALL_TIMEOUT_MS)
        val started = System.currentTimeMillis()
        assertNull(ReportMath.withinCallLimit(100) { delay(5_000); 1 })
        assertTrue(System.currentTimeMillis() - started < 2_000)
        assertEquals(1, ReportMath.withinCallLimit(1_000) { 1 })
    }
}
