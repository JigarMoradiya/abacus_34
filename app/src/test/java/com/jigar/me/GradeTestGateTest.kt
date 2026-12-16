package com.jigar.me

import com.jigar.me.utils.FreemiumManager
import com.jigar.me.utils.FreemiumManager.GateResult
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Grade Test Premium rule (owner 2026-12-09): Grades 1 and 2 free forever, also after the free week; Grade 3 and up Premium.
 * Owner 2026-12-16: a guest is asked to log in first (no grown-up question before it), then the paywall if the account
 * has no Premium. Same as iOS FreemiumManager.gradeTestGate.
 */
class GradeTestGateTest {
    @Test fun `grades 1 and 2 open without Premium, guests too`() {
        for (g in 1..2) for (login in listOf(true, false))
            assertEquals("grade $g", GateResult.ALLOW, FreemiumManager.gradeTestGate(g, isSubscribed = false, isLoggedIn = login))
    }

    @Test fun `grades 3 to 10 ask a guest to log in first`() {
        for (g in 3..10) assertEquals("grade $g", GateResult.REQUIRE_LOGIN_THEN_PAYWALL,
            FreemiumManager.gradeTestGate(g, isSubscribed = false, isLoggedIn = false))
    }

    @Test fun `grades 3 to 10 show the paywall to a logged-in child without Premium`() {
        for (g in 3..10) assertEquals("grade $g", GateResult.REQUIRE_PAYWALL,
            FreemiumManager.gradeTestGate(g, isSubscribed = false, isLoggedIn = true))
    }

    @Test fun `every grade opens with Premium`() {
        for (g in 1..10) assertEquals("grade $g", GateResult.ALLOW, FreemiumManager.gradeTestGate(g, isSubscribed = true, isLoggedIn = true))
    }
}
