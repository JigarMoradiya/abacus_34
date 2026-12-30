package com.jigar.me

import com.jigar.me.ui.view.home.screens.competition.CPEvent
import com.jigar.me.ui.view.home.screens.competition.CompetitionStore
import org.junit.Assert.assertEquals
import org.junit.Test

/** Which championship Home shows when several are on show (Trial 4 test 2026-12-30: two with results showed the older one). */
class CompetitionHomeEventTest {
    private fun ev(id: String, stage: String, starts: String) = CPEvent(id = id, stage = stage, contestStartsAt = starts)

    @Test fun twoWithResults_newestFirst() {
        val list = listOf(ev("dec", "results", "2026-12-29T06:23:00.000Z"), ev("jan", "results", "2027-01-25T04:00:00.000Z"))
        assertEquals("jan", CompetitionStore.homeEvent(list)?.id)
    }

    @Test fun twoComing_soonestFirst() {
        val list = listOf(ev("mar", "register", "2027-03-20T04:00:00.000Z"), ev("feb", "register", "2027-02-20T04:00:00.000Z"))
        assertEquals("feb", CompetitionStore.homeEvent(list)?.id)
    }

    @Test fun runningBeatsResults() {
        val list = listOf(ev("old", "results", "2026-12-29T06:23:00.000Z"), ev("now", "contest", "2026-12-30T06:29:00.000Z"))
        assertEquals("now", CompetitionStore.homeEvent(list)?.id)
    }
}
