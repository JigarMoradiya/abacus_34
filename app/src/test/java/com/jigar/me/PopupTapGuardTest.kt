package com.jigar.me

import com.jigar.me.ui.view.home.common_ui.dialogs.PopupTapGuard
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A popup ignores taps for a moment after it appears: the second tap of a double tap (on the last answer) landed on
 * "close" of the "result not saved" popup that the first tap opened, and the result was lost.
 */
class PopupTapGuardTest {
    @Test fun aTapAtOnceIsIgnored() = assertFalse(PopupTapGuard.allows(shownAtMs = 10_000, nowMs = 10_000))
    @Test fun theSecondTapOfADoubleTapIsIgnored() = assertFalse(PopupTapGuard.allows(shownAtMs = 10_000, nowMs = 10_350))
    @Test fun justBeforeTheQuietTimeIsIgnored() = assertFalse(PopupTapGuard.allows(shownAtMs = 10_000, nowMs = 10_599))
    @Test fun afterTheQuietTimeATapWorks() = assertTrue(PopupTapGuard.allows(shownAtMs = 10_000, nowMs = 10_600))
    @Test fun aReadAndTapWorks() = assertTrue(PopupTapGuard.allows(shownAtMs = 10_000, nowMs = 13_000))
}
