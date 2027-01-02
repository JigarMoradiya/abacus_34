package com.jigar.me.ui.view.home.common_ui.sheets

import android.app.Activity
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.jigar.me.data.pref.AppPreferencesHelper
import com.jigar.me.utils.AppReviewManager

// Drives an auto-trigger review gate from any screen: call `attempt(prefs) { ... }`
// at a "strong result" moment instead of running the continuation directly.
// If the gate isn't eligible to show, the continuation runs immediately.
class ReviewGateController internal constructor() {
    var visible by mutableStateOf(false)
        internal set
    internal var onResolved: (() -> Unit)? = null

    fun attempt(prefs: AppPreferencesHelper, onDone: () -> Unit) {
        Log.d("ReviewGate", "attempt() called from a trigger site")
        // The Day-2 review ask always takes priority (shown at most once, ever) --
        // deferring to it here (rather than only checking it from Home) is what
        // actually guarantees the two overlays never stack, regardless of which
        // screen's trigger fires first.
        if (AppReviewManager.shouldShowDay2Review(prefs)) {
            onDone()
        } else if (AppReviewManager.shouldShowReviewGate(prefs)) {
            AppReviewManager.onGateShown(prefs)
            onResolved = onDone
            visible = true
        } else {
            onDone()
        }
    }
}

@Composable
fun rememberReviewGateController(): ReviewGateController = remember { ReviewGateController() }

// Runs the review ask driven by [controller]: the store's own review card (Google Play in-app review), with no question
// before it (owner 2027-01-01: the old "Enjoying the app?" sheet asked first, which Google's in-app review rules forbid).
// The milestone is spent whatever happens; the screen's continuation runs once the card has closed (or could not show).
// Place once per screen alongside the trigger call sites that invoke `controller.attempt(prefs) { ... }`.
@Composable
fun ReviewGateHost(controller: ReviewGateController, prefs: AppPreferencesHelper) {
    val activity = LocalContext.current as? Activity
    LaunchedEffect(controller.visible) {
        if (!controller.visible) return@LaunchedEffect
        val continuation = controller.onResolved
        controller.onResolved = null
        controller.visible = false
        if (activity != null) AppReviewManager.onGatePositive(prefs, activity) else AppReviewManager.onGateNegative(prefs)
        continuation?.invoke()
    }
}
