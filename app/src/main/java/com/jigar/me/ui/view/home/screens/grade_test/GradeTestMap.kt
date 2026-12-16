package com.jigar.me.ui.view.home.screens.grade_test

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import com.jigar.me.ui.view.ab.LocalAbColors
import com.jigar.me.ui.view.ab.AbTonePalette
import com.jigar.me.ui.view.ab.AbTone
import com.jigar.me.ui.view.ab.AbShapes
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.paddingFromBaseline
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.jigar.me.R
import com.jigar.me.ui.view.ab.AbChevron
import com.jigar.me.ui.view.ab.AbShrinkText
import com.jigar.me.ui.view.ab.AbSound
import com.jigar.me.ui.view.ab.AppDirection
import com.jigar.me.ui.view.ab.LtrIsland
import com.jigar.me.ui.view.ab.abSquash
import com.jigar.me.utils.LanguageManager
import kotlin.math.abs

/**
 * The grade map (mockups/home.html): one big grade card in the middle, its neighbours at 80% on both sides, arrows and dots,
 * swipe between cards; the world behind changes with the selected grade. [onAction] = the card's button (Start test / Play
 * again / Try it now), [onLockedTap] = "Pass Grade N first".
 */
@Composable
internal fun GradeTestMap(
    progress: GTProgress,
    selected: Int,
    onSelect: (Int) -> Unit,
    onBack: () -> Unit,
    onCertificates: () -> Unit,
    onAction: (Int) -> Unit,
    onLockedTap: (Int) -> Unit,
    /** the ⓘ popup: why the Grade Test helps, the certificate's terms */
    onInfo: () -> Unit = {},
) {
    val grade = GradeTestContent.grade(selected)
    GTPaletteFor(grade) { Box(Modifier.fillMaxSize()) {
        GTScene(grade)
        GTDesignFrame(Modifier.fillMaxSize()) {
            val u = LocalGTUnits.current
            LtrIsland {
                // the cards (swipe left / right anywhere over them)
                var drag by remember { mutableFloatStateOf(0f) }
                Box(
                    Modifier
                        .fillMaxSize()
                        .pointerInput(selected) {
                            detectHorizontalDragGestures(
                                onDragStart = { drag = 0f },
                                onDragEnd = {
                                    val limit = 40.dp.toPx()
                                    if (drag < -limit && selected < GradeTestContent.GRADES) onSelect(selected + 1)
                                    if (drag > limit && selected > 1) onSelect(selected - 1)
                                    drag = 0f
                                },
                            ) { change, amount -> change.consume(); drag += amount }
                        },
                ) {
                    GradeTestContent.grades.forEach { g ->
                        GTGradeCard(
                            grade = g, selected = selected, progress = progress,
                            onTapSide = { onSelect(g.n) }, onAction = { onAction(g.n) }, onLockedTap = { onLockedTap(g.n) },
                        )
                    }
                }
                // arrows on the outer edge of the side cards (centre 313 ± 196, 0.8 of 206 wide): 6 units over the card, its text
                // starts 9.6 in (owner 2026-12-10: "keep minor over the card, so text content not overlay"); same as iOS
                // In their own box: LtrIsland only sets the direction INSIDE a layout, and the frame that placed the arrows directly was
                // still right-to-left in Arabic (one arrow at the right edge pointing left, the other off screen).
                val side = 196f + 103f * 0.8f - 6f
                Box(Modifier.fillMaxSize()) {
                    if (selected > 1) GTArrow(left = true, Modifier.offset(u.d(313f - side - 36f), u.d(132f))) { onSelect(selected - 1) }
                    if (selected < GradeTestContent.GRADES) GTArrow(left = false, Modifier.offset(u.d(313f + side), u.d(132f))) { onSelect(selected + 1) }
                }
                // dots
                Row(
                    Modifier.fillMaxWidth().align(Alignment.BottomCenter).padding(bottom = u.d(9f)),
                    horizontalArrangement = Arrangement.spacedBy(u.d(6f), Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GradeTestContent.grades.forEach { g ->
                        val on = g.n == selected
                        val w by animateDpAsState(if (on) u.d(22f) else u.d(9f), tween(300), label = "gtDot")
                        val status = GradeTestContent.status(g.n, progress.highestPassed)
                        val face = when (status) { GTStatus.PASSED -> GTGold; GTStatus.NEXT -> GTGreen; else -> Color.White.copy(alpha = 0.9f) }
                        Box(
                            Modifier
                                .size(w, u.d(9f))
                                .border(u.d(1.5f), if (on) LocalGTPalette.current.ink else LocalGTPalette.current.ink.copy(alpha = 0.25f), RoundedCornerShape(50))
                                .background(face, RoundedCornerShape(50))
                                .clickable(remember { MutableInteractionSource() }, null) { onSelect(g.n) },
                        )
                    }
                }
            }
        }
        // header: where every screen of the app has it (outside the mockup frame)
        GTHeader(stringResource(R.string.grade_test_title), onBack) {
            val u = LocalGTUnits.current
                    // ⓘ beside "My certificates" (same 40 high pill), as iOS
                    Box(
                        Modifier.size(u.d(40f)).gtPill(u, 0.92f, LocalGTPalette.current.glass)
                            .abSquash(cornerRadius = 50.dp, edgeHeight = 0.dp, onClick = onInfo),
                        contentAlignment = Alignment.Center,
                    ) {
                        // a bold "i" like iOS's SF "info" glyph
                        Text("i", style = u.text(20f, androidx.compose.ui.text.font.FontWeight.ExtraBold), color = LocalGTPalette.current.accent(GTBlue))
                    }
                    // the top bar's own 12 gap between the two pills (no extra spacer)
                    Box {
                        GTPillRow(u, Modifier.abSquash(cornerRadius = 50.dp, edgeHeight = 0.dp, onClick = onCertificates), 40f) {
                            Spacer(Modifier.width(u.d(12f)))
                            GTGlyph(u.d(20f), u.d(18f), 18f) { certIcon() }
                            Spacer(Modifier.width(u.d(6f)))
                            AbShrinkText(stringResource(R.string.grade_test_my_certificates), u.text(15f), LocalGTPalette.current.ink, Modifier.widthIn(max = u.d(150f)), minScale = 0.6f)
                            Spacer(Modifier.width(u.d(12f)))
                        }
                        val count = progress.certificates.size
                        if (count > 0) GTBadge("$count", u, Modifier.align(Alignment.TopEnd).offset(u.d(6f), u.d(-7f)))
                    }
                }

    } }
}

/** The round back pill of the mockups (white, ink chevron). */
@Composable
internal fun GTBackPill(onBack: () -> Unit) {
    val u = LocalGTUnits.current
    // The app's own back button (chunky blue circle, white arrow), as on My certificates and every other screen of the app,
    // sized to the Grade Test header (owner 2026-12-10: "why back button UI is different").
    val palette = AbTonePalette.of(AbTone.Primary, LocalAbColors.current)
    Box(
        Modifier
            .abSquash(palette.face, palette.edge, palette.stroke, AbShapes.pill, u.d(3.5f), true, AbSound.Back, onBack)
            .size(u.d(36f)),
        contentAlignment = Alignment.Center,
    ) {
        // the chevron points to where "back" is: left, or right in Arabic
        val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
        AbChevron(palette.content, Modifier.size(u.d(19f)), pointingLeft = !rtl)
    }
}

@Composable
private fun GTArrow(left: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val u = LocalGTUnits.current
    Box(
        modifier
            .size(u.d(36f))
            .gtPill(u, color = LocalGTPalette.current.glass)
            .abSquash(cornerRadius = u.d(18f), edgeHeight = 0.dp, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { AbChevron(LocalGTPalette.current.ink, Modifier.size(u.d(16f)), pointingLeft = left) }
}

/** The "Grade" word and the number from `grade_test_grade_n` ("Grade %d" -> "Grade" over 3; "%d級" -> 8 then 級). */
@Composable
internal fun gradeParts(n: Int): Triple<String, String, String> {
    val format = stringResource(R.string.grade_test_grade_n)
    val number = GradeTestContent.labelNumber(n, LanguageManager.currentTag())
    val at = format.indexOf("%d")
    return if (at < 0) Triple(format, "$number", "") else Triple(format.substring(0, at).trim(), "$number", format.substring(at + 2).trim())
}

@Composable
private fun GTGradeCard(
    grade: GTGrade,
    selected: Int,
    progress: GTProgress,
    onTapSide: () -> Unit,
    onAction: () -> Unit,
    onLockedTap: () -> Unit,
) {
    val u = LocalGTUnits.current
    val target = (grade.n - selected).toFloat()
    val o by animateFloatAsState(target, spring(dampingRatio = 0.8f, stiffness = 300f), label = "gtCardPos")
    val ao = abs(o)
    if (ao > 1.98f) return
    val on = grade.n == selected
    val scale = 1f - 0.2f * ao.coerceAtMost(1f)
    val alpha = if (ao <= 1f) 1f - 0.15f * ao else (0.85f * (2f - ao)).coerceIn(0f, 0.85f)
    val status = GradeTestContent.status(grade.n, progress.highestPassed)
    val record = progress.records[grade.n]
    val shape = RoundedCornerShape(u.d(22f))
    Box(
        Modifier
            .offset(u.d(313f + o * 196f - 103f), u.d(51f))
            .zIndex(3f - ao)
            .graphicsLayer { scaleX = scale; scaleY = scale; this.alpha = alpha }
            // 4 units taller than iOS: a clear gap above the button (owner 2026-12-10)
            .size(u.d(206f), u.d(204f))
            .shadow(if (on) u.d(12f) else u.d(5f), shape, ambientColor = GTInk.copy(alpha = 0.4f), spotColor = GTInk.copy(alpha = 0.4f))
            .clip(shape)
            .background(LocalGTPalette.current.card)
            .border(u.d(1.5f), LocalGTPalette.current.edge, shape)
            .then(if (!on) Modifier.clickable(remember { MutableInteractionSource() }, null, onClick = onTapSide) else Modifier),
    ) {
        Column(Modifier.fillMaxSize()) {
            // Coloured header. Every text line is placed by its BASELINE (the line the letters sit on), never by stacking text
            // boxes: Baloo's line box is 1.6x its size while its digits are only 0.62x tall, so stacked boxes left uneven gaps
            // and pushed the number onto the world name (owner 2026-12-10 on the Xiaomi).
            // Arabic: the whole header is mirrored as on iOS (text on the right; circles, picture and badge on the left). Before,
            // the world name went right under the picture while the number stayed left.
            AppDirection {
            Box(Modifier.fillMaxWidth().height(u.d(80f)).background(grade.c())) {
                // clipped to the coloured header: at night the big circle showed through the dark body below
                Canvas(Modifier.fillMaxSize().clipToBounds()) {
                    val k = size.width / 206f
                    val rtl = layoutDirection == androidx.compose.ui.unit.LayoutDirection.Rtl
                    fun x(left: Float, w: Float) = (if (rtl) 206f - left - w else left) * k
                    drawCircle(Color.White.copy(alpha = 0.12f), 56f * k, Offset(x(170f - 56f, 112f) + 56f * k, 90f * k))
                    drawCircle(Color.White.copy(alpha = 0.10f), 40f * k, Offset(x(20f - 40f, 80f) + 40f * k, -10f * k))
                    // under the badge, never behind it
                    inBox(x(139f, 42f), 30f * k, 42f * k) { worldIcon(grade.icon, Color.White.copy(alpha = 0.95f)) }
                }
                val (word, number, suffix) = gradeParts(grade.n)
                // "Grade" sits on 21, the number on 54 (digits from 29), the world name on 70 (capitals from 63):
                // the same 8 units of space above and below the number
                if (word.isNotEmpty()) Text(
                    word, style = u.text(13f, FontWeight.Bold), color = Color.White.copy(alpha = 0.95f), maxLines = 1,
                    modifier = Modifier.padding(start = u.d(12f)).gtBaseline(u.d(21f)),
                )
                val numberLine = u.d(if (word.isEmpty()) 52f else 54f)
                Row(Modifier.padding(start = u.d(12f))) {
                    Text(number, style = u.text(if (word.isEmpty()) 44f else 40f), color = Color.White, maxLines = 1, modifier = Modifier.gtBaseline(numberLine))
                    if (suffix.isNotEmpty()) {
                        Text(suffix, style = u.text(18f), color = Color.White, maxLines = 1, modifier = Modifier.padding(start = u.d(2f)).gtBaseline(numberLine))
                    }
                }
                AppDirection {
                    Box(Modifier.fillMaxSize()) {
                        Text(
                            stringResource(worldRes(grade.n)), style = u.text(12f, FontWeight.Bold), color = Color.White.copy(alpha = 0.95f),
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(start = u.d(12f)).widthIn(max = u.d(118f)).gtBaseline(u.d(70f)),
                        )
                    }
                }
                GTStatusBadge(status, record?.stars, Modifier.align(Alignment.TopEnd).padding(top = u.d(7f), end = u.d(7f)))
            }
            }
            // Body: fixed baselines again, and the button stands on the bottom edge, so the gap above it can never close.
            AppDirection {
                Box(Modifier.fillMaxWidth().weight(1f).padding(horizontal = u.d(12f))) {
                    AbShrinkText(stringResource(nameRes(grade.n)), u.text(18f), LocalGTPalette.current.ink, Modifier.fillMaxWidth().gtBaseline(u.d(24f)), minScale = 0.7f)
                    AbShrinkText(
                        stringResource(goalRes(grade.n)), u.text(12f, FontWeight.SemiBold), LocalGTPalette.current.ink2,
                        Modifier.fillMaxWidth().gtBaseline(u.d(39f)), minScale = 0.75f,
                    )
                    Row(
                        Modifier.padding(top = u.d(45f)).height(u.d(19f)),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(u.d(3f)),
                    ) {
                        grade.parts.forEach { p ->
                            Box(Modifier.size(u.d(19f)).background(p.kind.style().color, RoundedCornerShape(50)), contentAlignment = Alignment.Center) {
                                GTGlyph(u.d(13f), u.d(13f), 24f) { partGlyph(p.kind) }
                            }
                        }
                        Spacer(Modifier.width(u.d(3f)))
                        val minutes = stringResource(R.string.grade_test_minutes, grade.minutes)
                        val text = if (grade.parts.size > 3) minutes else "${partsText(grade.parts.size)} · $minutes"
                        AbShrinkText(text, u.text(11f, FontWeight.Bold), LocalGTPalette.current.ink2, Modifier.weight(1f), minScale = 0.7f)
                    }
                    // "Try it now" has room under its letters already, so the locked pair sits 4 units lower (more gap above it)
                    Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(bottom = u.d(if (status == GTStatus.LOCKED) 6f else 10f))) {
                        when (status) {
                            GTStatus.PASSED -> GTChunkyButton(
                                stringResource(R.string.grade_test_play_again), GTBlue, GTBlueEdge, Color.White, 36f, 15f,
                                Modifier.fillMaxWidth(), enabled = on, onClick = onAction,
                            )
                            GTStatus.NEXT -> GTChunkyButton(
                                stringResource(R.string.grade_test_start), GTGreen, GTGreenEdge, Color.White, 36f, 16f,
                                Modifier.fillMaxWidth(), shine = on, enabled = on, onClick = onAction,
                            )
                            GTStatus.LOCKED -> Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                                val lockInk = LocalGTPalette.current.accent(GTPurple)
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .height(u.d(21f))
                                        .background(LocalGTPalette.current.wash(GTPurple, Color(0xFFEFEAFB)), RoundedCornerShape(u.d(11f)))
                                        .abSquash(cornerRadius = u.d(11f), edgeHeight = 0.dp, enabled = on, onClick = onLockedTap)
                                        .padding(horizontal = u.d(8f)),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    GTGlyph(u.d(12f), u.d(12f), 16f) { lock(lockInk) }
                                    Spacer(Modifier.width(u.d(5f)))
                                    AbShrinkText(stringResource(R.string.grade_test_pass_first, gradeLabel(grade.n - 1)), u.text(12.5f), lockInk, minScale = 0.6f)
                                }
                                Text(
                                    stringResource(R.string.grade_test_try_now),
                                    style = u.text(12f).copy(textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline),
                                    color = LocalGTPalette.current.accent(GTBlue), maxLines = 1,
                                    modifier = Modifier
                                        .padding(top = u.d(2f))
                                        .clip(RoundedCornerShape(u.d(6f)))
                                        .then(if (on) Modifier.clickable(onClick = onAction) else Modifier)
                                        .padding(horizontal = u.d(8f)),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** The status badge in the header corner (owner 2026-12-10: "set as badge, slight smaller"): a small coloured pill with a white rim. */
@Composable
private fun GTStatusBadge(status: GTStatus, stars: Int?, modifier: Modifier) {
    val u = LocalGTUnits.current
    val fill = when (status) {
        GTStatus.PASSED -> Color.White
        GTStatus.NEXT -> GTGreenEdge
        GTStatus.LOCKED -> GTPurple
    }
    Row(
        modifier
            .height(u.d(18f))
            .background(fill, RoundedCornerShape(50))
            .border(u.d(0.75f), Color.White, RoundedCornerShape(50))
            .padding(horizontal = u.d(7f)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(u.d(2f)),
    ) {
        when (status) {
            GTStatus.PASSED -> if (stars != null) {
                repeat(3) { i -> GTGlyph(u.d(11f), u.d(11f), 20f) { star(Offset(10f, 10f), 10f, if (stars > i) GTGold else GTStarOff) } }
            } else {
                // passed by passing a higher grade: no stars of its own, a tick
                Text("✓", style = u.text(12f), color = GTGreenEdge)
            }
            GTStatus.NEXT -> AbShrinkText(stringResource(R.string.grade_test_next), u.text(10.5f), Color.White, Modifier.widthIn(max = u.d(96f)), minScale = 0.6f)
            GTStatus.LOCKED -> {
                GTGlyph(u.d(10f), u.d(10f), 16f) { lock(Color.White) }
                Spacer(Modifier.width(u.d(1f)))
                AbShrinkText(stringResource(R.string.grade_test_locked), u.text(10.5f), Color.White, Modifier.widthIn(max = u.d(84f)), minScale = 0.6f)
            }
        }
    }
}

@Composable
internal fun partsText(n: Int): String =
    if (n == 1) stringResource(R.string.grade_test_parts_one) else stringResource(R.string.grade_test_parts_many, n)

internal fun nameRes(n: Int): Int = listOf(
    R.string.grade_test_name_1, R.string.grade_test_name_2, R.string.grade_test_name_3, R.string.grade_test_name_4, R.string.grade_test_name_5,
    R.string.grade_test_name_6, R.string.grade_test_name_7, R.string.grade_test_name_8, R.string.grade_test_name_9, R.string.grade_test_name_10,
)[(n - 1).coerceIn(0, 9)]

internal fun worldRes(n: Int): Int = listOf(
    R.string.grade_test_world_1, R.string.grade_test_world_2, R.string.grade_test_world_3, R.string.grade_test_world_4, R.string.grade_test_world_5,
    R.string.grade_test_world_6, R.string.grade_test_world_7, R.string.grade_test_world_8, R.string.grade_test_world_9, R.string.grade_test_world_10,
)[(n - 1).coerceIn(0, 9)]

internal fun goalRes(n: Int): Int = listOf(
    R.string.grade_test_goal_1, R.string.grade_test_goal_2, R.string.grade_test_goal_3, R.string.grade_test_goal_4, R.string.grade_test_goal_5,
    R.string.grade_test_goal_6, R.string.grade_test_goal_7, R.string.grade_test_goal_8, R.string.grade_test_goal_9, R.string.grade_test_goal_10,
)[(n - 1).coerceIn(0, 9)]

/**
 * Puts this text's baseline (the line its letters sit on) [top] from the top of its parent. Baloo's line box is 1.6x its size
 * but its letters are only ~0.6x tall, so stacked text boxes leave big, uneven gaps; fixed baselines keep each line exactly
 * where the design puts it, on every phone.
 */
internal fun Modifier.gtBaseline(top: androidx.compose.ui.unit.Dp): Modifier =
    wrapContentHeight(Alignment.Top, unbounded = true).paddingFromBaseline(top = top)
