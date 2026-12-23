package com.jigar.me.ui.view.home.screens.my_account

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Refresh
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jigar.me.BuildConfig
import com.jigar.me.R
import com.jigar.me.data.local.data.DeviceInfo
import com.jigar.me.data.pref.AppPreferencesHelper
import com.jigar.me.ui.view.ab.AbBackground
import com.jigar.me.ui.view.ab.AbConfirmDialog
import com.jigar.me.ui.view.ab.LocalAbColors
import com.jigar.me.ui.view.home.common_ui.Loader
import com.jigar.me.ui.view.ab.AbParentalGate
import com.jigar.me.ui.view.ab.AbTheme
import com.jigar.me.ui.view.ab.AbTopBar
import com.jigar.me.ui.view.ab.AbWorld
import com.jigar.me.ui.view.home.HomeActivity
import com.jigar.me.ui.view.other.ContactUsActivity
import com.jigar.me.ui.view.other.contactus.viewmodels.ContactUsViewModel
import com.jigar.me.ui.view.home.common_ui.LocalPreferencesHelper
import com.jigar.me.ui.view.home.common_ui.dialogs.FreemiumLoginBottomSheet
import com.jigar.me.ui.view.home.common_ui.sheets.ReviewGateBottomSheet
import com.jigar.me.ui.view.home.screens.my_account.components.MyAccountScreen
import com.jigar.me.ui.view.home.screens.onboarding.FeatureListScreen
import com.jigar.me.ui.view.home.screens.my_account.viewmodels.MyAccountViewModel
import com.jigar.me.ui.view.home.theme.AppDimens
import com.jigar.me.utils.AppConstants
import com.jigar.me.utils.AppReviewManager
import com.jigar.me.utils.extensions.openMail
import com.jigar.me.utils.extensions.openURL
import kotlinx.coroutines.launch

@Composable
fun MyAccountRoute(
    onBackClick: () -> Unit,
    onNavigateToFAQs: () -> Unit,
    onNavigateToPurchase: () -> Unit,
    onNavigateToMyPremium: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToReportHistory: () -> Unit,
    onNavigateToCredentials: () -> Unit,
) {
    val viewModel: MyAccountViewModel = hiltViewModel()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val prefsForPlan = com.jigar.me.ui.view.home.common_ui.LocalPreferencesHelper.current
    val context = LocalContext.current
    // logged out (the button, "Log out anyway" or a delete request): Home starts again as a guest
    LaunchedEffect(uiState.isLoggedOut) {
        if (uiState.isLoggedOut) HomeActivity.getInstance(context)
    }
    val prefs = LocalPreferencesHelper.current
    var showLoginSheet by remember { mutableStateOf(false) }
    var showLoginSheetForHistory by remember { mutableStateOf(false) }
    var showURLGate by remember { mutableStateOf(false) }
    var showFeatures by remember { mutableStateOf(false) }
    var pendingUrlAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var showActionGate by remember { mutableStateOf(false) }
    var pendingNavAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    // Tracked locally (not via ParentalGateSessionCache) because opening an
    // external link backgrounds the app, which resets that session cache --
    // relying on it here would re-ask the gate on every single tap instead of
    // once per visit to this screen.
    var gateResolvedThisVisit by remember { mutableStateOf(false) }

    fun openURLWithGate(action: () -> Unit) {
        if (gateResolvedThisVisit) action()
        else { pendingUrlAction = action; showURLGate = true }
    }
    fun openWithGate(action: () -> Unit) {
        if (gateResolvedThisVisit) action()
        else { pendingNavAction = action; showActionGate = true }
    }
    var showRateUsSheet by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    // the delete request form (Contact Us, "Delete Account"); once the request is sent the phone logs out, as the Log out button
    val deleteRequest = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            viewModel.logOutNow()
        }
    }
//    var showDebugPreview by remember { mutableStateOf(false) }

    AbTheme {
    Box(modifier = Modifier.fillMaxSize()) {
        AbBackground(AbWorld.Lagoon, Modifier.fillMaxSize())

        Column(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            AbTopBar(
                title = stringResource(R.string.parent),
                onBack = onBackClick,
                modifier = Modifier.padding(
                    start = DeviceInfo.screenHorizontalPadding(),
                    end = AppDimens.Dimens16,
                    top = DeviceInfo.screenTopPadding()
                )
            )
            MyAccountScreen(uiState, modifier = Modifier.weight(1f)) { tag ->
                when (tag) {
                    "login" -> showLoginSheet = true
                    "faqs" -> openWithGate { onNavigateToFAQs() }
                    // a Premium parent sees their plan (My Premium); a free parent the plans screen
                    "subscription" -> openWithGate {
                        if (com.jigar.me.utils.CommonUtils.checkPurchaseForExerciseExamCCM(prefsForPlan)) onNavigateToMyPremium() else onNavigateToPurchase()
                    }
                    "setting" -> onNavigateToSettings()
                    "report_history" -> {
                        if (uiState.isLoggedIn) onNavigateToReportHistory()
                        else showLoginSheetForHistory = true
                    }
                    "free_premium" -> showFeatures = true
                    "rate_us_on_the_play_store" -> openWithGate { showRateUsSheet = true }
                    "share_app" -> openWithGate {
                        // a parent sends the app to another parent: the store link and one honest line, no reward, no tracking
                        val text = context.getString(R.string.share_with_friend_text, "https://play.google.com/store/apps/details?id=${context.packageName}")
                        context.startActivity(
                            android.content.Intent.createChooser(
                                android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(android.content.Intent.EXTRA_SUBJECT, context.getString(R.string.app_name))
                                    putExtra(android.content.Intent.EXTRA_TEXT, text)
                                },
                                null,
                            ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                        com.jigar.me.utils.AppAnalytics.log(com.jigar.me.utils.AppAnalytics.SHARE_APP)
                    }
                    "need_help" -> context.openMail(prefs)
                    "privacy_policy" -> {
                        uiState.privacyPolicyUrl?.let { url -> openURLWithGate { context.openURL(url) } }
                    }
                    "logout" -> openWithGate { viewModel.logoutOpenClose(true) }
                    "delete_account" -> openWithGate { showDeleteConfirm = true }
                }
            }

//            if (BuildConfig.DEBUG) {
//                DebugReviewGateCard(prefs, onPreviewClick = { showDebugPreview = true })
//            }
        }

        // Sheets inside the Box are guaranteed to draw over the full screen content.
//        if (BuildConfig.DEBUG) {
//            val activity = LocalContext.current as? Activity
//            val scope = rememberCoroutineScope()
//            ReviewGateBottomSheet(
//                visible = showDebugPreview,
//                onDismiss = { showDebugPreview = false },
//                onNegative = {
//                    showDebugPreview = false
//                    AppReviewManager.onGateNegative(prefs)
//                },
//                onPositive = {
//                    showDebugPreview = false
//                    activity?.let { act -> scope.launch { AppReviewManager.onGatePositive(prefs, act) } }
//                }
//            )
//        }

        ReviewGateBottomSheet(
            visible = showRateUsSheet,
            onDismiss = { showRateUsSheet = false },
            onNegative = {
                showRateUsSheet = false
                context.openMail(prefs)
            },
            onPositive = {
                showRateUsSheet = false
                openURLWithGate { context.openURL("https://play.google.com/store/apps/details?id=${context.packageName}") }
            }
        )

        if (showFeatures) FeatureListScreen(onClose = { showFeatures = false })

        if (showDeleteConfirm) {
            AbConfirmDialog(
                title = stringResource(R.string.delete_account_alert_title),
                message = stringResource(R.string.delete_account_alert_msg),
                positiveText = stringResource(R.string.yes_i_m_sure),
                negativeText = stringResource(R.string.no),
                icon = Icons.Rounded.Delete,
                onNegative = { showDeleteConfirm = false },
                onPositive = {
                    showDeleteConfirm = false
                    deleteRequest.launch(ContactUsActivity.intent(context, ContactUsViewModel.DELETE_ACCOUNT))
                }
            )
        }

        if (uiState.isShowLogoutPopup) {
            AbConfirmDialog(
                title = stringResource(R.string.logout_alert),
                message = stringResource(R.string.logout_alert_msg),
                positiveText = stringResource(R.string.yes_i_m_sure),
                negativeText = stringResource(R.string.no),
                icon = Icons.AutoMirrored.Rounded.Logout,
                onNegative = { viewModel.logoutOpenClose(false) },
                // the child's progress still waiting is sent first, then the log out
                onPositive = { viewModel.logOutAfterSaving() }
            )
        }

        // the progress could not be sent: Try again (main) or Log out anyway; tapping outside keeps the parent logged in
        if (uiState.isShowNotSavedPopup) {
            AbConfirmDialog(
                title = stringResource(R.string.logout_not_saved_title),
                message = stringResource(R.string.logout_not_saved_message),
                positiveText = stringResource(R.string.try_again),
                negativeText = stringResource(R.string.logout_anyway),
                icon = Icons.Rounded.CloudOff,
                destructive = false,
                accent = LocalAbColors.current.danger,
                positiveIcon = Icons.Rounded.Refresh,
                onNegative = { viewModel.logOutNow() },
                onDismiss = { viewModel.stayLoggedIn() },
                onPositive = { viewModel.logOutAfterSaving() }
            )
        }

        // sending before the log out: the veil takes every tap and Back waits
        if (uiState.isSavingBeforeLogout) {
            BackHandler {}
            Loader()
        }

        if (showURLGate) {
            AbParentalGate(
                onSuccess = {
                    showURLGate = false
                    gateResolvedThisVisit = true
                    pendingUrlAction?.invoke()
                    pendingUrlAction = null
                },
                onClose = { showURLGate = false; pendingUrlAction = null }
            )
        }

        if (showActionGate) {
            AbParentalGate(
                onSuccess = {
                    showActionGate = false
                    gateResolvedThisVisit = true
                    pendingNavAction?.invoke()
                    pendingNavAction = null
                },
                onClose = { showActionGate = false; pendingNavAction = null }
            )
        }
    }

    if (showLoginSheet) {
        FreemiumLoginBottomSheet(
            showContinueWithoutSaving = false,
            subtitle = stringResource(R.string.login_to_view_account_description),
            onLoginSuccess = {
                showLoginSheet = false
                viewModel.onLoginSuccess()
            },
            onNavigateToCredentials = {
                showLoginSheet = false
                onNavigateToCredentials()
            },
            onDismiss = { showLoginSheet = false }
        )
    }

    if (showLoginSheetForHistory) {
        FreemiumLoginBottomSheet(
            showContinueWithoutSaving = false,
            onLoginSuccess = {
                showLoginSheetForHistory = false
                viewModel.onLoginSuccess()
                onNavigateToReportHistory()
            },
            onDismiss = { showLoginSheetForHistory = false }
        )
    }
    }
}

// ── DEBUG ONLY — review-gate test harness ──────────────────────────────────
// Never compiled into release builds (gated by BuildConfig.DEBUG at the call
// site). Lets you force/reset the milestone state so any of the 13 real
// trigger sites (quiz, Anzan/Flash/Guided/SpeedDrill, table drill, exam, ccm,
// exercise, abacus practice, streak milestone, app-open) will show the gate
// on the very next qualifying action — or preview the sheet right here.
@Composable
private fun DebugReviewGateCard(prefs: AppPreferencesHelper, onPreviewClick: () -> Unit) {
    var refreshTick by remember { mutableIntStateOf(0) }

    val nextMilestone = remember(refreshTick) {
        prefs.getCustomParamInt(AppConstants.Review.nextMilestoneDay, AppConstants.Review.milestones.first())
    }
    val lastAskDate = remember(refreshTick) {
        prefs.getCustomParam(AppConstants.Review.lastAskDate, "").ifBlank { "(none)" }
    }
    val totalActiveDays = remember(refreshTick) {
        prefs.getCustomParamInt(AppConstants.Streak.totalActiveDays, 0)
    }
    val eligibleNow = remember(refreshTick) { AppReviewManager.shouldShowReviewGate(prefs) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
            .background(Color(0xFFFFF3E0), RoundedCornerShape(12.dp))
            .padding(12.dp)
    ) {
        Text("🧪 DEBUG — Review Gate Test Harness", fontWeight = FontWeight.Bold, color = Color(0xFFE65100))
        Text("totalActiveDays = $totalActiveDays")
        Text("nextMilestoneDay = $nextMilestone")
        Text("lastAskDate = $lastAskDate")
        Text("shouldShowReviewGate() = $eligibleNow")

        Row(
            modifier = Modifier.padding(top = 10.dp).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(onClick = {
                // Makes the gate eligible right now, anywhere in the app.
                prefs.setCustomParamInt(AppConstants.Review.nextMilestoneDay, 0)
                prefs.setCustomParam(AppConstants.Review.lastAskDate, "")
                refreshTick++
            }) { Text("Force Eligible") }

            Button(onClick = {
                // Back to a fresh-install state.
                prefs.setCustomParamInt(AppConstants.Review.nextMilestoneDay, AppConstants.Review.milestones.first())
                prefs.setCustomParam(AppConstants.Review.lastAskDate, "")
                refreshTick++
            }) { Text("Reset") }

            Button(onClick = { onPreviewClick() }) { Text("Preview Sheet") }
        }
    }
}