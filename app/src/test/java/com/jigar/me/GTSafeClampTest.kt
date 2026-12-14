package com.jigar.me

import com.jigar.me.ui.view.home.screens.grade_test.gtSafeClamp
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Layout limits that never throw. In a small window (split screen, pop-up view) the screen's upper limit for the question
 * card fell below its lower limit and coerceIn crashed the test screen (review 2026-12-14). Then the upper limit wins.
 */
class GTSafeClampTest {
    @Test fun inRangeStays() = assertEquals(200f, gtSafeClamp(200f, 160f, 300f), 0f)
    @Test fun belowGoesUp() = assertEquals(160f, gtSafeClamp(100f, 160f, 300f), 0f)
    @Test fun aboveGoesDown() = assertEquals(300f, gtSafeClamp(400f, 160f, 300f), 0f)
    @Test fun upperLimitBelowLowerLimitDoesNotCrash() = assertEquals(120f, gtSafeClamp(200f, 160f, 120f), 0f)
}
