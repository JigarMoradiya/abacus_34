package com.jigar.me

import com.jigar.me.utils.VersionUpdation
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The 136 -> 137 step clears the settings of a phone that comes from the very old app. A phone that only lost the saved
 * version number (16.0.8: a log out dropped it, and the child logged in again before the app was closed) is a new install
 * (its new database is there, the old one is gone) and must keep its login and data.
 */
class VersionUpdationTest {
    @Test fun veryOldAppWithItsOldDatabaseIsCleared() =
        assertTrue(VersionUpdation.clearsSettings("136_137", oldDbExists = true, newDbExists = false))
    @Test fun oldDatabaseStillThereIsCleared() =
        assertTrue(VersionUpdation.clearsSettings("136_137", oldDbExists = true, newDbExists = true))
    @Test fun noDatabaseAtAllKeepsTodaysBehaviour() =
        assertTrue(VersionUpdation.clearsSettings("136_137", oldDbExists = false, newDbExists = false))
    @Test fun newPhoneThatLostTheVersionNumberKeepsEverything() =
        assertFalse(VersionUpdation.clearsSettings("136_137", oldDbExists = false, newDbExists = true))
    @Test fun otherStepsClearNothing() =
        assertFalse(VersionUpdation.clearsSettings("185_186", oldDbExists = true, newDbExists = false))
}
