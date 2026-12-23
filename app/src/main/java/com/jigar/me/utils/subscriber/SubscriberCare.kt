package com.jigar.me.utils.subscriber

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.GregorianCalendar
import java.util.Locale

enum class PlanKind { WEEKLY, MONTHLY, THREE_MONTH, SIX_MONTH, YEARLY, LIFETIME, OTHER }

/** What My Premium shows. */
sealed class PremiumStatus {
    /** a store subscription that renews on the date */
    data class Renews(val kind: PlanKind, val date: Date) : PremiumStatus()
    /** a store subscription with auto-renew off: Premium ends on the date */
    data class Ends(val kind: PlanKind, val date: Date) : PremiumStatus()
    /** a lifetime purchase (store or admin): nothing renews */
    data object Lifetime : PremiumStatus()
    /** Premium without store details (a plan from the admin panel, a grant, a missing expiry date) */
    data object Active : PremiumStatus()
    /** free */
    data object None : PremiumStatus()
}

/**
 * The rules behind the screens that help a paying parent stay (2026-12-23): what My Premium shows, when Home shows the
 * "Premium ends on X" chip (auto-renew turned off, paid days left) and when the one-time "You're on the free version" message
 * is due (a store Premium of this customer has ended). Plain values only (SubscriberCareTest). Same as iOS SubscriberCare.
 */
object SubscriberCare {
    /** The plan from a store product id ("com.abacus.puzzle.1year:1year", "com.abacus.puzzle.week:weekly", "com.abacus.all"). */
    fun planKind(productId: String?): PlanKind {
        val id = productId?.lowercase().orEmpty()
        return when {
            id.isEmpty() -> PlanKind.OTHER
            ".all" in id || "onetime" in id -> PlanKind.LIFETIME
            "1year" in id || "year" in id || "annual" in id -> PlanKind.YEARLY
            "6month" in id -> PlanKind.SIX_MONTH
            "3month" in id -> PlanKind.THREE_MONTH
            "month" in id -> PlanKind.MONTHLY
            "week" in id -> PlanKind.WEEKLY
            else -> PlanKind.OTHER
        }
    }

    /** [storeActive] / [productId] / [willRenew] / [expiration] = RevenueCat's premium entitlement; [premium] = the app's own answer. */
    fun status(storeActive: Boolean, productId: String?, willRenew: Boolean, expiration: Date?, ownsLifetime: Boolean, premium: Boolean): PremiumStatus {
        if (ownsLifetime || (storeActive && planKind(productId) == PlanKind.LIFETIME)) return PremiumStatus.Lifetime
        if (storeActive && expiration != null) {
            return if (willRenew) PremiumStatus.Renews(planKind(productId), expiration) else PremiumStatus.Ends(planKind(productId), expiration)
        }
        return if (premium) PremiumStatus.Active else PremiumStatus.None
    }

    /** The Home chip: only while Premium is ending, and not before the day "Not now" hid it until. Days are "yyyy-MM-dd". */
    fun endsChipDue(status: PremiumStatus, today: String, hiddenUntil: String): Boolean =
        status is PremiumStatus.Ends && (hiddenUntil.isEmpty() || today >= hiddenUntil)

    /** "Not now" on the chip: hidden for 3 days. */
    fun hideUntil(today: String): String {
        val date = runCatching { dayFormat().parse(today) }.getOrNull() ?: return ""
        val calendar = GregorianCalendar().apply { time = date; add(Calendar.DAY_OF_MONTH, 3) }
        return dayFormat().format(calendar.time)
    }

    /** "You're on the free version": once, when the store customer that had Premium on this phone no longer has it. */
    fun freeVersionDue(seenPremiumUser: String, currentUser: String, premiumNow: Boolean): Boolean =
        seenPremiumUser.isNotEmpty() && seenPremiumUser == currentUser && !premiumNow

    fun dayFormat() = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { calendar = GregorianCalendar(Locale.US) }
}
