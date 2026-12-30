package com.jigar.me.ui.view.home.screens.home.viewmodels

import kotlinx.coroutines.flow.drop
import com.jigar.me.utils.install.InstallSourceManager
import com.jigar.me.utils.progress.ProgressSyncManager
import kotlinx.coroutines.flow.first
import com.jigar.me.utils.AppAnalytics
import com.jigar.me.utils.FreemiumWindow
import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewModelScope
import com.jigar.me.BuildConfig
import com.jigar.me.data.pref.AppPreferencesHelper
import com.jigar.me.ui.jetpack.core.StatefulViewModel
import com.jigar.me.ui.jetpack.core.domain.ConsumableCommand
import com.jigar.me.ui.jetpack.core.repository.abacus_data.AbacusDataRepository
import com.jigar.me.ui.view.home.screens.math_game_zone.common.AbDebugFlags
import com.jigar.me.utils.AppConstants
import com.jigar.me.utils.AppReviewManager
import com.jigar.me.utils.CommonUtils
import com.jigar.me.utils.HomeOfferManager
import com.jigar.me.utils.OfferNotifications
import com.jigar.me.utils.StoreOneTimeOffers
import com.revenuecat.purchases.models.GoogleStoreProduct
import com.jigar.me.R
import com.jigar.me.utils.RevenueCatHelper
import com.jigar.me.utils.StreakManager
import com.jigar.me.utils.WeeklySummaryManager
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.awaitOfferings
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class HomeFragmentViewModel @Inject constructor(
    private val prefs: AppPreferencesHelper,
    private val abacusDataRepository: AbacusDataRepository,
    @ApplicationContext private val context: Context,
    private val installSourceManager: InstallSourceManager,
) : StatefulViewModel<HomeUiState>() {

    override val TAG = "HomeFragmentViewModel"

    override fun getInitialState() = HomeUiState()

    // the system's notification question is up (a new install's first open): "How did you find us?" comes after it
    // (declared before init: init sets it, and a later initializer would set it back)
    @Volatile private var waitingNotificationAnswer = false
    private var foundViaWait: Job? = null

    init {
        installSourceManager.noteHomeOpen()
        // first: whether the notification sheet / question is up this launch is known before the review ask is decided (checkStreak)
        handleNotificationPermission()
        viewModelScope.launch { loadHomeMenu() }
        viewModelScope.launch { checkStreak() }
        // after a login the child's saved streak comes back a moment later: show it then
        viewModelScope.launch { ProgressSyncManager.restored.drop(1).collect { refreshStreak() } }
        initHomeOffer()
        initStoreOffer()
        observePremium()
        checkBillingIssue()
        checkSubscriberCare()
    }

    // Time-limited Home offer (Remote Config `home_offer`). `enabled` + `product` is
    // the only thing that decides whether this shows -- no dependency on the
    // display_plan whitelist.
    private fun initHomeOffer() {
        val cfg = HomeOfferManager.config(prefs)
        val targetsLifetime = cfg.targetsLifetime
        // (a campaign with "trigger": "dismiss" starts when a parent closes a paywall instead)
        if (!cfg.startsOnDismiss) HomeOfferManager.startIfNeeded(prefs, forceRestart = BuildConfig.DEBUG)
        if (!HomeOfferManager.isTimedOfferActive(prefs)) { OfferNotifications.cancelAll(context); return }   // no offer: no notifications either

        // (the card is hidden for premium users by observePremium() below)
        viewModelScope.launch {
            val packages = runCatching { Purchases.sharedInstance.awaitOfferings().current?.availablePackages }
                .getOrNull() ?: emptyList()
            val baseId = if (targetsLifetime) AppConstants.Products.lifetime else AppConstants.Products.year
            val offerId = if (targetsLifetime) AppConstants.Products.lifetimeOffer else AppConstants.Products.yearOffer
            val base  = packages.firstOrNull { AppConstants.Products.matches(it.product.id, baseId) }
            val offer = packages.firstOrNull { AppConstants.Products.matches(it.product.id, offerId) }
            // The .offer package must actually exist in the store offering -- can't
            // show a discount for a product that isn't real. This card only lives on Home: the paywall and the
            // subscription page are not changed by it (they show the regular products and the store's own offers).
            if (offer == null && !AbDebugFlags.homeOfferPreviewEnabled) { OfferNotifications.cancelAll(context); return@launch }
            // Re-validate the window is still running now that offerings have loaded --
            // it may have expired during the await -- so an already-expired offer is
            // never published (HomeOfferCard would self-correct within a frame anyway,
            // but there's no reason to show it even briefly).
            if (!HomeOfferManager.isTimedOfferActive(prefs)) return@launch
            // a per-device window needs its start; a shared end date and an offer with no end do not
            val startedAt = HomeOfferManager.startedAt(prefs) ?: (if (cfg.sharedEndMillis != null || cfg.isOpenEnded) 0L else return@launch)
            // the % off is always worked out from the two real store prices (also per country)
            val discountPercent = HomeOfferManager.discountPercent(base?.product?.price?.amountMicros, offer?.product?.price?.amountMicros)
            val offerUi = HomeOfferUi(
                title = cfg.name?.takeIf { it.isNotBlank() },
                startedAtMillis = startedAt,
                durationMin = cfg.duration_min ?: 0,
                discountPercent = discountPercent,
                targetsLifetime = targetsLifetime,
                endMillis = cfg.sharedEndMillis,   // `end_at`: every phone counts down to the same moment (null: this device's own window)
                hasTimer = !cfg.isOpenEnded,       // an offer with no end has no countdown
            )
            updateState_ { copy(homeOffer = offerUi) }
            // the local notifications of the running offer, for a phone that owns nothing and has no plan assigned by the admin
            OfferNotifications.sync(context, prefs, eligible = !CommonUtils.checkPurchaseForExerciseExamCCM(prefs), discountPercent = discountPercent)
        }
    }

    fun onHomeOfferExpired() = updateState_ { copy(homeOffer = null) }

    // A Google Play discount offer on the lifetime plan (set in the Play Console) also shows on Home, as the same banner, with its
    // "30% OFF" or "₹500 OFF" (whichever the console offer is) and no countdown (store offers run for days). Never together with the
    // timed Home offer (`home_offer`): while that one runs, it has the banner.
    private fun initStoreOffer() {
        if (HomeOfferManager.isTimedOfferActive(prefs) && !AbDebugFlags.homeStoreOfferPreviewEnabled) return   // (the debug preview ignores it)
        if (!StoreOneTimeOffers.enabled(prefs.getCustomParam(AppConstants.RemoteConfig.storeOneTimeOffers, ""))) return
        viewModelScope.launch {
            val offer = if (AbDebugFlags.homeStoreOfferPreviewEnabled) AbDebugFlags.sampleStoreOffer() else {
                val packages = runCatching { Purchases.sharedInstance.awaitOfferings().current?.availablePackages }.getOrNull() ?: return@launch
                val lifetime = packages.firstOrNull { it.product.id == AppConstants.Products.lifetime } ?: return@launch
                StoreOneTimeOffers.read((lifetime.product as? GoogleStoreProduct)?.productDetails) ?: return@launch
            }
            updateState_ {
                copy(
                    homeOffer = HomeOfferUi(
                        title = context.getString(R.string.home_offer_store_title), startedAtMillis = 0L, durationMin = 0,
                        discountPercent = offer.percentOff, targetsLifetime = true,
                        // "₹3,325 · 30% OFF"
                        storeBadge = listOf(offer.offerPriceText, offer.badgeText(context)).filter { it.isNotEmpty() }.joinToString(" · "),
                        storeOriginalPrice = offer.fullPriceText,
                        endMillis = null, hasTimer = false,   // a store offer runs for days: no countdown
                    )
                )
            }
        }
    }

    // Hide "Upgrade" for premium users and the Home offer card where it has nothing to sell (a yearly offer: any premium user; a lifetime offer:
    // only someone who owns lifetime), reacting to RC updates (login, restore, purchase).
    private fun observePremium() {
        viewModelScope.launch {
            RevenueCatHelper.customerInfoFlow.collect {
                updateState_ { copy(isPremium = CommonUtils.checkPurchaseForExerciseExamCCM(prefs), ownsLifetime = CommonUtils.ownsLifetimePlan(prefs),
                    // auto-renew turned on or off, Premium ended: the chip follows
                    premiumEndsDate = com.jigar.me.utils.subscriber.SubscriberCareLive.endsChipDate(prefs)) }
                // a purchase, a restore or an assigned plan ends the offer's notifications right away
                if (CommonUtils.checkPurchaseForExerciseExamCCM(prefs)) OfferNotifications.cancelAll(context)
            }
        }
    }

    private fun handleNotificationPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val alreadyAsked = prefs.getCustomParamBoolean(AppConstants.Notifications.permissionAsked, false)
        if (!alreadyAsked) {
            // First ever open — show system dialog, mark asked
            prefs.setCustomParamBoolean(AppConstants.Notifications.permissionAsked, true)
            // "How did you find us?" waits for the parent's answer here (never under the system's dialog)
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                waitingNotificationAnswer = true
            }
            updateState_ { copy(checkNotificationPermission = ConsumableCommand.unit()) }
        } else {
            // Already asked — if still denied, show reminder sheet once per day
            maybeShowNotificationSheet()
        }
    }

    private fun maybeShowNotificationSheet() {
        val granted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) return
        val today      = StreakManager.today()
        val lastShown  = prefs.getCustomParam(AppConstants.Notifications.sheetLastShownDate, "")
        if (lastShown == today) return
        prefs.setCustomParam(AppConstants.Notifications.sheetLastShownDate, today)
        updateState_ { copy(isShowNotificationSettingPopup = true) }
    }

    fun weeklyStats(): WeeklySummaryManager.WeeklyStats = WeeklySummaryManager.readStats(prefs)

    /**
     * Re-reads the streak (Home calls this each time it comes back on screen): the streak moves while the child practises, not when the app
     * opens, and a milestone reached in practice is shown here.
     */
    fun refreshStreak() {
        viewModelScope.launch(Dispatchers.IO) {
            // back on screen on a NEW day (the app stayed alive in the background): that is an app open too, so the active days, the 7 PM
            // reminders (only planned 2 days ahead) and the come-back notifications move forward, as at a fresh start
            if (com.jigar.me.utils.WinBackNotifications.lastOpenDate(prefs) != StreakManager.today()) {
                StreakManager.noteAppOpen(prefs)
                StreakManager.scheduleNotification(context)
                com.jigar.me.utils.WinBackNotifications.scheduleFromOpen(context, prefs)
            }
            val data = StreakManager.read(prefs)
            val milestone = StreakManager.takePendingMilestone(prefs)
            updateState_ {
                copy(
                    currentStreak          = StreakManager.displayStreak(prefs),
                    longestStreak          = data.longestStreak,
                    streakShields          = data.shields,
                    streakTodayProblems    = StreakManager.todayProblems(prefs),
                    streakDayCounted       = StreakManager.isTodayCounted(prefs),
                    streakMilestoneAwarded = milestone ?: streakMilestoneAwarded,
                )
            }
        }
    }

    private suspend fun checkStreak() = withContext(Dispatchers.IO) {
        StreakManager.noteAppOpen(prefs)
        val data = StreakManager.read(prefs)
        // a milestone reached in practice waits here for the next time Home is open
        val milestone = StreakManager.takePendingMilestone(prefs)
        updateState_ {
            copy(
                currentStreak          = StreakManager.displayStreak(prefs),
                longestStreak          = data.longestStreak,
                streakShields          = data.shields,
                streakTodayProblems    = StreakManager.todayProblems(prefs),
                streakDayCounted       = StreakManager.isTodayCounted(prefs),
                streakMilestoneAwarded = milestone
            )
        }
        StreakManager.scheduleNotification(context)
        WeeklySummaryManager.scheduleNotification(context)
        // the come-back notifications (day 7 and 14 without opening the app) start again from today
        com.jigar.me.utils.WinBackNotifications.scheduleFromOpen(context, prefs)
        if (com.jigar.me.BuildConfig.DEBUG) StreakManager.debugReminderOpenDaysAgo?.let { days ->
            StreakManager.debugReminderOpenDaysAgo = null
            StreakManager.debugRunReminderSoon(context, prefs, days)
        }
        // Freemium time limit: refresh the cached state, keep the day-5 / day-7 notifications in step, tag analytics
        val subscribed = CommonUtils.checkPurchaseForExerciseExamCCM(prefs)
        FreemiumWindow.refresh(prefs)
        FreemiumWindow.syncNotifications(context, prefs, subscribed)
        FreemiumWindow.noteStateForAnalytics(prefs)
        FreemiumWindow.syncUserSegments(prefs, subscribed)

        // No streak dialog queued up to show this session — check the review
        // gate immediately. If a milestone dialog IS queued, defer to
        // dismissStreakMilestone() so the two never show at once.
        if (milestone == null) {
            maybeShowReviewGate()
            maybeShowParentReminder()
            maybeAskFoundVia()
        }
    }

    // Day 3 / day 7 of a new install's free week: the grown-up question, then the plans. Never stacks on a review sheet
    // (it simply waits for the next launch), and each reminder is stamped as shown the moment it is taken.
    private fun maybeShowParentReminder() {
        if (state().showDay2Review || state().showReviewGate || state().streakMilestoneAwarded != null) return
        // nor over the "Turn on notifications" sheet (same as the iPhone): it waits for the next launch
        if (state().isShowNotificationSettingPopup) return
        val subscribed = CommonUtils.checkPurchaseForExerciseExamCCM(prefs)
        val reminderDay = FreemiumWindow.takeDueReminderDay(prefs, subscribed)
        if (reminderDay != null) {
            AppAnalytics.log(AppAnalytics.FREEMIUM_REMINDER_SHOWN, "day" to reminderDay)
            updateState_ { copy(showParentReminder = true, reminderIsReturning = false) }
            return
        }
        // no free-week reminder today: a returning-user prompt, if one is due on the Remote Config schedule
        val returningDay = FreemiumWindow.takeReturningPrompt(prefs, subscribed) ?: return
        AppAnalytics.log(AppAnalytics.RETURNING_PAYWALL_SHOWN, "day" to returningDay)
        updateState_ { copy(showParentReminder = true, reminderIsReturning = true) }
    }

    fun dismissParentReminder() = updateState_ { copy(showParentReminder = false) }

    /** The parent answered the system's notification question (HomeScreen). */
    fun onNotificationPermissionAnswered() {
        if (!waitingNotificationAnswer) return
        waitingNotificationAnswer = false
        maybeAskFoundVia()
    }

    // "How did you find this app?": only when no other popup is up this launch (it waits for a later one otherwise)
    private fun maybeAskFoundVia() {
        if (waitingNotificationAnswer) return
        // a new install's first open: the Play Store's tag normally comes within a second; wait up to 5 s for it, then decide
        if (!installSourceManager.referrerKnown() && installSourceManager.mayAskFoundVia()) {
            if (foundViaWait?.isActive == true) return
            foundViaWait = viewModelScope.launch {
                var waited = 0
                while (!installSourceManager.referrerKnown() && waited < 5_000) { delay(250); waited += 250 }
                if (installSourceManager.referrerKnown()) maybeAskFoundVia()
            }
            return
        }
        val st = state()
        if (st.showDay2Review || st.showReviewGate || st.showParentReminder || st.streakMilestoneAwarded != null || st.billingIssueUrl != null) return
        // nor over the notification settings sheet (it comes first on a new install)
        if (st.isShowNotificationSettingPopup) return
        if (!installSourceManager.shouldAskFoundVia()) return
        installSourceManager.onFoundViaShown()
        updateState_ { copy(showFoundVia = true) }
    }

    fun answerFoundVia(answer: String) {
        installSourceManager.answerFoundVia(answer)
        AppAnalytics.log(AppAnalytics.FOUND_VIA_ANSWERED, "answer" to answer)
        updateState_ { copy(showFoundVia = false) }
    }

    fun skipFoundVia() = updateState_ { copy(showFoundVia = false) }

    // A failed renewal: tell the parent once a day; the store page opens only after the grown-up question (HomeScreen).
    // RevenueCat's customer info arrives a moment after launch, so wait for the first one.
    private fun checkBillingIssue() {
        viewModelScope.launch {
            val debug = BuildConfig.DEBUG && FreemiumWindow.debugBillingIssue
            if (!debug) RevenueCatHelper.customerInfoFlow.first { it != null }
            if (!debug && !RevenueCatHelper.hasBillingIssue) return@launch
            val today = com.jigar.me.utils.ReturningPaywallLogic.dayString(System.currentTimeMillis())
            if (!debug && prefs.getCustomParam(AppConstants.Freemium.billingIssueDay, "") == today) return@launch
            prefs.setCustomParam(AppConstants.Freemium.billingIssueDay, today)
            AppAnalytics.log(AppAnalytics.BILLING_ISSUE_SHOWN)
            val url = RevenueCatHelper.managementUrl ?: "https://play.google.com/store/account/subscriptions"
            updateState_ { copy(billingIssueUrl = url) }
        }
    }

    fun dismissBillingIssue() = updateState_ { copy(billingIssueUrl = null) }

    // Subscriber care: the "Premium ends" chip, and the one-time message when this phone's store Premium has ended. RevenueCat's
    // customer arrives a moment after launch, so wait for the first one.
    private fun checkSubscriberCare() {
        viewModelScope.launch {
            RevenueCatHelper.customerInfoFlow.first { it != null || (BuildConfig.DEBUG && com.jigar.me.utils.subscriber.SubscriberCareLive.debugStatus != null) }
            val freeVersion = com.jigar.me.utils.subscriber.SubscriberCareLive.freeVersionDue(prefs)
            val endsDate = com.jigar.me.utils.subscriber.SubscriberCareLive.endsChipDate(prefs)
            updateState_ {
                copy(
                    premiumEndsDate = endsDate,
                    showFreeVersion = freeVersion && billingIssueUrl == null,
                    showEndsDialog = BuildConfig.DEBUG && com.jigar.me.utils.subscriber.SubscriberCareLive.debugEndsDialog && endsDate != null,
                )
            }
        }
    }

    fun openEndsDialog() = updateState_ { copy(showEndsDialog = true) }
    fun closeEndsDialog() = updateState_ { copy(showEndsDialog = false) }

    /** "Not now" on the chip's dialog: hidden for 3 days. */
    fun hideEndsChip() {
        com.jigar.me.utils.subscriber.SubscriberCareLive.hideEndsChip(prefs)
        updateState_ { copy(showEndsDialog = false, premiumEndsDate = null) }
    }

    fun dismissFreeVersion() {
        com.jigar.me.utils.subscriber.SubscriberCareLive.markFreeVersionShown(prefs)
        updateState_ { copy(showFreeVersion = false) }
    }

    fun stillFreeRes(): List<Int> = com.jigar.me.utils.subscriber.SubscriberCareLive.stillFreeRes(prefs)

    fun dismissStreakMilestone() {
        updateState_ { copy(streakMilestoneAwarded = null) }
        maybeShowReviewGate()
    }

    // Day-2 emotional review ask takes priority (once-ever); falls through to
    // the recurring milestone gate only when day 2 isn't eligible (they can
    // never both be eligible the same day since the milestone gate's earliest
    // day is 4), so the two overlays never stack.
    private fun maybeShowReviewGate() {
        // the free-version message is up: the review ask waits for another day (never two popups at once)
        if (state().showFreeVersion) return
        // the daily "Turn on notifications" sheet is up: the review ask waits for the next launch, unspent (2026-12-30: on
        // day 2 the two opened together and the one-time ask was used up without being seen)
        if (state().isShowNotificationSettingPopup) return
        if (AppReviewManager.shouldShowDay2Review(prefs)) {
            AppReviewManager.onDay2ReviewShown(prefs)
            updateState_ { copy(showDay2Review = true) }
            return
        }
        if (!AppReviewManager.shouldShowReviewGate(prefs)) return
        AppReviewManager.onGateShown(prefs)
        updateState_ { copy(showReviewGate = true) }
    }

    fun onReviewGateNegative() {
        AppReviewManager.onGateNegative(prefs)
        updateState_ { copy(showReviewGate = false) }
    }

    fun onReviewGatePositive(activity: android.app.Activity) {
        updateState_ { copy(showReviewGate = false) }
        viewModelScope.launch { AppReviewManager.onGatePositive(prefs, activity) }
    }

    fun onDay2ReviewLike() {
        updateState_ { copy(showDay2Review = false) }
        AppReviewManager.onDay2ReviewLike(prefs)
    }

    fun onDay2ReviewDislike() {
        updateState_ { copy(showDay2Review = false, showDay2Feedback = true) }
        AppReviewManager.onDay2ReviewDislike(prefs)
    }

    fun dismissDay2Review() {
        updateState_ { copy(showDay2Review = false) }
        // Swiping away / tapping outside without picking a thumb must still stamp
        // the flag -- otherwise it re-qualifies and re-shows on every next launch.
        AppReviewManager.onDay2ReviewDismissed(prefs)
    }

    fun closeDay2Feedback() {
        updateState_ { copy(showDay2Feedback = false) }
    }

    fun onDay2FeedbackSent(reason: String) {
        updateState_ { copy(showDay2Feedback = false) }
        AppAnalytics.log(AppAnalytics.FEEDBACK_SENT, "reason" to reason)
        AppReviewManager.deferGateToDay15(prefs)
    }

    /** The store page was opened after a thumb up (the grown-up question is passed first). */
    fun onDay2StoreOpened() {
        AppReviewManager.deferGateToDay15(prefs)
    }

    fun closeConflictPopup() {
        updateState_ { copy(isShowPurchasedConflictPopup = false) }
    }
    fun showHideNotificationSettingPopup(isShowNotificationPopup: Boolean) {
        updateState_ {
            copy(isShowNotificationSettingPopup = isShowNotificationPopup)
        }
    }

    private suspend fun loadHomeMenu() {
        try {
            val displayMenuList = getDisplayMenuList()
            abacusDataRepository.getLevels(displayMenuList).collect {
                updateState_ {
                    copy(menuLevels = homeTiles(it, displayMenuList))
                }
            }
        } catch (e: Exception) {
            onFailure(e)
        }
    }

    /**
     * The Home tiles, in the order of the Firebase "display_menu" list (owner 2026-12-08): the server row when there is one (its
     * id, badge, picture), else the app's own tile (icon and words: AbMenuKind); rule in HomeMenuOrder. App tiles are not saved
     * in the database: only drawn.
     */
    private fun homeTiles(rows: List<com.jigar.me.data.model.dbtable.abacus_all_data.Level>, shown: List<String>): List<com.jigar.me.data.model.dbtable.abacus_all_data.Level> {
        val byName = rows.distinctBy { it.name }.associateBy { it.name }
        return com.jigar.me.ui.view.home.screens.home.HomeMenuOrder.names(shown, rows.map { it.name }) {
            com.jigar.me.ui.view.ab.AbMenuKind.fromMenuName(it) != null
        }.map { name -> byName[name] ?: com.jigar.me.data.model.dbtable.abacus_all_data.Level(id = "app_$name", name = name, icon = "", tag = "") }
    }

    private fun getDisplayMenuList(): List<String> =
        com.jigar.me.ui.view.home.screens.home.HomeMenuOrder.shown(
            prefs.getCustomParam(AppConstants.RemoteConfig.displayMenuList, ""),
            // the app's own list, used until Firebase has loaded once: the live Firebase order (owner 2026-12-08); same as iOS
            listOf(
                AppConstants.HomeClicks.Menu_Abacus_Free_Mode,
                AppConstants.HomeClicks.Menu_Practice_Abacus,
                AppConstants.HomeClicks.Menu_Abacus_Exercise,
                AppConstants.HomeClicks.Menu_Exam,
                AppConstants.HomeClicks.Menu_CCM,
                AppConstants.HomeClicks.Menu_Worksheets,
                AppConstants.HomeClicks.Menu_Math_Game,
                AppConstants.HomeClicks.Menu_Video_Tutorial,
                AppConstants.HomeClicks.Menu_Purchase_Store
            )
        )


    override fun onFailure(throwable: Throwable) {
        updateState_ {
            copy(error = localizeCommonFailure(throwable))
        }
    }

}