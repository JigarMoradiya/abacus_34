package com.jigar.me

import com.jigar.me.utils.AppConstants
import org.junit.Assert.assertArrayEquals
import org.junit.Test

class ReviewDaysTest {
    // "Enjoying the app?" asks on these active days only (owner 2026-12-30: day 3 removed, nothing after day 30)
    @Test fun `the review is asked on days 4, 7, 15 and 30`() =
        assertArrayEquals(intArrayOf(4, 7, 15, 30), AppConstants.Review.milestones)
}
