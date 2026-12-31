package com.jigar.me

import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.jigar.me.ui.view.home.screens.competition.CPAgeGroup
import com.jigar.me.ui.view.home.screens.competition.CPEventList
import com.jigar.me.ui.view.home.screens.competition.CPJoinResult
import com.jigar.me.ui.view.home.screens.competition.CPPart
import com.jigar.me.ui.view.home.screens.competition.CPResult
import com.jigar.me.ui.view.home.screens.competition.CompetitionRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The championship rules and the server's replies (2026-12-28). The JSON files are REAL replies, made by the backend's own
 * competition code on a throwaway database (same files as iOS Scripts/CompetitionCheck/fixtures).
 */
class CompetitionRulesTest {
    private val gson = Gson()
    private fun text(name: String) = javaClass.classLoader!!.getResource("competition/$name")!!.readText()
    private fun <T> data(name: String, type: Class<T>): T =
        gson.fromJson(JsonParser.parseString(text(name)).asJsonObject.getAsJsonObject("data") as JsonObject, type)

    private val groups = listOf(CPAgeGroup("4-6", 4, 6, "A"), CPAgeGroup("7-8", 7, 8, "A"), CPAgeGroup("9-10", 9, 10, "B"), CPAgeGroup("11-14", 11, 14, "C"))
    private val all = listOf("A", "B", "C", "D", "E")

    @Test fun ageRules() {
        assertEquals("A", CompetitionRules.lowestPaper(5, groups))
        assertEquals("B", CompetitionRules.lowestPaper(9, groups))
        assertEquals("C", CompetitionRules.lowestPaper(12, groups))
        assertNull(CompetitionRules.lowestPaper(15, groups))
        assertFalse("9 cannot take Starter", CompetitionRules.allowed(9, "A", groups, all))
        assertTrue("5 may take Master", CompetitionRules.allowed(5, "E", groups, all))
        assertFalse("paper not in the event", CompetitionRules.allowed(12, "D", groups, listOf("A", "B", "C")))
        assertEquals(R.string.competition_cat_explorer, CompetitionRules.categoryName("B"))
        assertEquals(R.string.competition_award_participation, CompetitionRules.award(null))
        assertEquals(5, CompetitionRules.partsCount("E"))
        assertEquals(3, CompetitionRules.partsCount("A"))
        assertEquals("9–10", CompetitionRules.ageGroupNumbers("9-10"))
    }

    @Test fun clockFollowsTheServer() {
        val server = 1_000_000_000L
        val ends = server + 180_000
        val received = 5_000L   // the phone's own clock is far off
        assertEquals(180, CompetitionRules.secondsLeft(ends, server, received, received))
        assertEquals(80, CompetitionRules.secondsLeft(ends, server, received, received + 100_000))
        assertEquals(0, CompetitionRules.secondsLeft(ends, server, received, received + 500_000))
        assertEquals(1_797_071_400_000L, CompetitionRules.isoMs("2026-12-12T10:30:00.000Z"))
        assertEquals(1_797_071_400_000L, CompetitionRules.isoMs("2026-12-12T10:30:00Z"))
        assertEquals(0L, CompetitionRules.isoMs("nope"))
    }

    @Test fun serverRepliesParse() {
        val guest = data("guest.json", CPEventList::class.java)
        assertEquals(1, guest.events.size)
        assertEquals("register", guest.events[0].stage)
        assertNull(guest.events[0].myEntry)
        assertEquals(4, guest.events[0].ageGroups.size)

        val joined = data("join.json", CPJoinResult::class.java)
        assertEquals("E", joined.event.myEntry?.paper)
        assertEquals("9-10", joined.event.myEntry?.ageGroup)

        val parts = JsonParser.parseString(text("parts.json")).asJsonArray.map { gson.fromJson(it.asJsonObject.getAsJsonObject("data"), CPPart::class.java) }
        assertEquals(listOf("visual", "mental", "muldiv", "flash", "listen"), parts.map { it.kind })
        assertTrue(parts.all { it.questions.size == 10 && it.seconds == 180 })
        assertTrue("Q1 plain", parts.all { !it.questions[0].isMixed })
        assertEquals(3, parts[0].questions.count { it.isMixed })
        assertEquals(0, parts[4].questions.count { it.isMixed })
        val missing = parts.flatMap { it.questions }.filter { it.hide != null }
        assertTrue(missing.isNotEmpty())
        assertTrue("a missing number is null, the result given", missing.all { it.numbers[it.hide!!] == null && it.result != null })
        assertTrue("no answer for a plain question", parts.flatMap { it.questions }.all { it.hide != null || it.result == null })
        assertEquals(180_000L, CompetitionRules.isoMs(parts[0].endsAt) - CompetitionRules.isoMs(parts[0].startedAt))
        assertTrue(CompetitionRules.columns(parts[0].questions) >= 4)
        assertTrue(CompetitionRules.maxTyped(parts[2].questions) >= 7)
        // a beads row comes as a number (Gson: Double) or "result"
        parts.flatMap { it.questions }.filter { it.beads != null }.forEach { assertNotNull(it.beadsRow) }

        val list = data("list.json", CPEventList::class.java)
        assertEquals("results", list.events[0].stage)
        assertEquals(5, list.events[0].myEntry?.partsDone)
        assertNotNull(list.events[0].myEntry?.award)

        val result = data("result.json", CPResult::class.java)
        assertEquals("Aarav", result.childName)
        assertEquals(50, result.total)
        assertEquals(5, result.parts.size)
    }

    // owner 2026-12-29: "keypad only in mental": a Mental part never shows the abacus, whatever the event's answer mode
    @Test fun mentalPartsUseTheKeypad() {
        assertEquals("keypad", CompetitionRules.answerMode("both", "mental"))
        assertEquals("keypad", CompetitionRules.answerMode("abacus", "mental"))
        assertEquals("keypad", CompetitionRules.answerMode("keypad", "mental"))
        assertEquals("both", CompetitionRules.answerMode("both", "visual"))
        assertEquals("abacus", CompetitionRules.answerMode("abacus", "flash"))
        assertEquals("both", CompetitionRules.answerMode("both", null))
    }

    // owner 2026-12-31: each question has its own answer style and layout (the admin's choice, else Auto): the question wins
    @Test fun questionStyleWins() {
        assertEquals("abacus", CompetitionRules.answerMode("both", "visual", "abacus"))
        assertEquals("both", CompetitionRules.answerMode("keypad", "mental", "both"))
        assertEquals("keypad", CompetitionRules.answerMode("both", "visual", "keypad"))
        // an old server (no style per question) or an unknown value: the event's mode as before
        assertEquals("keypad", CompetitionRules.answerMode("both", "mental", null))
        assertEquals("both", CompetitionRules.answerMode("both", "visual", "sideways"))
        assertTrue(CompetitionRules.horizontal("vertical", "horizontal"))
        assertFalse(CompetitionRules.horizontal("horizontal", "vertical"))
        assertTrue(CompetitionRules.horizontal("horizontal", null))
        assertFalse(CompetitionRules.horizontal("vertical", null))
        val q = Gson().fromJson(
            "{\"type\":\"sum\",\"numbers\":[3,4,1],\"answer_mode\":\"keypad\",\"layout\":\"horizontal\"}",
            com.jigar.me.ui.view.home.screens.competition.CPQuestion::class.java,
        )
        assertEquals("keypad", q.answerMode)
        assertEquals("horizontal", q.layout)
    }

    // owner 2026-12-29: the answer review on the result page
    @Test fun answerReviewParses() {
        val r = data("result_review.json", CPResult::class.java)
        assertEquals(3, r.review.size)
        val p1 = r.review[0]
        assertEquals("visual", p1.kind)
        assertTrue(p1.sent)
        assertEquals(3, p1.right)
        assertEquals(listOf(true, false, true, false, true), p1.questions.map { it.right })
        assertEquals(listOf("60", "34", "46", null, "282"), p1.questions.map { it.given })
        assertEquals(35, p1.questions[1].answer)
        // the question part reads as the player's question
        assertEquals(1, p1.questions[1].question.hide)
        assertEquals(-1, p1.questions[1].question.beadsRow)
        assertEquals(0, p1.questions[3].question.beadsRow)
        assertEquals("read", p1.questions[2].question.type)
        assertFalse(r.review[1].sent)
        assertTrue(r.review[2].late)
        assertEquals(900, r.review[2].questions[0].question.ms)
        // an older server without the review
        assertTrue(data("result.json", CPResult::class.java).review.isEmpty())
    }

    // owner 2026-12-29: My championships (the child's past championships with a result, newest first)
    @Test fun myChampionshipsParse() {
        val mine = data("mine.json", com.jigar.me.ui.view.home.screens.competition.CPMineList::class.java)
        assertEquals(2, mine.events.size)
        val first = mine.events[0]
        assertEquals("f76c73aa-2b3a-4c51-8417-8612d2cb0137", first.id)
        assertEquals("champion", first.award)
        assertEquals(1, first.rank)
        assertEquals(30, first.right)
        assertEquals(40, first.total)
        assertEquals("B", first.paper)
        assertEquals("9-10", first.ageGroup)
        assertEquals("participation", mine.events[1].award)
    }
}
