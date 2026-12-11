package com.jigar.me.ui.view.home.screens.grade_test

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.jigar.me.R
import com.jigar.me.ui.view.ab.AbButton
import com.jigar.me.ui.view.ab.AbFitToSpace
import com.jigar.me.ui.view.ab.AbShrinkText
import com.jigar.me.ui.view.ab.AbSize
import com.jigar.me.ui.view.ab.AbTone
import com.jigar.me.ui.view.ab.AppDirection
import com.jigar.me.ui.view.ab.LocalAbScale
import com.jigar.me.ui.view.ab.LtrIsland
import com.jigar.me.ui.view.ab.abFixedStyle
import com.jigar.me.ui.view.home.screens.levels.rememberConfettiTime
import com.jigar.me.ui.view.home.screens.math_game_zone.common.drawConfetti
import kotlinx.coroutines.delay

/**
 * The result of a finished test: a card in the grade's colour. Pass: confetti, "You passed Grade 3!", stars, a row per part,
 * "Get certificate" and "Back to grades". Not passed: "Almost there!", the rows, and under 8 of 10 "Practise this" (and
 * "Learn it" where the grade has a lesson), "Try again" and "Back to grades".
 */
@Composable
internal fun GradeTestResult(
    gradeN: Int,
    parts: List<GTPart>,
    scores: List<GTScore>,
    onCertificate: () -> Unit,
    onBackToGrades: () -> Unit,
    onTryAgain: () -> Unit,
    onPractise: (Int) -> Unit,
    onLearn: (GTLearn) -> Unit,
) {
    val grade = GradeTestContent.grade(gradeN)
    val s = LocalAbScale.current.factor
    val passed = GradeTestContent.isPass(scores)
    val right = scores.sumOf { it.right }
    val total = scores.sumOf { it.total }
    val stars = GradeTestContent.stars(right, total, passed)
    val gate = rememberTapGate()
    BackHandler { gate.run(onBackToGrades) }

    GTPaletteFor(grade) { Box(Modifier.fillMaxSize()) {
        GTScene(grade, decorate = passed)
        Box(
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.exclude(WindowInsets.ime)).padding(horizontal = 16.dp * s, vertical = 12.dp * s),
            contentAlignment = Alignment.Center,
        ) {
            val shape = RoundedCornerShape(24.dp * s)
            Column(
                Modifier
                    .widthIn(max = 760.dp * s)
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .shadow(12.dp * s, shape, ambientColor = GTInk.copy(alpha = 0.4f), spotColor = GTInk.copy(alpha = 0.4f))
                    .clip(shape)
                    .background(LocalGTPalette.current.card)
                    .border(1.5.dp, LocalGTPalette.current.edge, shape),
            ) {
                // grade strip
                AppDirection {
                    Row(
                        Modifier.fillMaxWidth().background(grade.c()).padding(horizontal = 14.dp * s, vertical = 6.dp * s),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        GTGlyph(22.dp * s, 22.dp * s, 24f) { worldIcon(grade.icon, Color.White) }
                        Spacer(Modifier.width(8.dp * s))
                        AbShrinkText(
                            "${gradeLabel(gradeN)} · ${stringResource(nameRes(gradeN))}", abFixedStyle(16f * s), Color.White,
                            Modifier.weight(1f), minScale = 0.6f,
                        )
                        LtrIsland { Text("$right / $total", style = abFixedStyle(16f * s, tabular = true), color = Color.White, maxLines = 1) }
                    }
                }
                AbFitToSpace(Modifier.fillMaxWidth().weight(1f), alignment = Alignment.Center, stretchWidth = true) {
                    AppDirection {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 14.dp * s, vertical = 10.dp * s),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp * s),
                        ) {
                            // the headline: medal + stars, or the target
                            Column(Modifier.weight(0.4f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp * s)) {
                                if (passed) {
                                    GTGlyph(56.dp * s, 60.dp * s, 24f) { medal() }
                                    AbShrinkText(
                                        stringResource(R.string.grade_test_passed, gradeLabel(gradeN)), abFixedStyle(22f * s), LocalGTPalette.current.ink,
                                        Modifier.fillMaxWidth(), minScale = 0.6f, maxLines = 2, textAlign = TextAlign.Center,
                                    )
                                    GTStarsRow(stars, 34f * s)
                                } else {
                                    Box(Modifier.size(58.dp * s).background(Color(0xFFFFF1E0), RoundedCornerShape(50)), contentAlignment = Alignment.Center) {
                                        GTGlyph(40.dp * s, 40.dp * s, 14f) { target(Color(0xFFF57C00)) }
                                    }
                                    AbShrinkText(
                                        stringResource(R.string.grade_test_almost), abFixedStyle(22f * s), LocalGTPalette.current.ink,
                                        Modifier.fillMaxWidth(), minScale = 0.6f, textAlign = TextAlign.Center,
                                    )
                                    AbShrinkText(
                                        stringResource(R.string.grade_test_not_yet), abFixedStyle(14f * s, FontWeight.Bold), LocalGTPalette.current.ink2,
                                        Modifier.fillMaxWidth(), minScale = 0.6f, maxLines = 2, textAlign = TextAlign.Center,
                                    )
                                }
                            }
                            // a row per part
                            Column(Modifier.weight(0.6f), verticalArrangement = Arrangement.spacedBy(6.dp * s)) {
                                parts.forEachIndexed { i, part ->
                                    val score = scores.getOrElse(i) { GTScore(0, part.questions.size) }
                                    GTPartRow(
                                        gradeN, i, part, score, showHelp = !passed,
                                        onPractise = { gate.run { onPractise(i) } },
                                        onLearn = { link -> gate.run { onLearn(link) } },
                                    )
                                }
                            }
                        }
                    }
                }
                AppDirection {
                    Row(
                        Modifier.fillMaxWidth().padding(start = 14.dp * s, end = 14.dp * s, bottom = 12.dp * s),
                        horizontalArrangement = Arrangement.spacedBy(10.dp * s, Alignment.CenterHorizontally),
                    ) {
                        AbButton(stringResource(R.string.grade_test_back_to_grades), tone = if (LocalGTPalette.current.night) AbTone.Secondary else AbTone.Ghost, size = AbSize.Medium) { gate.run(onBackToGrades) }
                        if (passed) {
                            AbButton(stringResource(R.string.grade_test_get_certificate), tone = AbTone.Success, size = AbSize.Medium) { gate.run(onCertificate) }
                        } else {
                            AbButton(stringResource(R.string.grade_test_try_again), tone = AbTone.Success, size = AbSize.Medium) { gate.run(onTryAgain) }
                        }
                    }
                }
            }
        }
        if (passed) {
            val t = rememberConfettiTime()
            Canvas(Modifier.fillMaxSize()) { drawConfetti(t, size.width, size.height) }
        }
    } }
}

/** Three stars that pop in one after the other; [count] of them gold. */
@Composable
internal fun GTStarsRow(count: Int, sizePx: Float) {
    Row(horizontalArrangement = Arrangement.spacedBy((sizePx * 0.15f).dp), verticalAlignment = Alignment.Bottom) {
        repeat(3) { i ->
            val pop = remember { Animatable(0f) }
            LaunchedEffect(Unit) { delay(300L + 220L * i); pop.animateTo(1f, tween(380, easing = FastOutSlowInEasing)) }
            val big = if (i == 1) 1.25f else 1f
            Box(
                Modifier
                    .size((sizePx * big).dp)
                    .graphicsLayer { val sc = 0.3f + 0.7f * pop.value; scaleX = sc; scaleY = sc; alpha = pop.value; rotationZ = (i - 1) * 12f },
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    val r = size.minDimension / 2f
                    star(Offset(r, r), r, if (count > i) GTGold else GTStarOff)
                }
            }
        }
    }
}

/** A part's row: icon, name, "9 / 10" and a bar (green when passed, red under 8); on a fail Practise this / Learn it. */
@Composable
private fun GTPartRow(
    gradeN: Int,
    index: Int,
    part: GTPart,
    score: GTScore,
    showHelp: Boolean,
    onPractise: () -> Unit,
    onLearn: (GTLearn) -> Unit,
) {
    val s = LocalAbScale.current.factor
    val style = part.spec.kind.style()
    val ok = GradeTestContent.partPassed(score)
    val barColor = if (ok) GTGreen else GTRed
    Row(
        Modifier.fillMaxWidth().background(LocalGTPalette.current.wash(style.color, style.tint), RoundedCornerShape(14.dp * s)).padding(horizontal = 8.dp * s, vertical = 5.dp * s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(26.dp * s).background(style.color, RoundedCornerShape(50)), contentAlignment = Alignment.Center) {
            GTGlyph(17.dp * s, 17.dp * s, 24f) { partGlyph(part.spec.kind) }
        }
        Spacer(Modifier.width(8.dp * s))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AbShrinkText(stringResource(style.name), abFixedStyle(14f * s), LocalGTPalette.current.ink, Modifier.weight(1f), minScale = 0.6f)
                LtrIsland {
                    Text("${score.right} / ${score.total}", style = abFixedStyle(14f * s, tabular = true), color = if (ok) GTGreenEdge else GTRed, maxLines = 1)
                }
            }
            Spacer(Modifier.height(3.dp * s))
            Box(Modifier.fillMaxWidth().height(7.dp * s).background(LocalGTPalette.current.track, RoundedCornerShape(50))) {
                Box(
                    Modifier
                        .fillMaxWidth(if (score.total == 0) 0f else score.right.toFloat() / score.total)
                        .height(7.dp * s)
                        .background(barColor, RoundedCornerShape(50)),
                )
            }
        }
        if (showHelp && !ok) {
            Spacer(Modifier.width(8.dp * s))
            AbButton(stringResource(R.string.grade_test_practise_this), tone = AbTone.Primary, size = AbSize.Compact, onClick = onPractise)
            val link = GradeTestContent.learnLink(gradeN, part.spec.kind)
            if (link != null) {
                Spacer(Modifier.width(6.dp * s))
                AbButton(stringResource(R.string.grade_test_learn_it), tone = AbTone.Purple, size = AbSize.Compact) { onLearn(link) }
            }
        }
    }
}
