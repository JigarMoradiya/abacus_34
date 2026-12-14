package com.jigar.me

import com.jigar.me.ui.view.home.screens.grade_test.GradeTestContent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Listen part: the app waits for the voice to finish a number (or this long, if the voice never says it is done). With a
 * slow voice speed in Settings the fixed wait was too short and the next number cut the current one off (review
 * 2026-12-14), so the wait grows with a slower voice.
 */
class GTSpeechWaitTest {
    @Test fun normalSpeedKeepsTheOldWait() = assertEquals(1500L + 10 * 120L, GradeTestContent.speechWaitMs(10, 1f))

    @Test fun halfSpeedWaitsTwiceAsLong() = assertEquals(2 * (1500L + 10 * 120L), GradeTestContent.speechWaitMs(10, 0.5f))

    @Test fun theSlowestSpeedStillHasAnEnd() {
        val ms = GradeTestContent.speechWaitMs(40, 0f)
        assertTrue(ms in 1500L..30_000L)
    }

    @Test fun aFastVoiceNeverWaitsLessThanASecondAndAHalf() = assertTrue(GradeTestContent.speechWaitMs(1, 4f) >= 1500L)
}
