package com.jigar.me.ui.view.home.screens.home.viewmodels

import com.jigar.me.data.model.data.GooglePurchasedPlanRequest
import com.jigar.me.data.model.dbtable.abacus_all_data.Level
import com.jigar.me.ui.jetpack.core.domain.ConsumableCommand

data class HomeUiState(
    val error: Int? = null,
    val isLoading: Boolean? = null,
    val menuLevels: List<Level> = emptyList(),
    val purchasedRequest: List<GooglePurchasedPlanRequest> = emptyList(),

    val checkNotificationPermission: ConsumableCommand<Unit>? = null,
    val isShowNotificationSettingPopup: Boolean = false,

    val isShowPurchasedConflictPopup: Boolean = false,
    val purchasedConflictPopupType: String? = null,

    // Streak
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val streakShields: Int = 0,
    val streakMilestoneAwarded: Int? = null,
    /** problems solved today and how many make the day count: the streak chip shows "today: 2 / 5" until the day has counted */
    val streakTodayProblems: Int = 0,
    val streakDayCounted: Boolean = false,

    // Review gate — shown right after the streak dialog is dismissed, when eligible
    val showReviewGate: Boolean = false,
    // One-time emotional review ask on day 2 — takes priority over showReviewGate above
    val showDay2Review: Boolean = false,
    val showDay2Feedback: Boolean = false,   // the one-page form behind the thumb down
    // "How did you find this app?": once, on a new install that did not come from an ad link (InstallSourceManager)
    val showFoundVia: Boolean = false,

    // the time-limited offer card on Home (Remote Config `home_offer`), null = none running
    val homeOffer: HomeOfferUi? = null,
    val isPremium: Boolean = false,
    /** owns the lifetime plan: the only people a lifetime offer is hidden from (a yearly or monthly subscriber still sees it) */
    val ownsLifetime: Boolean = false,

    // Freemium time limit: the day 3 / day 7 parent reminder is due (the grown-up question comes first, then the plans)
    val showParentReminder: Boolean = false,
    // ... and whether it is the returning-user prompt (days 3, 10, 21, 45 of use) rather than the free-week reminder
    val reminderIsReturning: Boolean = false,

    // A failed renewal: the store's "manage subscription" page, set while the payment-problem prompt is due
    val billingIssueUrl: String? = null,

    // Subscriber care (2026-12-23): the "Premium ends on X" chip's date (auto-renew off, paid days left), its dialog, and the
    // one-time "You're on the free version" message
    val premiumEndsDate: java.util.Date? = null,
    val showEndsDialog: Boolean = false,
    val showFreeVersion: Boolean = false,
)

// The time-limited Home offer card (Remote Config `home_offer`)
data class HomeOfferUi(
    val title: String?,          // campaign name from Remote Config, null -> generic title
    val startedAtMillis: Long,
    val durationMin: Int,
    val discountPercent: Int,
    val targetsLifetime: Boolean = false,   // which plan this campaign discounts
    // a Google Play offer on the lifetime plan (set in the Play Console) instead of the timed Home offer: its "30% OFF" / "₹500 OFF" text,
    // and whether a countdown is shown (never for a store offer: it runs for days)
    val storeBadge: String? = null,
    val storeOriginalPrice: String? = null,
    val endMillis: Long? = null,
    val hasTimer: Boolean = true,
)
