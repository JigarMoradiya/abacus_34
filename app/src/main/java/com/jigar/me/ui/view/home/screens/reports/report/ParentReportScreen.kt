package com.jigar.me.ui.view.home.screens.reports.report

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTimeFilled
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.jigar.me.R
import com.jigar.me.ui.view.ab.AbBeadsLoader
import com.jigar.me.ui.view.ab.AbButton
import com.jigar.me.ui.view.ab.AbHeroBadge
import com.jigar.me.ui.view.ab.AbSize
import com.jigar.me.ui.view.ab.AbTone
import com.jigar.me.ui.view.ab.AbTypography
import com.jigar.me.ui.view.ab.LocalAbColors
import com.jigar.me.ui.view.ab.LocalAbScale
import java.util.Calendar

/*
 * History > Report: the parent's report from the server. The chosen dates: totals, questions per period, time in the app,
 * by activity, needs practice. "So far": learning path, Abacus Practice, streak, Game Zone, worksheets. Cards sit two side by
 * side and the page scrolls. A free parent sees the same page blurred under the gold lock card (their child's own numbers, or a
 * sample when the child has nothing yet); buying Premium takes the blur away at once (the caller passes the live state).
 * iOS mirror: ParentReportView.swift
 */

@Composable
fun ParentReportScreen(
    state: ParentReportState,
    fromDay: String,
    toDay: String,
    step: BarStep,
    locked: Boolean,
    onRetry: () -> Unit,
    onPlans: () -> Unit,
) {
    when (state) {
        ParentReportState.Idle, ParentReportState.Loading ->
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { AbBeadsLoader() }
        ParentReportState.Failed -> ReportFailed(onRetry)
        is ParentReportState.Loaded -> {
            val report = state.report
            // a free parent whose child has nothing yet sees a sample under the lock, so the preview never looks empty
            val nothingYet = report.summary.sessions == 0 && report.progress == null
            val shown = if (locked && nothingYet) remember(toDay) { ReportMath.sample(toDay) } else report
            Box(Modifier.fillMaxSize()) {
                ReportPage(
                    shown, fromDay, toDay, step, interactive = !locked,
                    modifier = if (!locked) Modifier
                    else Modifier.clearAndSetSemantics { }.then(
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Modifier.blur(10.dp) else Modifier,
                    ),
                )
                if (locked) {
                    val colors = LocalAbColors.current
                    // older phones cannot blur: a strong veil hides the numbers instead; either way the page takes no touches
                    Box(
                        Modifier.fillMaxSize()
                            .then(
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Modifier
                                else Modifier.background((if (colors.isDark) Color.Black else Color.White).copy(alpha = 0.85f)),
                            )
                            .pointerInput(Unit) { awaitEachGesture { awaitFirstDown().consume() } },
                        contentAlignment = Alignment.Center,
                    ) {
                        ReportLockCard(onPlans = onPlans)
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportFailed(onRetry: () -> Unit) {
    val colors = LocalAbColors.current
    val s = LocalAbScale.current.factor
    Column(
        Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp * s, Alignment.CenterVertically),
    ) {
        AbHeroBadge(Icons.Rounded.WifiOff, accent = colors.danger, size = 64.dp * s)
        Text(
            stringResource(R.string.report_load_error),
            style = AbTypography.fixed(16f * s, FontWeight.ExtraBold),
            color = colors.textPrimary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 24.dp * s),
        )
        AbButton(text = stringResource(R.string.try_again), tone = AbTone.Primary, size = AbSize.Small, icon = Icons.Rounded.Refresh, onClick = onRetry)
    }
}

/** The "so far" cards that have something to show, in the order of the design. */
private enum class SoFar { PRACTICE, STREAK, GAMES, WORKSHEETS }

/** What the page draws, worked out once per report and dates. */
private class PageData(report: ParentReport, fromDay: String, toDay: String, step: BarStep) {
    private val progress = report.progress
    val bars = ReportMath.bars(
        report.daily, ReportMath.minutes(progress?.usage), ReportMath.minutes(progress?.freeMode),
        fromDay, toDay, step, Calendar.getInstance().firstDayOfWeek,
    )
    val activities = ReportMath.activities(report.byType)
    val level1 = ReportMath.lessons(1, 5, progress?.learningPath)
    val level2 = ReportMath.lessons(2, 10, progress?.learningPath)
    val streak = ReportMath.streak(progress?.streak)
    val games = ReportMath.games(progress?.games)
    val sheets = ReportMath.worksheets(progress?.worksheets)
    val practice = if (report.practice.any { it.done > 0 }) report.practice else emptyList()
    val hasLessons = (level1 + level2).any { (it.stars ?: 0) > 0 || it.learn || it.practice || it.read }
    val soFar = buildList {
        if (practice.isNotEmpty()) add(SoFar.PRACTICE)
        if (streak.first > 0 || streak.second > 0) add(SoFar.STREAK)
        if (games.isNotEmpty()) add(SoFar.GAMES)
        if (sheets.isNotEmpty()) add(SoFar.WORKSHEETS)
    }
}

/** The report itself (also drawn, blurred, for a free parent). */
@Composable
private fun ReportPage(report: ParentReport, fromDay: String, toDay: String, step: BarStep, interactive: Boolean, modifier: Modifier) {
    val colors = LocalAbColors.current
    val s = LocalAbScale.current.factor
    val page = remember(report, fromDay, toDay, step) { PageData(report, fromDay, toDay, step) }

    @Composable
    fun card(kind: SoFar, modifier: Modifier) = when (kind) {
        SoFar.PRACTICE -> ReportPracticeCard(page.practice, modifier)
        SoFar.STREAK -> ReportStreakCard(page.streak.first, page.streak.second, modifier)
        SoFar.GAMES -> ReportGamesCard(page.games, modifier)
        SoFar.WORKSHEETS -> ReportWorksheetsCard(page.sheets, modifier)
    }

    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState(), enabled = interactive)
            .padding(vertical = 12.dp * s),
        verticalArrangement = Arrangement.spacedBy(12.dp * s),
    ) {
        ReportTotalsRow(report.summary)

        ReportPair(
            { m ->
                ReportCardShell(stringResource(R.string.report_questions_answered), Icons.Rounded.BarChart, colors.accentGreen, m) {
                    ReportBarsChart(page.bars, ReportChartKind.QUESTIONS, step)
                }
            },
            { m ->
                ReportCardShell(stringResource(R.string.report_time_in_app), Icons.Rounded.AccessTimeFilled, colors.brandSecondary, m) {
                    ReportBarsChart(page.bars, ReportChartKind.MINUTES, step)
                }
            },
        )

        if (page.activities.isNotEmpty()) {
            ReportPair(
                { m -> ReportActivitiesCard(page.activities, m) },
                { m -> ReportNeedsPracticeCard(report.needsPractice, m) },
            )
        }

        if (page.hasLessons) ReportLearningPathCard(page.level1, page.level2)

        // the "so far" cards two by two; an odd last one takes the whole width
        page.soFar.chunked(2).forEach { row ->
            if (row.size == 2) ReportPair({ m -> card(row[0], m) }, { m -> card(row[1], m) })
            else card(row[0], Modifier.fillMaxWidth())
        }
    }
}
