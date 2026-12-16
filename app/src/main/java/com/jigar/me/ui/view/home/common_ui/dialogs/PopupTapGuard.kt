package com.jigar.me.ui.view.home.common_ui.dialogs

/**
 * A popup ignores taps for a moment after it appears. The second tap of a double tap lands on the popup the first tap
 * opened: on the last answer with no internet, it pressed "close" of the "result not saved" popup and the result was
 * lost (found 2026-12-08). A child or parent who reads the popup taps much later. Same rule as iOS PopupTapGuard.
 */
object PopupTapGuard {
    const val QUIET_MS = 600L

    fun allows(shownAtMs: Long, nowMs: Long): Boolean = nowMs - shownAtMs >= QUIET_MS
}

/**
 * A one-time question ("How did you find this app?"): only the first tap after the quiet time counts. A stray tap as it
 * appears is ignored, and so is a second quick tap (another chip, or Skip), so the one answer is never lost or replaced.
 * iOS mirror: PopupOnce.
 */
class PopupOnce(private val shownAtMs: Long) {
    private var taken = false

    fun take(nowMs: Long): Boolean {
        if (taken || !PopupTapGuard.allows(shownAtMs, nowMs)) return false
        taken = true
        return true
    }
}
