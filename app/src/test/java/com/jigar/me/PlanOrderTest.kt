package com.jigar.me

import com.jigar.me.ui.view.home.common_ui.dialogs.planDisplayOrder
import org.junit.Assert.assertEquals
import org.junit.Test

/** Owner 2026-12-30: a discounted plan on top on every subscription page, the others weekly, monthly, yearly, lifetime. */
class PlanOrderTest {
    private val week = "com.abacus.puzzle.1week"
    private val month = "com.abacus.puzzle.1month"
    private val year = "com.abacus.puzzle.1year:1year"
    private val life = "com.abacus.all"

    // the store's list comes sorted by price: lifetime last, but in any order it must come out the same
    @Test fun `no discount - weekly, monthly, yearly, lifetime`() =
        assertEquals(listOf(3, 2, 1, 0), planDisplayOrder(listOf(life, year, month, week), listOf(false, false, false, false)))

    @Test fun `the monthly first-month price puts monthly on top`() {
        val skus = listOf(month, year, life)
        assertEquals(listOf(0, 1, 2), planDisplayOrder(skus, listOf(true, false, false)))
    }

    @Test fun `a yearly offer goes above monthly`() {
        val skus = listOf(month, "com.abacus.puzzle.1year.offer", life)
        assertEquals(listOf(1, 0, 2), planDisplayOrder(skus, listOf(false, true, false)))
    }

    @Test fun `a lifetime offer goes on top`() {
        val skus = listOf(month, year, "com.abacus.all.offer")
        assertEquals(listOf(2, 0, 1), planDisplayOrder(skus, listOf(false, false, true)))
    }

    @Test fun `two discounted plans keep weekly-monthly-yearly-lifetime between them`() {
        val skus = listOf(life, year, month)
        assertEquals(listOf(2, 0, 1), planDisplayOrder(skus, listOf(true, false, true)))
    }
}
