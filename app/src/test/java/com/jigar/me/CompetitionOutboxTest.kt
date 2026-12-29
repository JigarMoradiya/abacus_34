package com.jigar.me

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.jigar.me.ui.view.home.screens.competition.CPPending
import com.jigar.me.ui.view.home.screens.competition.CompetitionOutbox
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Owner 2026-12-28: "we don't want to lose data any time" — which parts go, and which errors keep the answers. */
class CompetitionOutboxTest {
    private val now = 1_000_000L

    @Test fun aRunningPartIsNeverSentEarly() {
        assertFalse(CPPending("e", 1, 10, endsAtDeviceMs = now + 60_000).ready(now))
    }

    @Test fun aFinishedPartGoesAtOnce() {
        assertTrue(CPPending("e", 1, 10, endsAtDeviceMs = now + 60_000, finished = true).ready(now))
    }

    @Test fun aPartLeftRunningGoesWhenItsClockEnds() {
        // the app was closed during the part: its answers go as soon as the time is up
        assertTrue(CPPending("e", 1, 10, endsAtDeviceMs = now - 1).ready(now))
    }

    @Test fun onlySentOrImpossibleDropsTheAnswers() {
        listOf("network", "other", "\"used_ms\" is not allowed", "login_needed", "contest_over", "paper_closed").forEach {
            assertTrue("$it keeps the answers", CompetitionOutbox.keeps(it))
        }
        listOf("not_joined", "event_not_found", "part_not_started", "part_order").forEach {
            assertFalse("$it can never be sent", CompetitionOutbox.keeps(it))
        }
        assertTrue(CompetitionOutbox.retryable("network"))
        assertFalse(CompetitionOutbox.retryable("other"))
    }

    @Test fun aRecordSurvivesTheRoundTripThroughThePreferences() {
        // the outbox is stored as JSON in the preferences: every field must come back (an old record without "leave" too)
        val gson = Gson()
        val list = listOf(CPPending("e", 2, 10, 123L, usedMs = 95_000, finished = true, childName = "Aarav", leave = true))
        val type = object : TypeToken<List<CPPending>>() {}.type
        assertEquals(list, gson.fromJson<List<CPPending>>(gson.toJson(list), type))
        val old = gson.fromJson<List<CPPending>>("""[{"eventId":"e","part":1,"count":10,"endsAtDeviceMs":5}]""", type)
        assertFalse(old[0].leave)
        assertFalse(old[0].finished)
    }
}
