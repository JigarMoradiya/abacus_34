package com.jigar.me

import com.jigar.me.utils.install.InstallSync
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/** When the install report is sent again (2026-12-22): guests' push token, paid status, and once a day for "last opened". */
class InstallSyncTest {
    private fun key(
        day: String = "2026-12-22", token: String? = "tok", premium: Boolean = false, loggedIn: Boolean = false,
        version: String? = "16.0.11", language: String? = "en",
    ) = InstallSync.key(
        day = day, loggedIn = loggedIn, studentId = "", referrer = "utm_source=x", foundVia = null, rcUserId = "rc1",
        appVersion = version, country = "IN", language = language, fcmToken = token, premium = premium,
    )

    @Test fun sameDetailsSameDay_noNewSend() = assertEquals(key(), key())
    @Test fun newDay_sendsAgain() = assertNotEquals(key(), key(day = "2026-12-23"))
    @Test fun newPushToken_sendsAgain() = assertNotEquals(key(), key(token = "tok2"))
    @Test fun firstToken_sendsAgain() = assertNotEquals(key(token = null), key())
    @Test fun premiumFlips_sendsAgain() = assertNotEquals(key(), key(premium = true))
    @Test fun login_sendsAgain() = assertNotEquals(key(), key(loggedIn = true))
    @Test fun update_sendsAgain() = assertNotEquals(key(), key(version = "16.0.12"))
    @Test fun languageChange_sendsAgain() = assertNotEquals(key(), key(language = "fr"))
}
