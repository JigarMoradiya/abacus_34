package com.jigar.me

import com.jigar.me.utils.install.InstallTag
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The Play Store's install referrer: the tag of the link the parent came from (an ad, the website, a shared link), or
 * Play's own "organic" tag for a store search. Same rules as the server (backend src/helper/install-source.js).
 */
class InstallTagTest {
    @Test fun `an ad link is an ad with its source and campaign`() {
        val tag = InstallTag.parse("utm_source=facebook&utm_medium=paid&utm_campaign=ad1")
        assertEquals("facebook", tag.source)
        assertEquals("ad1", tag.campaign)
        assertTrue(tag.isAd)
    }

    @Test fun `a Play Store search is not an ad`() {
        val tag = InstallTag.parse("utm_source=google-play&utm_medium=organic")
        assertEquals("google-play", tag.source)
        assertFalse(tag.isAd)
    }

    @Test fun `a Google Ads click has only gclid`() {
        val tag = InstallTag.parse("gclid=Cj0KCQ&utm_campaign=app1")
        assertEquals("google-ads", tag.source)
        assertEquals("app1", tag.campaign)
        assertTrue(tag.isAd)
    }

    @Test fun `a referrer still encoded once is read`() {
        val tag = InstallTag.parse("utm_source%3Dinstagram%26utm_campaign%3Dreel1")
        assertEquals("instagram", tag.source)
        assertEquals("reel1", tag.campaign)
        assertTrue(tag.isAd)
    }

    @Test fun `an organic medium with any source is not an ad`() =
        assertFalse(InstallTag.parse("utm_source=website&utm_medium=organic").isAd)

    @Test fun `not set is not an ad`() =
        assertFalse(InstallTag.parse("utm_source=(not%20set)&utm_medium=(not%20set)").isAd)

    @Test fun `no referrer is nothing`() {
        for (raw in listOf(null, "", "   ", "abc")) {
            val tag = InstallTag.parse(raw)
            assertNull(tag.source)
            assertNull(tag.campaign)
            assertFalse(tag.isAd)
        }
    }

    @Test fun `the question is asked only on a new install without an ad tag`() {
        assertTrue(InstallTag.asksFoundVia(freshInstall = true, tag = InstallTag.parse("utm_source=google-play&utm_medium=organic")))
        assertTrue(InstallTag.asksFoundVia(freshInstall = true, tag = InstallTag.parse(null)))
        assertFalse(InstallTag.asksFoundVia(freshInstall = true, tag = InstallTag.parse("utm_source=facebook&utm_campaign=ad1")))
        assertFalse(InstallTag.asksFoundVia(freshInstall = false, tag = InstallTag.parse(null)))
    }

    @Test fun `no tag asks on the first open, Play search waits for the second`() {
        assertTrue(InstallTag.asksFoundViaAtOpen(1, InstallTag.parse(null)))
        assertTrue(InstallTag.asksFoundViaAtOpen(1, InstallTag.parse("")))
        assertTrue(InstallTag.asksFoundViaAtOpen(1, InstallTag.parse("utm_source=(not%20set)&utm_medium=(not%20set)")))
        assertFalse(InstallTag.asksFoundViaAtOpen(1, InstallTag.parse("utm_source=google-play&utm_medium=organic")))
        assertTrue(InstallTag.asksFoundViaAtOpen(2, InstallTag.parse("utm_source=google-play&utm_medium=organic")))
        assertFalse(InstallTag.asksFoundViaAtOpen(0, InstallTag.parse(null)))
    }

    @Test fun `the install time is sent as UTC`() =
        assertEquals("2026-12-15T04:30:00Z", InstallTag.isoUtc(1797309000000L))

    @Test fun `the share link carries its own tag`() =
        assertEquals(
            "https://play.google.com/store/apps/details?id=com.abacus.puzzle&referrer=utm_source%3Dshare_app%26utm_medium%3Dandroid",
            InstallTag.shareLink("com.abacus.puzzle"),
        )
}
