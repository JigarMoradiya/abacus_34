package com.jigar.me.utils.install

/**
 * When the install report goes to the server again: only when something in this key changed since the last send. The day
 * is in it (2026-12-22), so the server hears from every phone once a day it is used: its "last opened", for the admin's
 * push filter, guests too. The push token and paid status are in it, so guests can get notifications and be filtered by plan.
 */
object InstallSync {
    fun key(
        day: String, loggedIn: Boolean, studentId: String, referrer: String?, foundVia: String?, rcUserId: String?,
        appVersion: String?, country: String?, language: String?, fcmToken: String?, premium: Boolean,
    ): String = listOf(day, loggedIn, studentId, referrer, foundVia, rcUserId, appVersion, country, language, fcmToken, premium)
        .joinToString("|")
}
