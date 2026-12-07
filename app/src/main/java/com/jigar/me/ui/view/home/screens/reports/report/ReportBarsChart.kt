package com.jigar.me.ui.view.home.screens.reports.report

import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SentimentSatisfied
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.jigar.me.R
import com.jigar.me.ui.view.ab.AbHeroBadge
import com.jigar.me.ui.view.ab.AbShrinkText
import com.jigar.me.ui.view.ab.AbTypography
import com.jigar.me.ui.view.ab.LocalAbColors
import com.jigar.me.ui.view.ab.LocalAbScale
import com.jigar.me.ui.view.ab.LtrIsland
import java.util.Calendar
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/*
 * The parent report's two bar charts: questions per period (right below, wrong on top) and time in the app per period (Free
 * Mode below, the rest on top). Bars have rounded ends, grow in once when the card first shows, and a tap on a bar shows that
 * period's numbers in the legend. The two parts of a bar are split by a small gap, so they read apart without colour too.
 * Charts read left to right in every language. Drawn by hand on a Canvas (no chart library). iOS mirror: ReportBarsChart.swift
 * Owner 2026-12-07: the legend always shows its numbers in brackets ("Right (20)  Wrong (2)") and the card title the total
 * ("Questions answered (22)"): the whole range, or the tapped period.
 */

enum class ReportChartKind { QUESTIONS, MINUTES }

private fun ReportChartKind.low(b: ReportBar) = if (this == ReportChartKind.QUESTIONS) b.right else b.freeMinutes
private fun ReportChartKind.high(b: ReportBar) = if (this == ReportChartKind.QUESTIONS) b.wrong else b.otherMinutes
/** a count ("22") or minutes ("1 h 5 min") */
@Composable
private fun ReportChartKind.text(n: Int) = if (this == ReportChartKind.QUESTIONS) "$n" else ReportNames.durationMinutes(n)

/** A chart card: the total of what the chart shows sits in brackets after the title. */
@Composable
fun ReportChartCard(title: String, icon: ImageVector, tone: Color, bars: List<ReportBar>, kind: ReportChartKind, step: BarStep, modifier: Modifier) {
    var selected by remember(bars) { mutableStateOf<String?>(null) }
    val count = if (bars.none { kind.low(it) + kind.high(it) > 0 }) null else {
        val shown = bars.firstOrNull { it.start == selected }?.let { listOf(it) } ?: bars
        kind.text(shown.sumOf { kind.low(it) + kind.high(it) })
    }
    ReportCardShell(title, icon, tone, modifier, count = count) {
        ReportBarsChart(bars, kind, step, selected, onSelect = { selected = it })
    }
}

@Composable
fun ReportBarsChart(
    bars: List<ReportBar>,
    kind: ReportChartKind,
    step: BarStep,
    selected: String?,
    onSelect: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAbColors.current
    val s = LocalAbScale.current.factor
    val questions = kind == ReportChartKind.QUESTIONS
    val low = { b: ReportBar -> kind.low(b) }
    val high = { b: ReportBar -> kind.high(b) }

    if (bars.all { low(it) + high(it) == 0 }) {
        ReportEmptyLine(modifier = modifier)
        return
    }

    val lowColor = if (questions) colors.accentGreen else colors.brandSecondary
    val highColor = if (questions) colors.danger else colors.accentPurple
    val lowLabel = stringResource(if (questions) R.string.report_right else R.string.ob_feat_free_mode)
    val highLabel = stringResource(if (questions) R.string.report_wrong else R.string.report_other)

    val grow = remember { Animatable(0f) }
    LaunchedEffect(Unit) { grow.animateTo(1f, tween(700, easing = EaseOut)) }

    // the legend's numbers: the tapped period's, else the whole range's
    val picked = bars.firstOrNull { it.start == selected }
    val shown = picked?.let { listOf(it) } ?: bars
    val lowValue = kind.text(shown.sumOf { low(it) })
    val highValue = kind.text(shown.sumOf { high(it) })
    val lowTotal = bars.sumOf { low(it) }
    val highTotal = bars.sumOf { high(it) }
    val summary = if (questions) "$lowLabel $lowTotal, $highLabel $highTotal"
    else "$lowLabel ${ReportNames.durationMinutes(lowTotal)}, $highLabel ${ReportNames.durationMinutes(highTotal)}"

    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp * s)) {
        // the legend with its numbers, and the tapped period's date
        Row(
            Modifier.fillMaxWidth().heightIn(min = 22.dp * s),
            horizontalArrangement = Arrangement.spacedBy(12.dp * s),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // the two items share the room left of the date: a long one gets smaller instead of being cut off
            Row(
                Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(12.dp * s),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LegendItem(lowColor, lowLabel, lowValue, Modifier.weight(1f, fill = false))
                LegendItem(highColor, highLabel, highValue, Modifier.weight(1f, fill = false))
            }
            if (picked != null) {
                val day = ReportNames.day(picked.start)
                if (day != null) {
                    Text(
                        ReportNames.date(day, if (step == BarStep.MONTH) "yMMM" else "dMMM"),
                        style = AbTypography.fixed(12f * s, FontWeight.ExtraBold),
                        color = colors.textPrimary,
                        maxLines = 1,
                        modifier = Modifier.background(colors.surfaceTint, CircleShape).padding(horizontal = 8.dp * s, vertical = 2.dp * s),
                    )
                }
            }
        }
        LtrIsland {
            Plot(
                bars = bars, step = step, low = low, high = high, lowColor = lowColor, highColor = highColor,
                grow = grow.value, selected = selected,
                onTap = { id -> onSelect(if (id == selected) null else id) },
                modifier = Modifier.fillMaxWidth().height(140.dp * s).semantics { contentDescription = summary },
            )
        }
    }
}

@Composable
private fun LegendItem(color: Color, label: String, value: String, modifier: Modifier = Modifier) {
    val colors = LocalAbColors.current
    val s = LocalAbScale.current.factor
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(5.dp * s), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(12.dp * s).background(color, RoundedCornerShape(3.dp * s)))
        // the number keeps its room first; the name gives way when the room is short
        AbShrinkText(
            label, style = AbTypography.fixed(12f * s, FontWeight.Bold), color = colors.textSecondary, minScale = 0.7f,
            modifier = Modifier.weight(1f, fill = false),
        )
        AbShrinkText("($value)", style = AbTypography.fixed(13f * s, FontWeight.ExtraBold), color = colors.textPrimary, minScale = 0.7f)
    }
}

/** The bars, the dashed lines with their numbers on the left, and the dates under the bars. */
@Composable
private fun Plot(
    bars: List<ReportBar>,
    step: BarStep,
    low: (ReportBar) -> Int,
    high: (ReportBar) -> Int,
    lowColor: Color,
    highColor: Color,
    grow: Float,
    selected: String?,
    onTap: (String) -> Unit,
    modifier: Modifier,
) {
    val colors = LocalAbColors.current
    val s = LocalAbScale.current.factor
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val axisStyle = AbTypography.fixed(10f * s, FontWeight.Bold).copy(color = colors.textSecondary)

    val top = max(1, bars.maxOf { low(it) + high(it) })
    val ticks = remember(top) { yTicks(top) }
    val tickLabels = ticks.map { measurer.measure("$it", axisStyle) }
    val xLabels: List<Pair<Int, TextLayoutResult>> = xLabelIndices(bars, step).mapNotNull { i ->
        val day = ReportNames.day(bars[i].start) ?: return@mapNotNull null
        i to measurer.measure(ReportNames.date(day, if (step == BarStep.DAY) "dMMM" else "MMM"), axisStyle)
    }
    val gapPx = with(density) { 4.dp.toPx() }
    val leftAxis = (tickLabels.maxOfOrNull { it.size.width } ?: 0) + gapPx
    val labelHeight = (xLabels.firstOrNull()?.second?.size?.height ?: tickLabels.first().size.height).toFloat()
    val count = bars.size

    Canvas(
        modifier.pointerInput(bars, leftAxis) {
            detectTapGestures { tap ->
                val slot = (size.width - leftAxis) / count
                if (slot <= 0f) return@detectTapGestures
                val i = floor((tap.x - leftAxis) / slot).toInt().coerceIn(0, count - 1)
                onTap(bars[i].start)
            }
        },
    ) {
        val plotTop = labelHeight / 2f
        val plotBottom = size.height - labelHeight - gapPx
        val plotHeight = max(plotBottom - plotTop, 1f)
        val slot = (size.width - leftAxis) / count
        val barWidth = slot * 0.72f
        fun y(v: Float) = plotBottom - v / top * plotHeight

        // dashed lines and their numbers
        val dash = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx() * s, 3.dp.toPx() * s))
        ticks.forEachIndexed { i, tick ->
            val ty = y(tick.toFloat())
            drawLine(colors.outline.copy(alpha = 0.8f), Offset(leftAxis, ty), Offset(size.width, ty), strokeWidth = 1.dp.toPx(), pathEffect = dash)
            val label = tickLabels[i]
            drawText(label, topLeft = Offset(leftAxis - gapPx - label.size.width, ty - label.size.height / 2f))
        }

        // the bars: the lower part, a small gap, the upper part
        val gap = top * 0.025f
        val corner = 3.dp.toPx() * s
        bars.forEachIndexed { i, bar ->
            val lo = low(bar).toFloat()
            val hi = high(bar).toFloat()
            val split = if (lo > 0 && hi > 0) gap / 2f else 0f
            val fade = if (selected == null || selected == bar.start) 1f else 0.35f
            val x = leftAxis + i * slot + (slot - barWidth) / 2f
            fun part(from: Float, to: Float, color: Color) {
                val yTop = y(to)
                val yBottom = y(from)
                val h = yBottom - yTop
                if (h <= 0.5f) return
                val r = min(corner, min(h, barWidth) / 2f)
                drawRoundRect(color.copy(alpha = fade), Offset(x, yTop), Size(barWidth, h), CornerRadius(r, r))
            }
            part(0f, max(lo - split, 0f) * grow, lowColor)
            part((lo + split) * grow, (lo + hi) * grow, highColor)
        }

        // the dates under the bars (a label that would touch the one before is left out)
        var lastRight = -Float.MAX_VALUE
        for ((i, label) in xLabels) {
            val w = label.size.width.toFloat()
            val centre = leftAxis + i * slot + slot / 2f
            val left = (centre - w / 2f).coerceIn(0f, max(size.width - w, 0f))
            if (left < lastRight + gapPx) continue
            drawText(label, topLeft = Offset(left, size.height - labelHeight))
            lastRight = left + w
        }
    }
}

/** 0 and two or three round steps up to [top] ("0, 10, 20"). */
private fun yTicks(top: Int): List<Int> {
    val raw = top / 3.0
    val magnitude = 10.0.pow(floor(log10(max(raw, 1.0))))
    val step = listOf(1.0, 2.0, 2.5, 5.0, 10.0).map { it * magnitude }.first { it >= raw }
    val n = max(1, ceil(step).toInt())
    return (0..top step n).toList()
}

/** Which bars get a date: every 7th / 3rd / day, the first week of each month, or every other month. */
private fun xLabelIndices(bars: List<ReportBar>, step: BarStep): List<Int> = when (step) {
    BarStep.DAY -> {
        val every = if (bars.size > 20) 7 else if (bars.size > 10) 3 else 1
        bars.indices.filter { it % every == 0 }
    }
    BarStep.WEEK -> {
        // a week is named by the month it ends in; the first week of each month gets the name
        val months = bars.map { bar ->
            ReportNames.day(bar.start)?.let { Calendar.getInstance().apply { time = it; add(Calendar.DAY_OF_MONTH, 6) }.get(Calendar.MONTH) }
        }
        bars.indices.filter { i -> i == 0 || months[i] != months[i - 1] }
    }
    BarStep.MONTH -> bars.indices.filter { it % 2 == 0 }
}

/** "No practice in these dates yet. Let's play a round!" with the app's friendly round badge. */
@Composable
fun ReportEmptyLine(modifier: Modifier = Modifier, @StringRes text: Int = R.string.report_no_practice) {
    val colors = LocalAbColors.current
    val s = LocalAbScale.current.factor
    Row(
        modifier.fillMaxWidth().padding(vertical = 8.dp * s),
        horizontalArrangement = Arrangement.spacedBy(10.dp * s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AbHeroBadge(Icons.Rounded.SentimentSatisfied, accent = colors.accentYellow, size = 40.dp * s)
        Text(
            stringResource(text),
            style = AbTypography.fixed(14f * s, FontWeight.ExtraBold),
            color = colors.textSecondary,
            modifier = Modifier.weight(1f),
        )
    }
}
