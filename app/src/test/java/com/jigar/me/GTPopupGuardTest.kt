package com.jigar.me

import com.jigar.me.ui.view.home.screens.grade_test.GTPopupGuard
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * One action per tap on a Grade Test popup button. Share makes the picture file before the share sheet opens, and the
 * screen is frozen meanwhile. Taps made during the freeze arrive after it, so the wait for the next tap must start
 * when the action ENDS: on the Xiaomi, 3 quick taps on Share opened 3 share sheets (found 2026-12-14).
 */
class GTPopupGuardTest {
    private var now = 10_000L
    private val guard = GTPopupGuard(shownAt = 10_000L, clock = { now })

    @Test fun aQuickSecondTapIsIgnored() {
        var runs = 0
        now = 11_000; guard.run { runs++ }
        now = 11_300; guard.run { runs++ }
        assertEquals(1, runs)
    }

    @Test fun aTapLaterWorksAgain() {
        var runs = 0
        now = 11_000; guard.run { runs++ }
        now = 12_000; guard.run { runs++ }
        assertEquals(2, runs)
    }

    @Test fun tapsMadeDuringASlowActionAreIgnored() {
        var runs = 0
        now = 11_000
        guard.run { runs++; now += 1_500 }      // Share froze the screen for 1.5 s
        now += 20; guard.run { runs++ }          // a tap made during the freeze arrives right after it
        assertEquals(1, runs)
    }

    @Test fun tapsInTheFirstMomentAfterThePopupOpensAreIgnored() {
        var runs = 0
        now = 10_300; guard.run { runs++ }
        assertEquals(0, runs)
    }
}
