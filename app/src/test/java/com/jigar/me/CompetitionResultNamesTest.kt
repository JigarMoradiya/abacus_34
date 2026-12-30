package com.jigar.me

import com.google.gson.Gson
import com.jigar.me.ui.view.home.screens.competition.CPResult
import com.jigar.me.ui.view.home.screens.competition.CompetitionRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The result names (owner 2026-12-30): every child gets one by share right; rank and podium only at 75%+. */
class CompetitionResultNamesTest {
    @Test fun everyNameHasItsOwnText() {
        val names = listOf("champion", "runner_up_1", "runner_up_2", "perfect", "superstar", "outstanding", "excellent", "very_good", "good_effort")
        val texts = names.map { CompetitionRules.award(it) }
        assertEquals(names.size, texts.toSet().size)
        assertNotEquals(R.string.competition_award_participation, CompetitionRules.award("good_effort"))
        assertEquals(R.string.competition_award_perfect, CompetitionRules.award("perfect"))
    }

    @Test fun podiumOnlyForTheTopThree() {
        assertTrue(CompetitionRules.isPodium("champion"))
        assertTrue(CompetitionRules.isPodium("runner_up_2"))
        assertFalse(CompetitionRules.isPodium("superstar"))
        assertFalse(CompetitionRules.isPodium(null))
    }

    @Test fun serverReplyWithGradeDecodes() {
        val r = Gson().fromJson("""{"right":36,"total":40,"rank":1,"award":"champion","grade":"outstanding","group_size":3}""", CPResult::class.java)
        assertEquals("outstanding", r.grade)
        // under 75%: no rank from the server
        val low = Gson().fromJson("""{"right":18,"total":40,"rank":null,"award":"good_effort","grade":"good_effort"}""", CPResult::class.java)
        assertNull(low.rank)
    }
}
