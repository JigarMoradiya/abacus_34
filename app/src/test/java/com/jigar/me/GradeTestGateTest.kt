package com.jigar.me

import com.jigar.me.utils.FreemiumManager
import com.jigar.me.utils.FreemiumManager.GateResult
import org.junit.Assert.assertEquals
import org.junit.Test

/** Grade Test Premium rule (owner 2026-12-09): Grades 1 and 2 free forever, also after the free week; Grade 3 and up Premium. */
class GradeTestGateTest {
    @Test fun `grades 1 and 2 open without Premium`() {
        for (g in 1..2) assertEquals("grade $g", GateResult.ALLOW, FreemiumManager.gradeTestGate(g, isSubscribed = false))
    }

    @Test fun `grades 3 to 10 show the paywall without Premium`() {
        for (g in 3..10) assertEquals("grade $g", GateResult.REQUIRE_PAYWALL, FreemiumManager.gradeTestGate(g, isSubscribed = false))
    }

    @Test fun `every grade opens with Premium`() {
        for (g in 1..10) assertEquals("grade $g", GateResult.ALLOW, FreemiumManager.gradeTestGate(g, isSubscribed = true))
    }
}
