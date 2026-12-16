package com.jigar.me

import com.jigar.me.ui.view.ab.ParentGateSum
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The grown-up question (owner 2026-12-16: easier, the old 12-29 x 6-9 sums were long): one digit times one digit, 3 to 9,
 * so a small child cannot just count, and a parent answers at a glance. Same as iOS ParentGateSum.
 */
class ParentGateSumTest {
    @Test fun everySumIsOneDigitTimesOneDigit() {
        repeat(500) {
            val (a, b) = ParentGateSum.next()
            assertTrue("$a x $b", a in 3..9 && b in 3..9)
        }
    }

    @Test fun theAnswersHoldTheRightOneOnceAndNoNegative() {
        repeat(500) {
            val (a, b) = ParentGateSum.next()
            val options = ParentGateSum.options(a * b)
            assertTrue(options.size == 4 && options.count { it == a * b } == 1 && options.all { it > 0 } && options.toSet().size == 4)
        }
    }

    /** Every sum the gate can ask (3..9 x 3..9), many times each: the right answer is always on one of the 4 buttons, once. */
    @Test fun everyPossibleSumAlwaysShowsItsRightAnswerOnce() {
        for (a in 3..9) for (b in 3..9) repeat(300) {
            val options = ParentGateSum.options(a * b, 4)
            assertTrue("$a x $b -> $options", options.size == 4 && options.count { it == a * b } == 1 && options.toSet().size == 4 && options.all { it > 0 })
        }
    }
}
