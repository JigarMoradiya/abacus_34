package com.jigar.me

import com.jigar.me.ui.view.home.common_ui.dialogs.PopupOnce
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** A one-time question ("How did you find this app?"): only the first tap after the quiet time counts. iOS: PopupTapGuardCheck. */
class PopupOnceTest {
    @Test fun aStrayTapAsItAppearsIsIgnored() = assertFalse(PopupOnce(shownAtMs = 10_000).take(nowMs = 10_300))
    @Test fun theFirstRealTapCountsAndNoOtherAfterIt() {
        val once = PopupOnce(shownAtMs = 10_000)
        assertFalse(once.take(nowMs = 10_300))
        assertTrue(once.take(nowMs = 11_000))
        assertFalse("a second quick tap (another chip, or Skip)", once.take(nowMs = 11_100))
        assertFalse("any later tap", once.take(nowMs = 15_000))
    }
}
