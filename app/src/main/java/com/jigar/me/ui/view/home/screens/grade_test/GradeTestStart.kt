package com.jigar.me.ui.view.home.screens.grade_test

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material.icons.rounded.HowToReg
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.jigar.me.R
import com.jigar.me.ui.jetpack.utils.AudioPlayerManager
import com.jigar.me.ui.view.ab.AbShrinkText
import com.jigar.me.ui.view.ab.AppDirection
import com.jigar.me.ui.view.ab.LtrIsland
import com.jigar.me.ui.view.ab.abFullScreenScrim
import com.jigar.me.ui.view.home.screens.worksheets.WorksheetRng
import kotlinx.coroutines.delay

/**
 * The start screen of a grade (mockups/start.html): the world, a title pill, Free / Premium, the girl peeking from the left
 * of the white card with her speech bubble, the parts of the test, the rules, "Practice first" and "Let's go!".
 */
@Composable
internal fun GradeTestStart(
    gradeN: Int,
    onBack: () -> Unit,
    onPractice: () -> Unit,
    onGo: () -> Unit,
) {
    val grade = GradeTestContent.grade(gradeN)
    GTPaletteFor(grade) { Box(Modifier.fillMaxSize()) {
        GTScene(grade, decorate = false)
        GTDesignFrame(Modifier.fillMaxSize()) {
            val u = LocalGTUnits.current
            // the girl, bubble and card in their own left-to-right box: as direct children of the frame they were placed from its
            // right edge in Arabic and their offsets then pushed them off screen (2026-12-10, Xiaomi)
            LtrIsland { Box(Modifier.fillMaxSize()) {
                // the speech bubble over the girl, bobbing
                val loop = rememberInfiniteTransition(label = "gtBubble")
                val bob by loop.animateFloat(0f, 1f, infiniteRepeatable(tween(1300, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "gtBob")
                // The bubble (owner 2026-12-10): violet, not white; only as wide as its words; a real curved tail that is part of
                // the bubble's outline (so the shadow follows it), leaning right towards the girl's head. Both lines sit on fixed
                // baselines, so the font's tall line box adds no gap between them.
                val bubble1 = stringResource(R.string.grade_test_bubble_1)
                val bubble2 = stringResource(R.string.grade_test_bubble_2)
                val bubbleStyle1 = u.text(12f)
                val bubbleStyle2 = u.text(10.5f, FontWeight.SemiBold)
                val measurer = rememberTextMeasurer()
                val wordsW = with(LocalDensity.current) {
                    maxOf(measurer.measure(bubble1, bubbleStyle1, maxLines = 1).size.width, measurer.measure(bubble2, bubbleStyle2, maxLines = 1).size.width).toDp()
                }
                val bubbleW = (wordsW + u.d(22f)).coerceIn(u.d(76f), u.d(124f))
                val bubbleShape = GTBubbleShape(u.d(13f), u.d(14f), u.d(9f), 0.64f)
                Box(
                    Modifier
                        .offset(u.d(82f) - bubbleW / 2, u.d(56f))
                        .size(bubbleW, u.d(41f))
                        .graphicsLayer { translationY = -4f * u.k * density * bob; rotationZ = -2f + 4f * bob }
                        .shadow(u.d(4f), bubbleShape)
                        .background(GTPurple, bubbleShape)
                        .padding(horizontal = u.d(8f)),
                ) {
                    AbShrinkText(bubble1, bubbleStyle1, Color.White, Modifier.fillMaxWidth().gtBaseline(u.d(14f)), minScale = 0.6f, textAlign = TextAlign.Center)
                    AbShrinkText(
                        bubble2, bubbleStyle2, Color.White.copy(alpha = 0.88f),
                        Modifier.fillMaxWidth().gtBaseline(u.d(26f)), minScale = 0.6f, textAlign = TextAlign.Center,
                    )
                }
                // the girl: her right edge on the card's left edge, her bottom above the card's round corner
                Image(
                    painterResource(R.drawable.ic_girl_abacus_left), null,
                    Modifier.offset(u.d(57.33f), u.d(96f)).size(u.d(92.67f), u.d(150f)), contentScale = ContentScale.FillBounds,
                )
                // the white card
                Column(
                    Modifier
                        .offset(u.d(150f), u.d(52f))
                        .size(u.d(462f), u.d(210f))
                        .shadow(u.d(12f), RoundedCornerShape(u.d(22f)), ambientColor = GTInk.copy(alpha = 0.4f), spotColor = GTInk.copy(alpha = 0.4f))
                        .background(LocalGTPalette.current.card, RoundedCornerShape(u.d(22f)))
                        .border(u.d(1.5f), LocalGTPalette.current.edge, RoundedCornerShape(u.d(22f)))
                        .padding(start = u.d(12f), end = u.d(12f), top = u.d(10f), bottom = u.d(10f)),
                ) {
                    AppDirection {
                        // On baselines 19 and 18 (measured on the Xiaomi), so the middles of the two lines' letters meet (owner 2026-12-10: "text alignment
                        // make center of Your test"; centring the font's tall line boxes left the small line 3 units high)
                        Row(Modifier.fillMaxWidth().height(u.d(24f)), verticalAlignment = Alignment.Top) {
                            Text(
                                stringResource(R.string.grade_test_your_test), style = u.text(18f), color = LocalGTPalette.current.ink, maxLines = 1,
                                modifier = Modifier.gtBaseline(u.d(19f)),
                            )
                            Spacer(Modifier.width(u.d(8f)))
                            AbShrinkText(
                                stringResource(R.string.grade_test_sub, partsText(grade.parts.size), grade.minutes), u.text(12f, FontWeight.Bold), LocalGTPalette.current.ink2,
                                Modifier.weight(1f).gtBaseline(u.d(18f)), minScale = 0.6f,
                            )
                        }
                    }
                    // Arabic: part 1 on the right, like the rules and buttons; each tile's own inside (its sum) stays left to right
                    val rtl = androidx.compose.ui.platform.LocalConfiguration.current.layoutDirection == android.view.View.LAYOUT_DIRECTION_RTL
                    Row(Modifier.fillMaxWidth().padding(top = u.d(4f)).height(u.d(96f)), horizontalArrangement = Arrangement.spacedBy(u.d(6f))) {
                        for (i in if (rtl) grade.parts.indices.reversed() else grade.parts.indices) {
                            GTPartTile(grade, i, grade.parts[i], Modifier.weight(1f).fillMaxHeight())
                        }
                    }
                    AppDirection {
                        Row(Modifier.fillMaxWidth().padding(top = u.d(8f)).height(u.d(18f)), horizontalArrangement = Arrangement.spacedBy(u.d(12f)), verticalAlignment = Alignment.CenterVertically) {
                            val ruleInk = LocalGTPalette.current.ink2
                            GTRule(stringResource(if (grade.parts.size > 1) R.string.grade_test_rule_pass_all else R.string.grade_test_rule_pass_one), Modifier.weight(1.25f, fill = false)) { target(ruleInk) }
                            GTRule(stringResource(R.string.grade_test_rule_time), Modifier.weight(1f, fill = false)) { clock(ruleInk) }
                            GTRule(stringResource(R.string.grade_test_rule_stars), Modifier.weight(1f, fill = false), units = 20f) { star(Offset(10f, 10f), 10f, GTGold) }
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    AppDirection {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(u.d(8f), Alignment.End), verticalAlignment = Alignment.Bottom) {
                            // the child solves the test alone (owner 2026-12-16; the certificate's terms are in the ⓘ popup)
                            GTSolveAlone(Modifier.weight(1f).align(Alignment.CenterVertically))
                            // white by day; the raised dark gray in the app's Dark mode, like the other plain Grade Test buttons (owner 2026-12-11)
                            val pal = LocalGTPalette.current
                            GTChunkyButton(
                                stringResource(R.string.grade_test_practice_first), if (pal.night) pal.paper else Color.White,
                                if (pal.night) pal.track else Color(0xFFC9D2FF), pal.accent(GTBlue), 30f, 12f,
                                Modifier.widthIn(max = u.d(170f)), border = if (pal.night) pal.edge else Color(0xFFC9D2FF), onClick = onPractice,
                            )
                            GTChunkyButton(
                                stringResource(R.string.grade_test_lets_go), GTGreen, GTGreenEdge, Color.White, 32f, 14f,
                                Modifier.widthIn(max = u.d(170f)), corner = 12f, edgeHeight = 3.5f, shine = true, horizontalPadding = 16f,
                                leading = { GTGlyph(u.d(11f), u.d(11f), 14f) { play(Color.White) } }, onClick = onGo,
                            )
                        }
                    }
                }
                // her hand strip ON the card, so her fingers hold its edge
                Image(
                    painterResource(R.drawable.ic_girl_abacus_hand_left), null,
                    Modifier.offset(u.d(150f), u.d(96f)).size(u.d(4.38f), u.d(150f)), contentScale = ContentScale.FillBounds,
                )
            } }
        }
        // header: where every screen of the app has it (outside the mockup frame)
        GTHeader("${gradeLabel(gradeN)} · ${stringResource(nameRes(gradeN))}", onBack) {
            val u = LocalGTUnits.current
                    if (GradeTestContent.isFree(gradeN)) {
                        GTPillRow(u, Modifier, 32f) {
                            Text(stringResource(R.string.grade_test_free), style = u.text(15f), color = if (LocalGTPalette.current.night) Color(0xFF8FF5C4) else GTGreenEdge, modifier = Modifier.padding(horizontal = u.d(12f)))
                        }
                    } else {
                        GTPillRow(u, Modifier, 32f, color = GTGold, alpha = 1f) {
                            Spacer(Modifier.width(u.d(12f)))
                            GTGlyph(u.d(13f), u.d(11f), 14f) { smallCrown(Color(0xFF5A3D00)) }
                            Spacer(Modifier.width(u.d(5f)))
                            Text(stringResource(R.string.home_tag_premium), style = u.text(15f), color = Color(0xFF5A3D00))
                            Spacer(Modifier.width(u.d(12f)))
                        }
                    }
                }

    } }
}

/**
 * "Solve it by yourself. No help from grown-ups." as iOS: one line at 10.5, 10 or 9.5 (the first that fits), else two
 * close lines split at the space nearest the middle (owner 2026-12-16: smaller, one line, lines closer).
 */
@Composable
private fun GTSolveAlone(modifier: Modifier) {
    val u = LocalGTUnits.current
    val ink = LocalGTPalette.current.accent(GTPurple)
    val text = stringResource(R.string.grade_test_solve_alone)
    val measurer = rememberTextMeasurer()
    androidx.compose.foundation.layout.BoxWithConstraints(modifier) {
        val room = constraints.maxWidth - with(LocalDensity.current) { u.d(16f).roundToPx() }
        val size = listOf(10.5f, 10f, 9.5f).firstOrNull {
            measurer.measure(text, u.text(it, FontWeight.Bold), maxLines = 1, softWrap = false).size.width <= room
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Rounded.HowToReg, null, Modifier.size(u.d(12f)), tint = ink)
            Spacer(Modifier.width(u.d(4f)))
            if (size != null) {
                Text(text, style = u.text(size, FontWeight.Bold), color = ink, maxLines = 1, softWrap = false)
            } else {
                val style = u.text(10.5f, FontWeight.Bold)
                Text(
                    GTCertificatePainter.twoLines(text).joinToString("\n"),
                    style = style.copy(
                        lineHeight = style.fontSize * 1.2f,
                        lineHeightStyle = androidx.compose.ui.text.style.LineHeightStyle(
                            androidx.compose.ui.text.style.LineHeightStyle.Alignment.Center, androidx.compose.ui.text.style.LineHeightStyle.Trim.Both,
                        ),
                    ),
                    color = ink, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun GTRule(text: String, modifier: Modifier, units: Float = 14f, icon: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit) {
    val u = LocalGTUnits.current
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        GTGlyph(u.d(13f), u.d(13f), units, body = icon)
        Spacer(Modifier.width(u.d(4f)))
        AbShrinkText(text, u.text(11.5f, FontWeight.Bold), LocalGTPalette.current.ink2, minScale = 0.6f)
    }
}

/** A sample of a part's questions for its tile ("4 + 3 − 2 + 1", "12345 × 67", "84 · 17 · 63"); the same for every visit. */
internal fun exampleText(gradeN: Int, partIndex: Int): String {
    val spec = GradeTestContent.grade(gradeN).parts[partIndex]
    val q = GradeTestContent.questions(spec, WorksheetRng(gradeN * 101 + partIndex)).first()
    return when (spec.kind) {
        GTKind.MULDIV -> "${q.numbers[0]} ${q.op} ${q.numbers[1]}"
        GTKind.FLASH, GTKind.LISTEN -> q.numbers.take(3).joinToString(" · ") { "${kotlin.math.abs(it)}" }
        else -> {
            val parts = mutableListOf<String>()
            var len = 0
            for ((i, v) in q.numbers.withIndex()) {
                val t = if (i == 0) "$v" else if (v < 0) "− ${-v}" else "+ $v"
                if (i >= 2 && len + t.length > 15) { parts += "…"; break }
                parts += t; len += t.length + 1
            }
            parts.joinToString(" ")
        }
    }
}

@Composable
private fun digitsText(d: Int): String = if (d == 1) stringResource(R.string.grade_test_digits_one) else stringResource(R.string.grade_test_digits_many, d)

/** "1 digit · 5 rows", "2 digits · 10 numbers", "3×1 · 2÷1". */
@Composable
internal fun partDescription(spec: GTPartSpec, sep: String = " · "): String = when (spec.kind) {
    GTKind.VISUAL, GTKind.MENTAL -> "${digitsText(spec.digits)}$sep${stringResource(R.string.grade_test_rows, spec.rows)}"
    GTKind.FLASH -> "${digitsText(spec.digits)}$sep${stringResource(R.string.grade_test_numbers, spec.rows)}"
    GTKind.LISTEN -> "${digitsText(spec.digits)}$sep${stringResource(R.string.grade_test_spoken)}"
    GTKind.MULDIV -> spec.facts.joinToString(" · ") { "${it.a}${if (it.divide) "÷" else "×"}${it.b}" }
}

@Composable
private fun GTPartTile(grade: GTGrade, index: Int, spec: GTPartSpec, modifier: Modifier) {
    val u = LocalGTUnits.current
    val style = spec.kind.style()
    val n = grade.parts.size
    val big = n == 1
    val wide = n <= 2
    // tiles pop in one after the other
    val pop = remember { Animatable(0f) }
    LaunchedEffect(Unit) { delay(80L * index); pop.animateTo(1f, tween(400, easing = FastOutSlowInEasing)) }
    val shape = RoundedCornerShape(u.d(15f))
    // Arabic: the tile reads right to left like iOS (picture on the right); its sample sum stays left to right (GTExamplePill)
    AppDirection { Box(
        modifier
            .graphicsLayer { alpha = pop.value; translationY = (1f - pop.value) * 10f * u.k * density; val sc = 0.94f + 0.06f * pop.value; scaleX = sc; scaleY = sc }
            .background(style.color.copy(alpha = 0.33f), shape)
            .padding(start = u.d(2f), end = u.d(2f), top = u.d(2f), bottom = u.d(4f))
            .background(LocalGTPalette.current.wash(style.color, style.tint), RoundedCornerShape(u.d(13f))),
    ) {
        val example = exampleText(grade.n, index)
        if (wide) {
            Row(Modifier.fillMaxSize().padding(start = u.d(4f), end = u.d(8f), top = u.d(4f), bottom = u.d(4f)), verticalAlignment = Alignment.CenterVertically) {
                GTPartPicture(spec, big, Modifier.width(u.d(if (big) 96f else 70f)).fillMaxHeight())
                Spacer(Modifier.width(u.d(10f)))
                AppDirection {
                    // Fixed line heights (owner 2026-12-10 on the Xiaomi: a big gap under the name pushed the abacus chip out of the
                    // tile; Android's font line box is taller than iOS's). One part: the chip sits beside the example (lots of room).
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(u.d(2f), Alignment.CenterVertically)) {
                        GTLine(if (big) 22f else 18f) {
                            AbShrinkText(stringResource(style.name), u.text(if (big) 18f else 15f), LocalGTPalette.current.ink, it, minScale = 0.6f)
                        }
                        GTLine(15f) { AbShrinkText(partDescription(spec), u.text(12f, FontWeight.Bold), LocalGTPalette.current.ink2, it, minScale = 0.6f) }
                        if (big) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(u.d(8f))) {
                                GTExamplePill(example, spec.kind, 15f, 22f)
                                GTModeChip(spec.abacus, long = true)
                            }
                        } else {
                            GTExamplePill(example, spec.kind, 13f, 20f)
                            GTModeChip(spec.abacus, long = false)
                        }
                    }
                }
            }
        } else {
            AppDirection {
                Column(Modifier.fillMaxSize().padding(u.d(4f)), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(u.d(2f), Alignment.CenterVertically)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(u.d(20f)).background(style.color, RoundedCornerShape(50)), contentAlignment = Alignment.Center) {
                            GTGlyph(u.d(13f), u.d(13f), 24f) { partGlyph(spec.kind) }
                        }
                        Spacer(Modifier.width(u.d(4f)))
                        AbShrinkText(stringResource(style.short), u.text(12f), LocalGTPalette.current.ink, minScale = 0.55f)
                    }
                    // two clean lines ("5 digits" over "10 rows"), a little smaller (owner 2026-12-10: text broke mid-way and
                    // "Numbers spoken" lost its last word)
                    // each line on its own, shrinking a little if it is too wide (never wraps, never loses a word)
                    // (on fixed baselines: Baloo's tall line box pushed the second line under the example pill)
                    Box(Modifier.fillMaxWidth().height(u.d(24f))) {
                        val lines = partDescription(spec, sep = "\n").split('\n')
                        val baselines = if (lines.size == 1) listOf(15f) else listOf(10f, 21f)
                        lines.take(2).forEachIndexed { i, line ->
                            AbShrinkText(
                                line, u.text(9.5f, FontWeight.Bold), LocalGTPalette.current.ink2, Modifier.fillMaxWidth().gtBaseline(u.d(baselines[i])),
                                minScale = 0.6f, textAlign = TextAlign.Center,
                            )
                        }
                    }
                    GTExamplePill(example, spec.kind, 10f, 16f)
                    GTModeChip(spec.abacus, long = false, small = n > 2)
                }
            }
        }
    } }
}

/** The picture of a wide tile: our abacus with its readout ("735" shown / "? ? ?" hidden), or the part's glyph. */
@Composable
private fun GTPartPicture(spec: GTPartSpec, big: Boolean, modifier: Modifier) {
    val u = LocalGTUnits.current
    val style = spec.kind.style()
    if (spec.kind == GTKind.VISUAL && (spec.abacus == GTAbacus.SHOWN || spec.abacus == GTAbacus.HIDDEN)) {
        val shown = spec.abacus == GTAbacus.SHOWN
        val pal = LocalGTPalette.current
        // Dark: a dark tile, the abacus has no board there (owner 2026-12-11 "abacus color not look good")
        Column(
            modifier.background(if (pal.night) pal.track else Color(0xFFFAFBFF), RoundedCornerShape(u.d(11f)))
                .border(u.d(1.5f), if (pal.night) pal.edge else Color(0xFFE3E7FB), RoundedCornerShape(u.d(11f))).padding(vertical = u.d(3f)),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(u.d(2f), Alignment.CenterVertically),
        ) {
            // A fixed-height readout and an abacus sized to the room left (owner 2026-12-10: "abacus is cut at bottom" on
            // Grade 3; Baloo's tall line box made the readout taller than drawn, pushing the abacus out of the box).
            Box(
                Modifier.height(u.d(14f)).background(if (pal.night) Color(0xFF48484A) else if (shown) GTInk else Color(0xFFC7CDEB), RoundedCornerShape(u.d(5f))).padding(horizontal = u.d(6f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (shown) "735" else "? ? ?", style = u.text(10.5f).copy(letterSpacing = androidx.compose.ui.unit.TextUnit(1f * u.k, androidx.compose.ui.unit.TextUnitType.Sp)),
                    color = Color.White, maxLines = 1, modifier = Modifier.wrapContentHeight(Alignment.CenterVertically, unbounded = true),
                )
            }
            val h = if (big) 60f else 54f
            GTMiniAbacus(Modifier.weight(1f, fill = false).heightIn(max = u.d(h)).aspectRatio(0.85f, matchHeightConstraintsFirst = true))
        }
    } else {
        Box(modifier.background(style.color, RoundedCornerShape(u.d(11f))), contentAlignment = Alignment.Center) {
            GTGlyph(u.d(34f), u.d(34f), 24f) { partGlyph(spec.kind) }
        }
    }
}

@Composable
private fun GTExamplePill(text: String, kind: GTKind, size: Float, height: Float) {
    val u = LocalGTUnits.current
    val accent = LocalGTPalette.current.accent(kind.style().color)
    LtrIsland {
        Row(
            Modifier.height(u.d(height)).background(LocalGTPalette.current.let { if (it.night) it.track else it.paper }, RoundedCornerShape(u.d(8f))).padding(horizontal = u.d(8f)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Listen: a speaker, then sample numbers that are spoken (owner 2026-12-10: "Listen…" looked cut off)
            if (kind == GTKind.LISTEN) {
                GTGlyph(u.d(size), u.d(size), 24f) { speaker(accent, 1f) }
                Spacer(Modifier.width(u.d(4f)))
            }
            AbShrinkText(text, u.text(size), accent, minScale = 0.6f)
        }
    }
}

/** The abacus-mode chip: number shown (eye) / hidden (crossed eye) / no abacus / in your head. */
@Composable
internal fun GTModeChip(mode: GTAbacus, long: Boolean, small: Boolean = false) {
    val u = LocalGTUnits.current
    val (ink0, bg0) = when (mode) {
        GTAbacus.SHOWN -> GTGreenEdge to Color(0xFFE5F8F0)
        GTAbacus.HIDDEN -> GTBlue to Color(0xFFEEF1FF)
        GTAbacus.NONE -> Color(0xFF6B6F99) to Color(0xFFF0EEF7)
        GTAbacus.HEAD -> Color(0xFFC2306A) to Color(0xFFFFE3EE)
    }
    val ink = LocalGTPalette.current.accent(ink0)
    val bg = LocalGTPalette.current.let { if (it.night) androidx.compose.ui.graphics.lerp(it.track, ink0, 0.3f) else bg0 }
    val text = when (mode) {
        GTAbacus.SHOWN -> stringResource(if (long) R.string.grade_test_mode_shown else R.string.grade_test_mode_shown_short)
        GTAbacus.HIDDEN -> stringResource(if (long) R.string.grade_test_mode_hidden else R.string.grade_test_mode_hidden_short)
        GTAbacus.NONE -> stringResource(R.string.grade_test_mode_none)
        GTAbacus.HEAD -> stringResource(R.string.grade_test_mode_head)
    }
    Row(
        Modifier.height(u.d(17f)).background(bg, RoundedCornerShape(u.d(7f))).padding(horizontal = u.d(6f)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (mode == GTAbacus.SHOWN || mode == GTAbacus.HIDDEN) {
            GTGlyph(u.d(11f), u.d(11f), 16f) { eye(ink, off = mode == GTAbacus.HIDDEN) }
            Spacer(Modifier.width(u.d(3f)))
        }
        AbShrinkText(text, u.text(if (small) 9.5f else 10.5f), ink, minScale = 0.6f)
    }
}

/**
 * The 3, 2, 1, Go! count-down over the whole screen (0.8 s each, a pop then a fade), then [onDone]. Taps are swallowed.
 */
@Composable
internal fun GTCountdown(grade: GTGrade, onDone: () -> Unit) {
    val seq = listOf("3", "2", "1", stringResource(R.string.grade_test_go))
    var step by remember { mutableStateOf(0) }
    val anim = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        for (i in seq.indices) {
            step = i
            if (i < 3) AudioPlayerManager.playSoundCountTick() else AudioPlayerManager.playSoundCountGo()
            anim.snapTo(0f)
            anim.animateTo(1f, tween(800, easing = LinearEasing))
        }
        onDone()
    }
    androidx.activity.compose.BackHandler { }
    Box(
        Modifier
            .fillMaxSize()
            .abFullScreenScrim(GTInk.copy(alpha = 0.55f))
            .clickable(remember { MutableInteractionSource() }, null) { },
        contentAlignment = Alignment.Center,
    ) {
        val p = anim.value
        // sNum: 0 -> 0.3 scale, 35% -> 1.15, 70% -> 1, 100% -> 1.6 and gone
        val scale = when {
            p < 0.35f -> 0.3f + (1.15f - 0.3f) * (p / 0.35f)
            p < 0.7f -> 1.15f - 0.15f * ((p - 0.35f) / 0.35f)
            else -> 1f + 0.6f * ((p - 0.7f) / 0.3f)
        }
        val alpha = when {
            p < 0.35f -> p / 0.35f
            p < 0.7f -> 1f
            else -> 1f - (p - 0.7f) / 0.3f
        }
        val go = step == 3
        val s = com.jigar.me.ui.view.ab.LocalAbScale.current.factor
        Box(
            Modifier
                .scale(scale)
                .alpha(alpha)
                .size(120.dp * s)
                .border(8.dp * s, Color.White.copy(alpha = 0.35f), RoundedCornerShape(50))
                .padding(8.dp * s)
                .background(if (go) GTGreen else Color.White, RoundedCornerShape(50)),
            contentAlignment = Alignment.Center,
        ) {
            AbShrinkText(
                seq[step], com.jigar.me.ui.view.ab.abFixedStyle((if (go) 40f else 60f) * s), if (go) Color.White else grade.c(),
                Modifier.padding(horizontal = 6.dp * s), minScale = 0.5f, textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * One text line of a fixed height: the text is measured without a height limit and centred in it, so its (tall) line box never
 * pushes what is under it and the shrink-to-fit only looks at the width.
 */
@Composable
private fun GTLine(height: Float, content: @Composable (Modifier) -> Unit) {
    val u = LocalGTUnits.current
    Box(Modifier.fillMaxWidth().height(u.d(height)), contentAlignment = Alignment.CenterStart) {
        content(Modifier.fillMaxWidth().wrapContentHeight(Alignment.CenterVertically, unbounded = true))
    }
}

/**
 * A speech bubble outline: a rounded box with a small curved tail under it, [tailAt] (0..1) across, its tip leaning right.
 * The box takes the height minus [tailH]; the tail fills the rest.
 */
private class GTBubbleShape(private val corner: Dp, private val tailW: Dp, private val tailH: Dp, private val tailAt: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline = with(density) {
        val r = corner.toPx()
        val tw = tailW.toPx()
        val th = tailH.toPx()
        val bodyH = size.height - th
        val body = Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, bodyH, CornerRadius(r))) }
        val cx = size.width * tailAt
        val tail = Path().apply {
            moveTo(cx - tw / 2f, bodyH - r / 2f)
            lineTo(cx - tw / 2f, bodyH)
            quadraticTo(cx + tw * 0.05f, bodyH + th * 0.45f, cx + tw * 0.6f, size.height)
            quadraticTo(cx + tw * 0.4f, bodyH + th * 0.35f, cx + tw / 2f, bodyH)
            lineTo(cx + tw / 2f, bodyH - r / 2f)
            close()
        }
        Outline.Generic(Path().apply { op(body, tail, PathOperation.Union) })
    }
}
