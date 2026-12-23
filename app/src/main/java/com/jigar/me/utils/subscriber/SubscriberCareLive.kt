package com.jigar.me.utils.subscriber

import android.text.format.DateFormat
import com.jigar.me.BuildConfig
import com.jigar.me.R
import com.jigar.me.data.pref.AppPreferencesHelper
import com.jigar.me.utils.CommonUtils
import com.jigar.me.utils.FreemiumWindow
import com.jigar.me.utils.LanguageManager
import com.jigar.me.utils.RevenueCatHelper
import com.revenuecat.purchases.CacheFetchPolicy
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.Store
import com.revenuecat.purchases.awaitCustomerInfo
import java.text.SimpleDateFormat
import java.util.Date
import java.util.GregorianCalendar
import java.util.Locale

/**
 * SubscriberCare's rules fed with this phone's RevenueCat customer (2026-12-23): My Premium's status, the Home "Premium ends"
 * chip and the one-time "You're on the free version" message. Same as iOS SubscriberCareLive.
 * The two keys live in the app settings, which a log out clears; a log out also changes the RevenueCat customer, so the
 * message never reaches another account.
 */
object SubscriberCareLive {
    private const val SEEN_PREMIUM_USER = "subscriberCare_seenPremiumUser"   // the RevenueCat customer that had store Premium here
    private const val ENDS_HIDDEN_UNTIL = "subscriberCare_endsHiddenUntil"   // "yyyy-MM-dd": "Not now" on the chip

    /** Debug builds only (intent extras `ab_sub_status` renews|ends|lifetime|active|none, `ab_free_version`): each state without a real plan. */
    var debugStatus: String? = null
    var debugFreeVersion = false
    var debugBeforeYouGo = false   // `ab_before_you_go`: My Premium opens with the sheet up
    var debugEndsDialog = false    // `ab_ends_dialog` (with ab_sub_status ends): Home opens the chip's dialog

    /** What My Premium shows now. */
    fun status(prefs: AppPreferencesHelper): PremiumStatus {
        if (BuildConfig.DEBUG) debugStatus?.let { return debug(it) }
        val premium = RevenueCatHelper.customerInfoFlow.value?.entitlements?.get("premium")
        // a store subscription only: a RevenueCat grant (promotional) has an end date but nothing to renew or manage
        val store = premium?.isActive == true && premium.store != Store.PROMOTIONAL
        return SubscriberCare.status(
            storeActive = store, productId = premium?.productIdentifier, willRenew = premium?.willRenew == true,
            expiration = premium?.expirationDate, ownsLifetime = CommonUtils.ownsLifetimePlan(prefs),
            premium = CommonUtils.checkPurchaseForExerciseExamCCM(prefs),
        )
    }

    /** The date for the Home chip when it is due now (auto-renew off, paid days left, not hidden by "Not now"), else null. */
    fun endsChipDate(prefs: AppPreferencesHelper): Date? {
        val status = status(prefs)
        if (!SubscriberCare.endsChipDue(status, today(), prefs.getCustomParam(ENDS_HIDDEN_UNTIL, ""))) return null
        return (status as? PremiumStatus.Ends)?.date
    }

    /** "Not now": the chip comes back in 3 days (or never, once renewal is on again or Premium has ended). */
    fun hideEndsChip(prefs: AppPreferencesHelper) = prefs.setCustomParam(ENDS_HIDDEN_UNTIL, SubscriberCare.hideUntil(today()))

    /**
     * Call on Home: asks RevenueCat for the customer, remembers a store Premium, and answers true when this customer's store Premium
     * has ended. It stays due until [markFreeVersionShown] (the parent closed the message), so a launch where another popup is up
     * does not lose it.
     */
    suspend fun freeVersionDue(prefs: AppPreferencesHelper): Boolean {
        if (BuildConfig.DEBUG && debugFreeVersion) return true
        val info = try { Purchases.sharedInstance.awaitCustomerInfo(CacheFetchPolicy.FETCH_CURRENT) } catch (_: Exception) { return false }
        RevenueCatHelper.update(info)
        val user = try { Purchases.sharedInstance.appUserID } catch (_: Exception) { return false }
        val premium = info.entitlements["premium"]
        if (premium?.isActive == true && premium.store != Store.PROMOTIONAL) {
            prefs.setCustomParam(SEEN_PREMIUM_USER, user)
            return false
        }
        val seen = prefs.getCustomParam(SEEN_PREMIUM_USER, "")
        val premiumNow = CommonUtils.checkPurchaseForExerciseExamCCM(prefs)
        // Premium from somewhere else now (an admin plan, a lifetime purchase): nothing ended, forget the old subscription
        if (premiumNow) { prefs.setCustomParam(SEEN_PREMIUM_USER, ""); return false }
        return SubscriberCare.freeVersionDue(seen, user, premiumNow)
    }

    /** The parent closed "You're on the free version": it is not shown again. */
    fun markFreeVersionShown(prefs: AppPreferencesHelper) = prefs.setCustomParam(SEEN_PREMIUM_USER, "")

    /** The Play Store's page for this subscription (where auto-renew and Pause are). */
    val managementUrl: String get() = RevenueCatHelper.managementUrl ?: "https://play.google.com/store/account/subscriptions"

    fun planTitleRes(kind: PlanKind): Int = when (kind) {
        PlanKind.YEARLY -> R.string.sub_plan_yearly
        PlanKind.MONTHLY -> R.string.sub_plan_monthly
        PlanKind.WEEKLY -> R.string.sub_plan_weekly
        PlanKind.THREE_MONTH -> R.string.sub_plan_3month
        PlanKind.SIX_MONTH -> R.string.sub_plan_6month
        PlanKind.LIFETIME -> R.string.sub_plan_lifetime
        PlanKind.OTHER -> R.string.sub_plan_other
    }

    /** "20 Dec 2027" in the app language (digits 0-9, Arabic too). */
    fun dateText(date: Date): String {
        val tag = LanguageManager.currentTag()
        val locale = Locale.forLanguageTag(if (tag == "ar") "ar-u-nu-latn" else tag)
        val pattern = DateFormat.getBestDateTimePattern(locale, "d MMM yyyy")
        return SimpleDateFormat(pattern, locale).apply { calendar = GregorianCalendar(locale) }.format(date)
    }

    /** What stays free once Premium has ended: the free part after the free days, or only the Grade Tests 1-2 in "nothing free" mode. */
    fun stillFreeRes(prefs: AppPreferencesHelper): List<Int> =
        if (FreemiumWindow.coreLocked(CommonUtils.checkPurchaseForExerciseExamCCM(prefs))) listOf(R.string.sub_free_grade)
        else listOf(R.string.sub_free_level1, R.string.sub_free_practice1, R.string.sub_free_mode, R.string.sub_free_grade, R.string.sub_free_worksheet)

    private fun today(): String = SubscriberCare.dayFormat().format(Date())

    private fun debug(name: String): PremiumStatus {
        val date = Date(System.currentTimeMillis() + 12L * 86_400_000L)
        return when (name) {
            "renews" -> PremiumStatus.Renews(PlanKind.YEARLY, date)
            "ends" -> PremiumStatus.Ends(PlanKind.MONTHLY, date)
            "lifetime" -> PremiumStatus.Lifetime
            "active" -> PremiumStatus.Active
            else -> PremiumStatus.None
        }
    }
}
