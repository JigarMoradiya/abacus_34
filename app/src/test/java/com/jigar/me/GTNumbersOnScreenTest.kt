package com.jigar.me

import com.jigar.me.ui.view.home.screens.grade_test.GTKind
import com.jigar.me.ui.view.home.screens.grade_test.gtNumbersOnScreen
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Which view the question card draws while the numbers are given. A phone with no speech engine shows the Listen
 * numbers on screen instead (review 2026-12-16: the card kept drawing the speaker, so the part could not be done).
 */
class GTNumbersOnScreenTest {
    @Test fun flashShowsItsNumbers() = assertTrue(gtNumbersOnScreen(GTKind.FLASH, presenting = true, flashText = "5"))
    @Test fun flashShowsWatchBeforeTheFirstNumber() = assertTrue(gtNumbersOnScreen(GTKind.FLASH, presenting = true, flashText = null))
    @Test fun listenWithoutVoiceShowsTheNumbers() = assertTrue(gtNumbersOnScreen(GTKind.LISTEN, presenting = true, flashText = "−3"))
    @Test fun listenBetweenTwoShownNumbersStays() = assertTrue(gtNumbersOnScreen(GTKind.LISTEN, presenting = true, flashText = ""))
    @Test fun listenWithVoiceShowsTheSpeaker() = assertFalse(gtNumbersOnScreen(GTKind.LISTEN, presenting = true, flashText = null))
    @Test fun notWhileAnswering() = assertFalse(gtNumbersOnScreen(GTKind.FLASH, presenting = false, flashText = "5"))
    @Test fun otherPartsNever() = assertFalse(gtNumbersOnScreen(GTKind.MENTAL, presenting = true, flashText = "5"))
}
