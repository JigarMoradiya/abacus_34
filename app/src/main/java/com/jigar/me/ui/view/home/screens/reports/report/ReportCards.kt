package com.jigar.me.ui.view.home.screens.reports.report

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Help
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.jigar.me.R
import com.jigar.me.ui.view.ab.AB_SF_TO_VECTOR
import com.jigar.me.ui.view.ab.AbBeadStars
import com.jigar.me.ui.view.ab.AbChip
import com.jigar.me.ui.view.ab.AbHeroBadge
import com.jigar.me.ui.view.ab.AbShapes
import com.jigar.me.ui.view.ab.AbShrinkText
import com.jigar.me.ui.view.ab.AbTypography
import com.jigar.me.ui.view.ab.LocalAbColors
import com.jigar.me.ui.view.ab.LocalAbScale
import com.jigar.me.ui.view.ab.LtrIsland
import com.jigar.me.ui.view.ab.abBlended
import com.jigar.me.ui.view.ab.abChunkyFace
import com.jigar.me.ui.view.ab.abDarkened
import com.jigar.me.ui.view.home.screens.worksheets.WSCard
import com.jigar.me.ui.view.home.screens.worksheets.accent
import com.jigar.me.ui.view.home.screens.worksheets.symbol
import com.jigar.me.ui.view.home.screens.worksheets.titleRes
import java.util.Locale

/*
 * The cards of the parent report (History > Report). Same look as the History cards: a round coloured badge, heavy rounded
 * type, a white face with a coloured edge and the pressed-down shadow. Each activity keeps its History card colour.
 * iOS mirror: ReportCards.swift
 */

/**
 * The frame of a report card: badge, title (with an optional "(count)" after it), an optional "So far" chip (not dated: the
 * latest state), then the content.
 */
@Composable
fun ReportCardShell(
    title: String,
    icon: ImageVector,
    tone: Color,
    modifier: Modifier = Modifier,
    soFar: Boolean = false,
    count: String? = null,
    /** a small line under the title that says what the card shows */
    hint: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LocalAbColors.current
    val s = LocalAbScale.current.factor
    val shape = RoundedCornerShape(AbShapes.lg * s)
    Column(
        modifier
            .fillMaxWidth()
            .abChunkyFace(
                face = colors.bgSecondary.copy(alpha = if (colors.isDark) 0.97f else 0.95f),
                edge = tone.abDarkened(0.25f).copy(alpha = 0.55f), stroke = null,
                cornerRadius = AbShapes.lg * s, edgeHeight = 4.dp * s,
            )
            .border(2.5.dp, tone.copy(alpha = if (colors.isDark) 0.7f else 0.45f), shape)
            .padding(14.dp * s),
        verticalArrangement = Arrangement.spacedBy(10.dp * s),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp * s)) {
            AbHeroBadge(icon, accent = tone, size = 34.dp * s)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp * s)) {
                AbShrinkText(
                    if (count != null) "$title ($count)" else title,
                    style = AbTypography.fixed(18f * s, FontWeight.ExtraBold), color = colors.textPrimary,
                    minScale = 0.7f, modifier = Modifier.fillMaxWidth(),
                )
                if (hint != null) Text(hint, style = AbTypography.fixed(12f * s, FontWeight.Bold), color = colors.textSecondary)
            }
            if (soFar) AbChip(stringResource(R.string.report_so_far), face = tone, icon = Icons.Rounded.History)
        }
        content()
    }
}

/** Two cards side by side, the same height. */
@Composable
fun ReportPair(first: @Composable (Modifier) -> Unit, second: @Composable (Modifier) -> Unit) {
    val s = LocalAbScale.current.factor
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp * s)) {
        first(Modifier.weight(1f).fillMaxHeight())
        second(Modifier.weight(1f).fillMaxHeight())
    }
}

// --- 1. Totals

/**
 * One of the five totals: a badge beside a big number (with an optional small "84 of 92" after it) and a short label under it.
 * Kept low (owner 2026-12-07: the row took too much height).
 */
@Composable
private fun ReportTotalTile(icon: ImageVector, tone: Color, value: String, label: String, detail: String?, modifier: Modifier) {
    val colors = LocalAbColors.current
    val s = LocalAbScale.current.factor
    val shape = RoundedCornerShape(AbShapes.md * s)
    Row(
        modifier
            .abChunkyFace(
                face = colors.bgSecondary.copy(alpha = if (colors.isDark) 0.97f else 0.95f),
                edge = tone.abDarkened(0.25f).copy(alpha = 0.5f), stroke = null,
                cornerRadius = AbShapes.md * s, edgeHeight = 3.dp * s,
            )
            .background(tone.copy(alpha = if (colors.isDark) 0.16f else 0.08f), shape)
            .border(2.dp, tone.copy(alpha = if (colors.isDark) 0.7f else 0.45f), shape)
            .padding(horizontal = 8.dp * s, vertical = 6.dp * s),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp * s),
    ) {
        AbHeroBadge(icon, accent = tone, size = 26.dp * s)
        // the label sits close under the number: the font's tall lines left a big gap (owner 2026-12-07)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy((-4).dp * s)) {
            // the small "28 of 67" / "10:43 AM" is centred on the big number (owner 2026-12-07)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp * s)) {
                // the big number is measured first (as on the iPhone): the small line after it gives way when the room is short
                AbShrinkText(
                    value, style = AbTypography.fixed(19f * s, FontWeight.ExtraBold), color = colors.textPrimary, minScale = 0.6f,
                )
                if (detail != null) {
                    AbShrinkText(
                        detail, style = AbTypography.fixed(10f * s, FontWeight.Bold), color = colors.textSecondary, minScale = 0.7f,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
            }
            AbShrinkText(label, style = AbTypography.fixed(11f * s, FontWeight.Bold), color = colors.textSecondary, minScale = 0.7f)
        }
    }
}

@Composable
fun ReportTotalsRow(summary: ReportSummary) {
    val colors = LocalAbColors.current
    val s = LocalAbScale.current.factor
    val percent = ReportMath.accuracy(summary.rightAnswers, summary.questions)
    val last = ReportNames.instant(summary.lastAt)
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp * s)) {
        val tile = Modifier.weight(1f).fillMaxHeight()
        ReportTotalTile(Icons.Rounded.CalendarMonth, colors.brandSecondary, "${summary.activeDays}", stringResource(R.string.report_days_practised), null, tile)
        ReportTotalTile(Icons.AutoMirrored.Rounded.Help, colors.accentPurple, "${summary.questions}", stringResource(R.string.report_questions), null, tile)
        ReportTotalTile(
            Icons.Rounded.TrackChanges, colors.accentGreen, percent?.let { "$it%" } ?: "–", stringResource(R.string.report_right_answers),
            if (summary.questions > 0) stringResource(R.string.report_x_of_y, summary.rightAnswers, summary.questions) else null, tile,
        )
        ReportTotalTile(Icons.Rounded.Timer, colors.accentOrange, ReportNames.duration(summary.seconds), stringResource(R.string.report_practice_time), null, tile)
        ReportTotalTile(
            Icons.Rounded.History, colors.accentPink, last?.let { ReportNames.date(it, "dMMM") } ?: "–", stringResource(R.string.report_last_activity),
            last?.let { ReportNames.date(it, "jmm") }, tile,
        )
    }
}

// --- small shared pieces

/** A thin rounded bar for a right %. */
@Composable
fun ReportMeter(percent: Int, tone: Color) {
    val colors = LocalAbColors.current
    val s = LocalAbScale.current.factor
    LtrIsland {
        Box(Modifier.fillMaxWidth().height(7.dp * s).background(colors.surfaceTint, CircleShape)) {
            Box(
                Modifier.widthIn(min = 6.dp * s).fillMaxWidth(percent.coerceIn(0, 100) / 100f).fillMaxHeight()
                    .background(tone, CircleShape),
            )
        }
    }
}

/** A done / not done mark with its word ("Learn", "Practice", "Read"): a green round tick, or an empty ring. */
@Composable
private fun ReportTick(done: Boolean, label: String) {
    val colors = LocalAbColors.current
    val s = LocalAbScale.current.factor
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp * s), verticalAlignment = Alignment.CenterVertically) {
        Icon(
            if (done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, null,
            Modifier.size((13f * AB_SF_TO_VECTOR).dp * s), tint = if (done) colors.accentGreen else colors.outline,
        )
        AbShrinkText(
            label, style = AbTypography.fixed(10f * s, FontWeight.Bold),
            color = if (done) colors.textPrimary else colors.textSecondary, minScale = 0.7f,
        )
    }
}

/** A line of small grey details ("3 rounds · 40 questions · 12 min"). */
@Composable
private fun ReportDetails(text: String) {
    val colors = LocalAbColors.current
    val s = LocalAbScale.current.factor
    AbShrinkText(text, style = AbTypography.fixed(11f * s, FontWeight.Bold), color = colors.textSecondary, minScale = 0.7f)
}

// --- 4. By activity

@Composable
fun ReportActivitiesCard(rows: List<ActivityRow>, modifier: Modifier = Modifier) {
    val colors = LocalAbColors.current
    val s = LocalAbScale.current.factor
    ReportCardShell(stringResource(R.string.report_by_activity), Icons.Rounded.GridView, colors.brandPrimary, modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp * s)) {
            rows.forEach { row ->
                val percent = ReportMath.accuracy(row.rightAnswers, row.questions)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp * s)) {
                    AbHeroBadge(row.activity.icon, accent = row.activity.tone, size = 30.dp * s)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp * s)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AbShrinkText(
                                stringResource(row.activity.titleRes), style = AbTypography.fixed(15f * s, FontWeight.ExtraBold),
                                color = colors.textPrimary, minScale = 0.7f, modifier = Modifier.weight(1f),
                            )
                            Text(percent?.let { "$it%" } ?: "–", style = AbTypography.fixed(16f * s, FontWeight.ExtraBold), color = colors.textPrimary, maxLines = 1)
                        }
                        ReportMeter(percent ?: 0, row.activity.tone)
                        ReportDetails(
                            // no time recorded (Custom Challenge is not timed: its pace is set by its settings and the voice; Level 4 Drill / Flashcards): no "0 min"
                            listOfNotNull(
                                pluralStringResource(R.plurals.report_rounds, row.sessions, row.sessions),
                                pluralStringResource(R.plurals.report_questions_count, row.questions, row.questions),
                                ReportNames.duration(row.seconds).takeIf { row.seconds > 0 },
                            ).joinToString(" · "),
                        )
                    }
                }
            }
        }
    }
}

// --- 5. Needs practice

@Composable
fun ReportNeedsPracticeCard(topics: List<ReportTopicRow>, modifier: Modifier = Modifier, enough: Boolean = false) {
    val colors = LocalAbColors.current
    val s = LocalAbScale.current.factor
    ReportCardShell(
        stringResource(R.string.report_needs_practice), Icons.Rounded.Lightbulb, colors.accentYellow.abDarkened(0.1f), modifier,
        hint = stringResource(R.string.report_needs_practice_hint),
    ) {
        if (topics.isEmpty()) {
            ReportEmptyLine(text = ReportMath.needsPracticeEmptyText(enough))
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp * s)) {
                topics.forEach { topic ->
                    val activity = ReportActivity.from(topic.type)
                    val tone = activity?.tone ?: colors.brandPrimary
                    val percent = ReportMath.accuracy(topic.rightAnswers, topic.questions) ?: 0
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp * s)) {
                        AbHeroBadge(activity?.icon ?: Icons.Rounded.Star, accent = tone, size = 26.dp * s)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp * s)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                AbShrinkText(
                                    ReportNames.topic(topic), style = AbTypography.fixed(14f * s, FontWeight.ExtraBold),
                                    color = colors.textPrimary, minScale = 0.8f, maxLines = 2, modifier = Modifier.weight(1f),
                                )
                                Text("$percent%", style = AbTypography.fixed(15f * s, FontWeight.ExtraBold), color = colors.textPrimary, maxLines = 1)
                            }
                            ReportMeter(percent, tone)
                            val kind = activity?.let { stringResource(it.titleRes) } ?: ""
                            ReportDetails(kind + " · " + pluralStringResource(R.plurals.report_questions_count, topic.questions, topic.questions))
                        }
                    }
                }
            }
        }
    }
}

// --- 6. Learning path (so far)

@Composable
fun ReportLearningPathCard(level1: List<ReportLesson>, level2: List<ReportLesson>) {
    val colors = LocalAbColors.current
    val s = LocalAbScale.current.factor
    ReportCardShell(stringResource(R.string.ob_feat_path), Icons.Rounded.Star, colors.accentYellow.abDarkened(0.1f), soFar = true) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp * s)) {
            LessonSection(1, level1, colors.accentGreen)
            LessonSection(2, level2, colors.brandSecondary)
        }
    }
}

@Composable
private fun LessonSection(level: Int, lessons: List<ReportLesson>, tone: Color) {
    val colors = LocalAbColors.current
    val s = LocalAbScale.current.factor
    Column(verticalArrangement = Arrangement.spacedBy(6.dp * s)) {
        Text(
            stringResource(R.string.practice_level_label, level), style = AbTypography.fixed(14f * s, FontWeight.ExtraBold),
            color = tone.abDarkened(if (colors.isDark) 0f else 0.2f),
        )
        // five tiles a row, every tile of a row as tall as the tallest
        lessons.chunked(5).forEach { row ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp * s)) {
                row.forEach { LessonTile(level, it, tone, Modifier.weight(1f).fillMaxHeight()) }
                repeat(5 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun LessonTile(level: Int, lesson: ReportLesson, tone: Color, modifier: Modifier) {
    val colors = LocalAbColors.current
    val s = LocalAbScale.current.factor
    val shape = RoundedCornerShape(AbShapes.sm * s)
    val readOnly = level == 2 && lesson.number == 5     // Level 2 chapter 5 is read, not played
    Column(
        modifier
            .background(tone.copy(alpha = if (colors.isDark) 0.16f else 0.08f), shape)
            .border(1.5.dp, tone.copy(alpha = 0.35f), shape)
            .padding(7.dp * s),
        verticalArrangement = Arrangement.spacedBy(5.dp * s),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp * s)) {
            Box(Modifier.size(20.dp * s).background(tone, CircleShape), contentAlignment = Alignment.Center) {
                Text("${lesson.number}", style = AbTypography.fixed(12f * s, FontWeight.ExtraBold), color = Color.White, maxLines = 1)
            }
            AbShrinkText(
                ReportNames.lesson(level, lesson.number), style = AbTypography.fixed(11f * s, FontWeight.ExtraBold),
                color = colors.textPrimary, minScale = 0.75f, maxLines = 2, modifier = Modifier.weight(1f).heightIn(min = 28.dp * s),
            )
        }
        if (readOnly) {
            ReportTick(lesson.read, stringResource(R.string.report_read))
        } else {
            AbBeadStars(earned = lesson.stars ?: 0, total = 3, sizeFactor = 0.3f)
            ReportTick(lesson.learn, stringResource(R.string.l1_phase_learn))
            ReportTick(lesson.practice, stringResource(R.string.l1_phase_practice))
        }
    }
}

// --- 7. Abacus Practice (so far)

@Composable
fun ReportPracticeCard(levels: List<ReportPracticeLevel>, modifier: Modifier = Modifier) {
    val colors = LocalAbColors.current
    val s = LocalAbScale.current.factor
    val tone = ReportActivity.PRACTICE.tone
    ReportCardShell(stringResource(R.string.menu_practice_title), ReportActivity.PRACTICE.icon, tone, modifier, soFar = true) {
        // every bar ends at the same place: the count keeps the room of the widest one ("20/20")
        val widest = levels.maxOfOrNull { maxOf(it.sets, 1) } ?: 1
        // two columns, filled row by row (owner 2026-12-07): Level 1 | Level 2, Level 3 | Level 4 ... A last level alone
        // keeps half the width, so its bar is as long as the others. A thin line in the card's colour runs down the middle
        // of the gap between the columns (owner: "between 2 column we need some separator").
        val line = tone.copy(alpha = if (colors.isDark) 0.45f else 0.3f)
        Column(
            Modifier.drawBehind {
                val x = size.width / 2
                drawLine(line, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1.5.dp.toPx() * s, cap = StrokeCap.Round)
            },
            verticalArrangement = Arrangement.spacedBy(8.dp * s),
        ) {
            levels.chunked(2).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(28.dp * s)) {
                    row.forEach { level ->
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp * s)) {
                            AbShrinkText(
                                ReportNames.practiceLevel(level.name), style = AbTypography.fixed(14f * s, FontWeight.ExtraBold),
                                color = colors.textPrimary, minScale = 0.8f,
                            )
                            ReportSetsBar(level.done, level.sets, tone, widest)
                        }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

/**
 * Sets done of a practice level: the kit's progress bar look (rounded track, glossy fill, "5/20"). Drawn here because the kit
 * bar cannot be measured inside two cards of the same height.
 */
@Composable
private fun ReportSetsBar(filled: Int, total: Int, accent: Color, widest: Int = total) {
    val colors = LocalAbColors.current
    val s = LocalAbScale.current.factor
    val count = maxOf(total, 1)
    val lit = filled.coerceIn(0, count)
    val h = 16.dp * s
    LtrIsland {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp * s), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.weight(1f).height(h)
                    .background(colors.bgSecondary.copy(alpha = if (colors.isDark) 0.6f else 0.92f), CircleShape)
                    .border(2.dp, colors.outline, CircleShape),
            ) {
                Box(
                    Modifier.widthIn(min = h).fillMaxWidth(lit.toFloat() / count).fillMaxHeight()
                        .background(Brush.verticalGradient(listOf(accent.abBlended(Color.White, 0.3f), accent)), CircleShape),
                ) {
                    Box(
                        Modifier.align(Alignment.TopCenter).padding(top = h * 0.16f, start = h * 0.4f, end = h * 0.4f)
                            .fillMaxHeight(0.2f).fillMaxWidth()
                            .background(Color.White.copy(alpha = 0.45f), CircleShape),
                    )
                }
            }
            val style = AbTypography.fixed(15f * s, FontWeight.ExtraBold, tabular = true)
            Box(contentAlignment = Alignment.CenterEnd) {
                // the widest count, unseen, keeps the room
                Text("$widest/$widest", style = style, color = Color.Transparent, maxLines = 1)
                Text("$lit/$count", style = style, color = colors.textPrimary, maxLines = 1)
            }
        }
    }
}

// --- 8. Streak (so far)

@Composable
fun ReportStreakCard(current: Int, best: Int, modifier: Modifier = Modifier) {
    val colors = LocalAbColors.current
    val s = LocalAbScale.current.factor
    ReportCardShell(stringResource(R.string.home_week_streak), Icons.Rounded.LocalFireDepartment, colors.accentOrange, modifier, soFar = true) {
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp * s)) {
            StreakBlock(Icons.Rounded.LocalFireDepartment, colors.accentOrange, current, stringResource(R.string.report_current_streak), Modifier.weight(1f).fillMaxHeight())
            StreakBlock(Icons.Rounded.EmojiEvents, colors.accentYellow.abDarkened(0.1f), best, stringResource(R.string.report_best_streak), Modifier.weight(1f).fillMaxHeight())
        }
    }
}

@Composable
private fun StreakBlock(icon: ImageVector, tone: Color, days: Int, label: String, modifier: Modifier) {
    val colors = LocalAbColors.current
    val s = LocalAbScale.current.factor
    Column(
        modifier
            .background(tone.copy(alpha = if (colors.isDark) 0.18f else 0.1f), RoundedCornerShape(AbShapes.sm * s))
            .padding(8.dp * s),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp * s),
    ) {
        Icon(icon, null, Modifier.size((26f * AB_SF_TO_VECTOR).dp * s), tint = tone)
        AbShrinkText(
            pluralStringResource(R.plurals.notif_weekly_days, days, days), style = AbTypography.fixed(20f * s, FontWeight.ExtraBold),
            color = colors.textPrimary, minScale = 0.7f, textAlign = TextAlign.Center,
        )
        AbShrinkText(label, style = AbTypography.fixed(11f * s, FontWeight.Bold), color = colors.textSecondary, minScale = 0.7f, textAlign = TextAlign.Center)
    }
}

// --- 9. Game Zone (so far)

@Composable
fun ReportGamesCard(games: List<ReportGame>, modifier: Modifier = Modifier) {
    val colors = LocalAbColors.current
    val s = LocalAbScale.current.factor
    // pink: blue is the By activity card (owner 2026-12-07)
    ReportCardShell(stringResource(R.string.math_game_zone), Icons.Rounded.SportsEsports, colors.accentPink, modifier, soFar = true) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp * s)) {
            games.forEach { game ->
                Column(verticalArrangement = Arrangement.spacedBy(1.dp * s)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp * s)) {
                        AbShrinkText(
                            ReportNames.game(game.id), style = AbTypography.fixed(14f * s, FontWeight.ExtraBold),
                            color = colors.textPrimary, minScale = 0.75f, modifier = Modifier.weight(1f),
                        )
                        game.best?.let { best ->
                            Text(
                                stringResource(R.string.report_best, bestText(best)),
                                style = AbTypography.fixed(12f * s, FontWeight.ExtraBold),
                                color = colors.textPrimary,
                                maxLines = 1,
                                modifier = Modifier
                                    .background(colors.accentYellow.copy(alpha = if (colors.isDark) 0.3f else 0.25f), CircleShape)
                                    .padding(horizontal = 8.dp * s, vertical = 1.dp * s),
                            )
                        }
                    }
                    val parts = mutableListOf<String>()
                    if (game.opened > 0) parts += pluralStringResource(R.plurals.report_played_times, game.opened, game.opened)
                    ReportNames.day(game.lastOpened)?.let { parts += stringResource(R.string.report_last_played, ReportNames.date(it, "dMMM")) }
                    if (parts.isNotEmpty()) ReportDetails(parts.joinToString(" · "))
                }
            }
        }
    }
}

private fun bestText(best: GameBest): String = when (best) {
    is GameBest.Score -> "${best.value}"
    is GameBest.Time -> String.format(Locale.US, "%d:%02d", best.seconds / 60, best.seconds % 60)
    is GameBest.Stars -> "${best.count} ★"
    is GameBest.Solved -> "${best.count} ✓"
}

// --- 10. Worksheets (so far)

@Composable
fun ReportWorksheetsCard(sheets: List<ReportWorksheet>, modifier: Modifier = Modifier) {
    val colors = LocalAbColors.current
    val s = LocalAbScale.current.factor
    ReportCardShell(stringResource(R.string.ws_title), Icons.Rounded.Print, colors.accentGreen, modifier, soFar = true) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp * s)) {
            sheets.forEach { sheet ->
                val card = WSCard.entries.firstOrNull { it.raw == sheet.card }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp * s)) {
                    LtrIsland {
                        Box(
                            Modifier.size(34.dp * s, 30.dp * s).background(card?.accent ?: colors.accentGreen, RoundedCornerShape(9.dp * s)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(card?.symbol ?: "•", style = AbTypography.fixed(15f * s, FontWeight.ExtraBold), color = Color.White, maxLines = 1, softWrap = false)
                        }
                    }
                    Column(Modifier.weight(1f)) {
                        AbShrinkText(
                            card?.let { stringResource(it.titleRes) } ?: sheet.card, style = AbTypography.fixed(14f * s, FontWeight.ExtraBold),
                            color = colors.textPrimary, minScale = 0.75f,
                        )
                        val parts = mutableListOf(pluralStringResource(R.plurals.report_sheets, sheet.count, sheet.count))
                        ReportNames.day(sheet.day)?.let { parts += ReportNames.date(it, "dMMM") }
                        ReportDetails(parts.joinToString(" · "))
                    }
                }
            }
        }
    }
}
