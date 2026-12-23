package com.jigar.me

import com.jigar.me.utils.subscriber.PlanKind
import com.jigar.me.utils.subscriber.PremiumStatus
import com.jigar.me.utils.subscriber.SubscriberCare
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Date

/** The subscriber screens' rules (2026-12-23): My Premium status, the "Premium ends" chip, the "free version" message. Same as iOS SubscriberCareCheck. */
class SubscriberCareTest {
    private val later = Date(1_800_000_000_000L + 30L * 86_400_000L)

    @Test fun planKinds() {
        assertEquals(PlanKind.YEARLY, SubscriberCare.planKind("com.abacus.puzzle.1year:1year-offer"))
        assertEquals(PlanKind.YEARLY, SubscriberCare.planKind("com.vedaavi.learning.premium.1year"))
        assertEquals(PlanKind.MONTHLY, SubscriberCare.planKind("com.abacus.puzzle.1month:1-month"))
        assertEquals(PlanKind.WEEKLY, SubscriberCare.planKind("com.abacus.puzzle.week:weekly"))
        assertEquals(PlanKind.THREE_MONTH, SubscriberCare.planKind("com.abacus.puzzle.3month.level1:p3m"))
        assertEquals(PlanKind.SIX_MONTH, SubscriberCare.planKind("com.abacus.puzzle.6month.level3.level4:level3-level4"))
        assertEquals(PlanKind.LIFETIME, SubscriberCare.planKind("com.abacus.all.offer"))
        assertEquals(PlanKind.OTHER, SubscriberCare.planKind(null))
    }

    @Test fun status() {
        assertEquals(PremiumStatus.Renews(PlanKind.YEARLY, later),
            SubscriberCare.status(storeActive = true, productId = "com.abacus.puzzle.1year:1year", willRenew = true, expiration = later, ownsLifetime = false, premium = true))
        assertEquals(PremiumStatus.Ends(PlanKind.MONTHLY, later),
            SubscriberCare.status(storeActive = true, productId = "com.abacus.puzzle.1month:1-month", willRenew = false, expiration = later, ownsLifetime = false, premium = true))
        assertEquals(PremiumStatus.Lifetime,
            SubscriberCare.status(storeActive = true, productId = "com.abacus.all", willRenew = false, expiration = null, ownsLifetime = true, premium = true))
        assertEquals(PremiumStatus.Lifetime,
            SubscriberCare.status(storeActive = false, productId = null, willRenew = false, expiration = null, ownsLifetime = true, premium = true))
        assertEquals(PremiumStatus.Active,
            SubscriberCare.status(storeActive = false, productId = null, willRenew = false, expiration = null, ownsLifetime = false, premium = true))
        assertEquals(PremiumStatus.Active,
            SubscriberCare.status(storeActive = true, productId = "com.abacus.puzzle.1year:1year", willRenew = true, expiration = null, ownsLifetime = false, premium = true))
        assertEquals(PremiumStatus.None,
            SubscriberCare.status(storeActive = false, productId = null, willRenew = false, expiration = null, ownsLifetime = false, premium = false))
    }

    @Test fun endsChip() {
        val ending = PremiumStatus.Ends(PlanKind.YEARLY, later)
        assertEquals(true, SubscriberCare.endsChipDue(ending, today = "2027-01-10", hiddenUntil = ""))
        assertEquals(false, SubscriberCare.endsChipDue(ending, today = "2027-01-10", hiddenUntil = "2027-01-12"))
        assertEquals(true, SubscriberCare.endsChipDue(ending, today = "2027-01-12", hiddenUntil = "2027-01-12"))
        assertEquals(false, SubscriberCare.endsChipDue(PremiumStatus.Renews(PlanKind.YEARLY, later), today = "2027-01-10", hiddenUntil = ""))
        assertEquals(false, SubscriberCare.endsChipDue(PremiumStatus.Lifetime, today = "2027-01-10", hiddenUntil = ""))
        assertEquals("2027-01-13", SubscriberCare.hideUntil(today = "2027-01-10"))
        assertEquals("2028-01-02", SubscriberCare.hideUntil(today = "2027-12-30"))
    }

    @Test fun freeVersionMessage() {
        assertEquals(true, SubscriberCare.freeVersionDue(seenPremiumUser = "rc1", currentUser = "rc1", premiumNow = false))
        assertEquals(false, SubscriberCare.freeVersionDue(seenPremiumUser = "rc1", currentUser = "rc1", premiumNow = true))
        assertEquals(false, SubscriberCare.freeVersionDue(seenPremiumUser = "rc1", currentUser = "rc2", premiumNow = false))
        assertEquals(false, SubscriberCare.freeVersionDue(seenPremiumUser = "", currentUser = "rc1", premiumNow = false))
    }
}
