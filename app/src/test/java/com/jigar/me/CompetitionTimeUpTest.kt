package com.jigar.me

import com.jigar.me.ui.view.home.screens.competition.CompetitionRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The answer showing now, kept by ✓ and ALSO when the clock runs out before ✓ (owner 2026-12-30: a typed answer counts). */
class CompetitionTimeUpTest {
    @Test fun typedOnKeypad_counts() = assertEquals("15", CompetitionRules.shownAnswer(onAbacus = false, abacusValue = "0", typed = "15"))
    @Test fun nothingTyped_isNoAnswer() = assertNull(CompetitionRules.shownAnswer(onAbacus = false, abacusValue = "0", typed = ""))
    @Test fun beadsSet_counts() = assertEquals("130", CompetitionRules.shownAnswer(onAbacus = true, abacusValue = "130", typed = ""))
    @Test fun emptyAbacus_isNoAnswer() = assertNull(CompetitionRules.shownAnswer(onAbacus = true, abacusValue = "0", typed = ""))
    @Test fun abacusIgnoresTyped() = assertNull(CompetitionRules.shownAnswer(onAbacus = true, abacusValue = "", typed = "9"))
}
