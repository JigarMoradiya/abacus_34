package com.jigar.me

import com.google.gson.JsonParser
import com.jigar.me.utils.progress.ChallengeTime
import com.jigar.me.utils.progress.LessonParts
import com.jigar.me.utils.progress.LevelRound
import com.jigar.me.utils.progress.MinuteLog
import com.jigar.me.utils.progress.MinuteRule
import com.jigar.me.utils.progress.ProgressAck
import com.jigar.me.utils.progress.ProgressThrottle
import com.jigar.me.utils.progress.RoundQuestion
import com.jigar.me.utils.progress.RoundQueue
import com.jigar.me.utils.progress.WorksheetCounts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

/** The rules of the progress call (same checks as the iPhone's Scripts/ProgressCheck). */
class ProgressRulesTest {
    private val t0 = 1_800_000_000_000L

    // --- throttle: at most one send every 5 minutes, 10 s after the first ask, at once when the app goes to the back

    @Test fun `first ask waits 10 s`() = assertEquals(t0 + 10_000, ProgressThrottle.nextSendAt(null, t0, false))
    @Test fun `an ask 1 min after a send waits for the 5 min gap`() = assertEquals(t0 + 240_000, ProgressThrottle.nextSendAt(t0 - 60_000, t0, false))
    @Test fun `an ask long after a send waits 10 s`() = assertEquals(t0 + 10_000, ProgressThrottle.nextSendAt(t0 - 600_000, t0, false))
    @Test fun `going to the background sends at once`() = assertEquals(t0, ProgressThrottle.nextSendAt(t0 - 5_000, t0, true))
    @Test fun `a clock moved back never makes the wait longer than 5 minutes`() =
        assertEquals(t0 + 300_000, ProgressThrottle.nextSendAt(t0 + 3_600_000, t0, false))

    @Test fun `60 asks in 10 minutes give at most 3 sends`() {
        var lastSent: Long? = null
        var waiting: Long? = null
        var sends = 0
        for (i in 0 until 60) {
            val now = t0 + i * 10_000L
            waiting?.let { if (it <= now) { sends++; lastSent = it; waiting = null } }
            if (waiting == null) waiting = ProgressThrottle.nextSendAt(lastSent, now, false)
        }
        waiting?.let { if (it <= t0 + 600_000) sends++ }
        assertTrue("got $sends", sends <= 3)
    }

    // --- rounds kept on the phone until the server confirms them

    private fun round(n: Int, student: String = "s1") = LevelRound(
        id = "ID-$n", student = student, type = "level3", label = "full_anzan", level = "1 digit · 5 numbers",
        questions = listOf(RoundQuestion("3+4", "7", true, 1)), no_of_questions = 1, no_of_right_answers = 1,
        total_time_taken = 9, played_at = "2026-12-05T10:00:00.000Z",
    )

    @Test fun `the queue keeps the newest 500`() {
        var queue = emptyList<LevelRound>()
        for (n in 1..510) queue = RoundQueue.adding(round(n), queue)
        assertEquals(500, queue.size)
        assertEquals("ID-11", queue.first().id)
    }

    @Test fun `only the logged-in student's rounds are sent, at most 100`() {
        val queue = listOf(round(1), round(2, "s2"), round(3))
        assertEquals(listOf("ID-2"), RoundQueue.batch(queue, "s2").map { it.id })
        assertEquals(100, RoundQueue.batch(List(150) { round(it) }, "s1").size)
    }

    @Test fun `confirmed ids are removed in any case`() {
        val queue = listOf(round(11), round(12), round(13))
        assertEquals(listOf("ID-13"), RoundQueue.removing(listOf("id-11", "ID-12"), queue).map { it.id })
    }

    @Test fun `the queue survives as text`() {
        val text = RoundQueue.encode(listOf(round(1), round(2)))
        assertEquals(listOf(round(1), round(2)), RoundQueue.decode(text))
        assertTrue(RoundQueue.decode("").isEmpty())
        assertTrue(RoundQueue.decode("not json").isEmpty())
    }

    @Test fun `the body has no student, and no empty level or questions`() {
        val body = round(1).body()
        assertNull(body["student"])
        assertEquals("ID-1", body["id"])
        assertEquals("1 digit · 5 numbers", body["level"])
        assertEquals("7", (body["questions"] as List<*>).filterIsInstance<Map<*, *>>().first()["user_answer"])
        val bare = round(2).copy(level = null, questions = null).body()
        assertFalse(bare.containsKey("level"))
        assertFalse(bare.containsKey("questions"))
    }

    @Test fun `a new round is cut to the server's limits`() {
        val long = LevelRound.make(
            student = "s1", type = "level4", label = "drill", level = "Table 7",
            questions = (1..320).map { RoundQuestion("7".repeat(250), "5".repeat(80), false, it) },
            right = 0, seconds = 5, playedAt = t0,
        )
        assertEquals(300, long.questions?.size)
        assertEquals(200, long.questions?.first()?.que?.length)
        assertEquals(50, long.questions?.first()?.user_answer?.length)
        assertEquals(320, long.no_of_questions)
        assertEquals("2027-01-15T08:00:00.000Z", long.played_at)
        UUID.fromString(long.id)
        val scoreOnly = LevelRound.make("s1", "level3", "speed_drill", null, null, total = 14, right = 12, seconds = 60, playedAt = t0)
        assertEquals(14, scoreOnly.no_of_questions)
        assertNull(scoreOnly.questions)
    }

    // --- what the server confirmed

    @Test fun `accepted parts are confirmed, others are sent again`() {
        assertEquals(listOf("streak", "free_mode"), ProgressAck.confirmed(listOf("streak", "free_mode"), listOf("streak", "free_mode")))
        assertEquals(listOf("games"), ProgressAck.confirmed(listOf("streak", "games"), listOf("games")))
    }

    @Test fun `an older server confirms only the parts it always saved`() =
        assertEquals(listOf("streak"), ProgressAck.confirmed(listOf("streak", "free_mode", "worksheets"), null))

    @Test fun `the server's reply is read`() {
        val reply = ProgressAck.parse(JsonParser.parseString("""{"saved":true,"accepted":["usage"],"rounds_done":["ID-1"]}""").asJsonObject)
        assertEquals(listOf("usage"), reply.accepted)
        assertEquals(listOf("ID-1"), reply.roundsDone)
        val old = ProgressAck.parse(JsonParser.parseString("""{"saved":true}""").asJsonObject)
        assertNull(old.accepted)
        assertTrue(old.roundsDone.isEmpty())
        assertNull(ProgressAck.parse(null).accepted)
    }

    @Test fun `after an older server's reply, the new parts wait 6 hours`() {
        assertFalse(ProgressAck.newPartsPaused(null, t0))
        assertTrue(ProgressAck.newPartsPaused(t0 - 60_000, t0))
        assertFalse(ProgressAck.newPartsPaused(t0 - 6 * 60 * 60 * 1000L, t0))
        // a clock moved back: the wait ends, it is never longer than 6 hours
        assertFalse(ProgressAck.newPartsPaused(t0 + 3_600_000, t0))
    }

    // --- lesson parts and worksheet counts

    @Test fun `nothing done gives no parts`() = assertTrue(LessonParts.read { 0 }.isEmpty())

    @Test fun `lesson parts and chapter 5 read`() {
        val saved = mapOf("l1_learn_done_2" to 1, "l1_practice_done_2" to 1, "l2_learn_done_7" to 1, "l2_read_5" to 1)
        val parts = LessonParts.read { saved[it] ?: 0 }
        assertEquals(mapOf("2" to mapOf("learn" to 1, "practice" to 1)), parts["level1"])
        assertEquals(mapOf("5" to mapOf("read" to 1), "7" to mapOf("learn" to 1)), parts["level2"])
        assertEquals("l1_learn_done_2", LessonParts.learnKey(1, 2))
        assertEquals("l2_practice_done_3", LessonParts.practiceKey(2, 3))
    }

    @Test fun `worksheet counts`() {
        assertTrue(WorksheetCounts.read("").isEmpty())
        val counts = WorksheetCounts.read("""{"addSub":{"n":3,"d":"2026-12-04"},"divide":{"n":0},"bad":"x"}""")
        assertEquals(mapOf("addSub" to mapOf("n" to 3, "d" to "2026-12-04")), counts)
    }

    // --- minutes per day (Free Mode): same rules as the time in the app

    @Test fun `a stretch is added to its day and old days are dropped`() {
        val days = MinuteLog.adding(90, "2026-12-05", "2026-11-06", mapOf("2026-11-01" to 600L, "2026-12-04" to 50L))
        assertEquals(mapOf("2026-12-04" to 50L, "2026-12-05" to 90L), days)
        assertEquals(mapOf("2026-12-05" to 10_800L), MinuteLog.adding(5 * 60 * 60, "2026-12-05", "2026-11-06", emptyMap()))
        assertEquals(days, MinuteLog.adding(0, "2026-12-05", "2026-11-06", days))
    }

    @Test fun `minutes are rounded and short or old days left out`() = assertEquals(
        mapOf("2026-12-04" to 1, "2026-12-05" to 2),
        MinuteLog.minutes(mapOf("2026-12-03" to 20L, "2026-12-04" to 50L, "2026-12-05" to 90L, "2026-11-01" to 600L), "2026-11-22"),
    )

    // --- minutes: at most every 3 hours, on a new day, for a new student, or at once when the parent report opens

    private val mStamp = "s1|$t0|2026-12-05"

    @Test fun `minutes - 1 h after a send, not due`() = assertFalse(MinuteRule.due(mStamp, "s1", t0 + 3_600_000, "2026-12-05", false))
    @Test fun `minutes - forced by the report`() = assertTrue(MinuteRule.due(mStamp, "s1", t0 + 3_600_000, "2026-12-05", true))
    @Test fun `minutes - another student`() = assertTrue(MinuteRule.due(mStamp, "s2", t0 + 3_600_000, "2026-12-05", false))
    @Test fun `minutes - a new day`() = assertTrue(MinuteRule.due(mStamp, "s1", t0 + 3_600_000, "2026-12-06", false))
    @Test fun `minutes - 3 h after a send`() = assertTrue(MinuteRule.due(mStamp, "s1", t0 + 3 * 3_600_000, "2026-12-05", false))
    @Test fun `minutes - never sent`() = assertTrue(MinuteRule.due(null, "s1", t0, "2026-12-05", false))

    // --- Custom Challenge time: first number shown -> first Submit tap, whole seconds, at most an hour (a phone left open)
    @Test fun `challenge time - rounded seconds`() = assertEquals(43, ChallengeTime.seconds(t0, t0 + 42_600))
    @Test fun `challenge time - never below zero`() = assertEquals(0, ChallengeTime.seconds(t0, t0 - 5_000))
    @Test fun `challenge time - at most an hour`() = assertEquals(3_600, ChallengeTime.seconds(t0, t0 + 5 * 3_600_000L))
}
