package com.jigar.me.ui.view.home.screens.reports

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jigar.me.BuildConfig
import com.jigar.me.R
import com.jigar.me.data.local.data.DeviceInfo
import com.jigar.me.ui.view.ab.AbBackground
import com.jigar.me.ui.view.ab.AbPickChip
import com.jigar.me.ui.view.ab.AbTheme
import com.jigar.me.ui.view.ab.AbTopBar
import com.jigar.me.ui.view.ab.AbWorld
import com.jigar.me.ui.view.ab.LocalAbScale
import com.jigar.me.ui.view.home.common_ui.Loader
import com.jigar.me.ui.view.home.common_ui.dialogs.FreemiumPaywallBottomSheet
import com.jigar.me.ui.view.home.common_ui.dialogs.PaywallContext
import com.jigar.me.ui.view.home.screens.home.viewmodels.HomeActivityViewModel
import com.jigar.me.ui.view.home.screens.reports.components.NoReportAvailableView
import com.jigar.me.ui.view.home.screens.reports.components.ReportDateFilterCard
import com.jigar.me.ui.view.home.screens.reports.components.ReportFilterCard
import com.jigar.me.ui.view.home.screens.reports.components.ReportsScreen
import com.jigar.me.ui.view.home.screens.reports.dialogs.ExerciseExamCompleteResultDialog
import com.jigar.me.ui.view.home.screens.reports.report.BarStep
import com.jigar.me.ui.view.home.screens.reports.report.ParentReportDebug
import com.jigar.me.ui.view.home.screens.reports.report.ParentReportScreen
import com.jigar.me.ui.view.home.screens.reports.report.ParentReportViewModel
import com.jigar.me.ui.view.home.screens.reports.viewmodels.DateFilterType
import com.jigar.me.ui.view.home.screens.reports.viewmodels.ReportHistoryViewModel
import com.jigar.me.ui.view.home.theme.AppDimens
import com.jigar.me.utils.DateTimeUtils

/** History has two tabs: the parent's report (opens first) and the list of results (as before). */
private enum class HistoryTab { REPORT, RESULTS }

@Composable
fun ReportHistoryRoute(
    homeActivityViewModel: HomeActivityViewModel,
    onBackClick: () -> Unit,
) {
    val viewModel: ReportHistoryViewModel = hiltViewModel()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isSubscribed by homeActivityViewModel.isPurchasedFlow.collectAsStateWithLifecycle()
    // read the paid state again on open (a plan the admin gave after a login is not in the flow yet), as the iPhone does
    LaunchedEffect(Unit) { homeActivityViewModel.refreshPurchaseState() }
    var showPaywall by remember { mutableStateOf(false) }
    var tab by rememberSaveable { mutableStateOf(HistoryTab.REPORT) }

    // the report of the chosen dates: one call per date choice (answers are kept while the screen is open)
    val reportViewModel: ParentReportViewModel = hiltViewModel()
    val reportState by reportViewModel.state.collectAsStateWithLifecycle()
    val dateType = uiState.selectedDateFilter?.type ?: DateFilterType.LAST_30_DAYS
    val reportDays = remember(dateType) { DateTimeUtils.getDateRange(dateType) }
    LaunchedEffect(reportDays) { reportViewModel.load(reportDays.first, reportDays.second) }
    // debug builds: the sample shows the full report (a test copy cannot buy), and as a free parent sees it with ab_report_free
    val reportLocked = if (BuildConfig.DEBUG && ParentReportDebug.sample) ParentReportDebug.forceFree else !isSubscribed

    AbTheme {
        Box(Modifier.fillMaxSize()) {
            AbBackground(AbWorld.Lagoon, Modifier.fillMaxSize())

            Column(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                AbTopBar(
                    title = stringResource(R.string.report_history_cards),
                    onBack = onBackClick,
                    modifier = Modifier.padding(
                        start = DeviceInfo.screenHorizontalPadding(),
                        end = AppDimens.Dimens16,
                        top = DeviceInfo.screenTopPadding(),
                        bottom = AppDimens.Dimens6
                    ),
                    trailing = {
                        // the type menu filters only the list of results
                        if (tab == HistoryTab.RESULTS) ReportFilterCard(uiState, viewModel)
                        ReportDateFilterCard(uiState, viewModel)
                    }
                )
                HistoryTabs(
                    tab = tab,
                    onSelect = { tab = it },
                    modifier = Modifier.padding(
                        start = DeviceInfo.screenHorizontalPadding(),
                        end = AppDimens.Dimens16,
                        bottom = AppDimens.Dimens6
                    ),
                )
                if (tab == HistoryTab.REPORT) {
                    Box(
                        Modifier.weight(1f).padding(start = DeviceInfo.screenHorizontalPadding(), end = AppDimens.Dimens16)
                    ) {
                        ParentReportScreen(
                            state = reportState,
                            fromDay = reportDays.first,
                            toDay = reportDays.second,
                            step = BarStep.step(dateType),
                            locked = reportLocked,
                            onRetry = reportViewModel::retry,
                            onPlans = { showPaywall = true },
                        )
                    }
                } else if (uiState.list.isEmpty() && !uiState.isLoading) {
                    NoReportAvailableView()
                } else {
                    ReportsScreen(
                        uiState = uiState,
                        viewModel = viewModel,
                        isSubscribed = isSubscribed,
                        onShowPaywall = { showPaywall = true }
                    ) {
                        viewModel.showExerciseExamDialog(it)
                    }
                }
            }

            if (uiState.isLoading && tab == HistoryTab.RESULTS) {
                Loader()
            }

            if (uiState.isShowExerciseExamPopup) {
                uiState.exerciseExamRequest?.let {
                    ExerciseExamCompleteResultDialog(
                        selectedTheme = uiState.selectedTheme,
                        it,
                        isFromHistory = true,
                        onClose = { viewModel.closeExercise() },
                        onGiveAgain = {},
                    )
                }
            }
        }

        if (showPaywall) {
            FreemiumPaywallBottomSheet(
                paywallContext = PaywallContext.REPORTS,
                onDismiss = { showPaywall = false }
            )
        }
    }
}

@Composable
private fun HistoryTabs(tab: HistoryTab, onSelect: (HistoryTab) -> Unit, modifier: Modifier = Modifier) {
    val s = LocalAbScale.current.factor
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp * s)) {
        AbPickChip(stringResource(R.string.report_tab_report), selected = tab == HistoryTab.REPORT, minWidth = 120.dp) { onSelect(HistoryTab.REPORT) }
        AbPickChip(stringResource(R.string.report_tab_results), selected = tab == HistoryTab.RESULTS, minWidth = 120.dp) { onSelect(HistoryTab.RESULTS) }
    }
}
