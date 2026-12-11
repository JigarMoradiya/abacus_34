package com.jigar.me.ui.view.home.screens.grade_test

import androidx.compose.ui.draw.drawWithContent
import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jigar.me.R

/*
 * The Grade Test's drawings, from the approved mockups (the grade_test mockups): the world icons, part glyphs, star, lock,
 * medal, certificate icon, the scene behind the map and start screens, and a small abacus for the start screen's tiles.
 * Everything is drawn (no pictures), so it is sharp on every phone and tablet. SVG path data is copied from the mockups.
 */

/** The mockup's ink and second ink. */
internal val GTInk = Color(0xFF1E2470)
internal val GTInk2 = Color(0xFF5F64A0)

/**
 * Foreground colours of the Grade Test screens (owner 2026-12-10: "in dark mode we also need to change foreground colors not
 * only background"). Day for every world; night when the app is in Dark mode: dark glass cards and pills, light text, part
 * colours lifted so they read on the dark. (Grade 9's space world is light like the others, owner 2026-12-11.)
 */
@androidx.compose.runtime.Immutable
internal class GTPalette(
    val night: Boolean,
    val ink: Color,
    val ink2: Color,
    /** big cards (start card, grade cards, result card) */
    val card: Color,
    /** pills on the sky (title, timer, progress) */
    val glass: Color,
    /** small boxes inside a card (example pill, answer box, rows) */
    val paper: Color,
    /** the empty part of a score bar */
    val track: Color,
    /** a thin edge around big cards at night, so they stand off the dark sky */
    val edge: Color,
) {
    /** A part or grade colour used as text or a thin line: lifted at night so it reads on the dark. */
    fun accent(c: Color): Color = if (night) androidx.compose.ui.graphics.lerp(c, Color.White, 0.4f) else c
    /** A soft wash of [c] for chips, tiles and rows: the light tint by day; at night an indigo panel with only a hint of the
     *  colour (strong washes turned orange and pink into brown and maroon), the colour itself stays on icons and rims. */
    fun wash(c: Color, day: Color): Color = if (night) androidx.compose.ui.graphics.lerp(paper, c, 0.13f) else day
}

internal val GTDay = GTPalette(false, GTInk, GTInk2, Color.White, Color.White, Color.White, Color.White, Color.Transparent)
internal val GTNight = GTPalette(
    true, Color(0xFFF2F2F7), Color(0xFFAEAEB2),
    card = Color(0xFF2C2C2E), glass = Color(0xFF48484A), paper = Color(0xFF3A3A3C), track = Color(0xFF1C1C1E), edge = Color(0xFF5C5C61),
)
internal val LocalGTPalette = androidx.compose.runtime.staticCompositionLocalOf { GTDay }

/** Night for every world when the app is in Dark mode, day otherwise. */
@Composable
internal fun GTPaletteFor(@Suppress("UNUSED_PARAMETER") grade: GTGrade, content: @Composable () -> Unit) {
    val night = com.jigar.me.ui.view.ab.LocalAbColors.current.isDark
    androidx.compose.runtime.CompositionLocalProvider(LocalGTPalette provides (if (night) GTNight else GTDay), content = content)
}
internal val GTGold = Color(0xFFFFC53D)
internal val GTStarOff = Color(0xFFDDD5F5)
internal val GTGreen = Color(0xFF2FC48D)
internal val GTGreenEdge = Color(0xFF1E9E6E)
internal val GTBlue = Color(0xFF3F5CE0)
internal val GTBlueEdge = Color(0xFF2A3FB0)
internal val GTPurple = Color(0xFF7E5CF0)
internal val GTPink = Color(0xFFF5538A)
internal val GTRed = Color(0xFFE53935)

internal fun GTGrade.c(): Color = Color(color)
internal fun GTGrade.dark(): Color = Color(colorDark)

/** A part's colour, tile tint and names (start screen, player chip, result rows). */
internal data class GTPartStyle(val color: Color, val tint: Color, @StringRes val name: Int, @StringRes val short: Int)

internal fun GTKind.style(): GTPartStyle = when (this) {
    GTKind.VISUAL -> GTPartStyle(GTBlue, Color(0xFFEEF1FF), R.string.grade_test_part_visual, R.string.grade_test_short_visual)
    GTKind.MENTAL -> GTPartStyle(GTPink, Color(0xFFFFEDF3), R.string.grade_test_part_mental, R.string.grade_test_short_mental)
    GTKind.MULDIV -> GTPartStyle(Color(0xFFFB8C00), Color(0xFFFFF3E3), R.string.grade_test_part_muldiv, R.string.grade_test_part_muldiv)
    GTKind.FLASH -> GTPartStyle(GTPurple, Color(0xFFF2EDFF), R.string.grade_test_part_flash, R.string.grade_test_short_flash)
    GTKind.LISTEN -> GTPartStyle(GTGreenEdge, Color(0xFFE5F8F0), R.string.grade_test_part_listen, R.string.grade_test_short_listen)
}

/** Parsed SVG paths, made once. */
private object P {
    private val cache = HashMap<String, Path>()
    fun of(d: String): Path = cache.getOrPut(d) { PathParser().parsePathString(d).toPath() }
}

private fun DrawScope.fill(d: String, c: Color) = drawPath(P.of(d), c)
private fun DrawScope.line(d: String, c: Color, w: Float) =
    drawPath(P.of(d), c, style = Stroke(width = w, cap = StrokeCap.Round, join = StrokeJoin.Round))

/** Runs [body] in a [units] x [units] box drawn at ([x], [y]) with side [side] px (an SVG viewBox). */
internal fun DrawScope.inBox(x: Float, y: Float, side: Float, units: Float = 24f, body: DrawScope.() -> Unit) {
    withTransform({ translate(x, y); scale(side / units, side / units, Offset.Zero) }, body)
}

/** A grade's world picture (24-unit mockup icons) in [c]. */
internal fun DrawScope.worldIcon(icon: GTIcon, c: Color) {
    when (icon) {
        GTIcon.SUN -> {
            drawCircle(c, 5f, Offset(12f, 12f))
            line("M12 1.5v3M12 19.5v3M1.5 12h3M19.5 12h3M4.6 4.6l2.1 2.1M17.3 17.3l2.1 2.1M4.6 19.4l2.1-2.1M17.3 6.7l2.1-2.1", c, 2f)
        }
        GTIcon.FLOWER -> {
            listOf(12f to 6.5f, 17.5f to 11f, 15.5f to 17f, 8.5f to 17f, 6.5f to 11f).forEach { (x, y) -> drawCircle(c, 4f, Offset(x, y)) }
            drawCircle(GTGold, 3.2f, Offset(12f, 12.5f))
        }
        GTIcon.TREE -> {
            drawRoundRect(Color(0xFF8B5A2B), Offset(10.5f, 14f), Size(3f, 8f), CornerRadius(1f))
            drawCircle(c, 7f, Offset(12f, 9f)); drawCircle(c, 4.5f, Offset(7.5f, 13f)); drawCircle(c, 4.5f, Offset(16.5f, 13f))
        }
        GTIcon.SHIP -> {
            fill("M3 14h18l-3 5H6z", c); fill("M11 2v12h-6z", c.copy(alpha = c.alpha * 0.6f)); fill("M12 4v10h6z", c)
        }
        GTIcon.CACTUS -> {
            drawRoundRect(c, Offset(9.5f, 3f), Size(5f, 19f), CornerRadius(2.5f))
            line("M9.5 13H6a2 2 0 0 1-2-2V7", c, 3.2f); line("M14.5 11H18a2 2 0 0 0 2-2V6", c, 3.2f)
        }
        GTIcon.SNOW -> {
            line("M12 2v20M3.3 7l17.4 10M3.3 17l17.4-10", c, 2.2f); line("M9.5 3.5 12 6l2.5-2.5M9.5 20.5 12 18l2.5 2.5", c, 2.2f)
        }
        GTIcon.FLAME -> {
            fill("M12 2c1 4 6 6 6 12a6 6 0 0 1-12 0c0-3 2-5 3-6 0 2 1 3 2 3 0-3-1-6 1-9z", c)
            fill("M12 13c1 2 3 3 3 5a3 3 0 0 1-6 0c0-1.5 1.5-2.5 3-5z", GTGold)
        }
        GTIcon.CLOUD -> fill("M6 19a5 5 0 0 1-.6-9.96A7 7 0 0 1 19 8.5 4.5 4.5 0 0 1 18.5 19z", c)
        GTIcon.PLANET -> {
            drawCircle(c, 6.5f, Offset(12f, 12f))
            rotate(-20f, Offset(12f, 12f)) { drawOval(c, Offset(1f, 8.4f), Size(22f, 7.2f), style = Stroke(2f)) }
        }
        GTIcon.CROWN -> {
            fill("M2 8l5 4 5-8 5 8 5-4-2 12H4z", c); drawCircle(Color.White, 1.8f, Offset(12f, 15f))
        }
    }
}

/** A part's white glyph (24 units). */
internal fun DrawScope.partGlyph(kind: GTKind, c: Color = Color.White) {
    when (kind) {
        GTKind.VISUAL -> {
            drawRoundRect(c, Offset(3f, 3f), Size(18f, 18f), CornerRadius(3f), style = Stroke(2.2f))
            drawLine(c, Offset(3f, 9.5f), Offset(21f, 9.5f), 2f)
            listOf(6f to 5f, 6f to 12f, 11f to 12f, 14f to 16f).forEach { (x, y) ->
                drawRoundRect(c, Offset(x, y), Size(4f, 2.6f), CornerRadius(1.3f))
            }
        }
        GTKind.MENTAL -> fill("M9 3a4 4 0 0 0-4 4 4 4 0 0 0-2 7 4 4 0 0 0 4 6h2V3zM15 3a4 4 0 0 1 4 4 4 4 0 0 1 2 7 4 4 0 0 1-4 6h-2V3z", c)
        GTKind.MULDIV -> {
            line("M4 4l7 7M11 4l-7 7M13 17h8", c, 2.6f)
            drawCircle(c, 1.6f, Offset(17f, 13.5f)); drawCircle(c, 1.6f, Offset(17f, 20.5f))
        }
        GTKind.FLASH -> fill("M14 1 4 14h7l-2 9 11-14h-7z", c)
        GTKind.LISTEN -> {
            fill("M3 9h4l5-4v14l-5-4H3z", c); line("M16 8.5a5 5 0 0 1 0 7M18.5 6a8.5 8.5 0 0 1 0 12", c, 2f)
        }
    }
}

/** The mockup star (viewBox -10..10) centred on [center], [r] = half its size. */
internal fun DrawScope.star(center: Offset, r: Float, c: Color) {
    withTransform({ translate(center.x, center.y); scale(r / 10f, r / 10f, Offset.Zero) }) {
        fill("M0-9 2.6-3.6 8.6-2.8 4.2 1.4 5.3 7.3 0 4.5-5.3 7.3-4.2 1.4-8.6-2.8-2.6-3.6Z", c)
    }
}

/** The lock (16 units). */
internal fun DrawScope.lock(c: Color) {
    drawRoundRect(c, Offset(3f, 7f), Size(10f, 8f), CornerRadius(2f))
    drawPath(P.of("M5 7V5a3 3 0 0 1 6 0v2"), c, style = Stroke(2f))
}

/** The title medal (24 x 26 units). */
internal fun DrawScope.medal() {
    fill("M6 0h5l3 9H9z", GTBlue); fill("M18 0h-5l-3 9h5z", GTPink)
    drawCircle(GTGold, 9f, Offset(12f, 16f)); drawCircle(Color(0xFFFFD966), 6f, Offset(12f, 16f))
}

/** The "My certificates" icon (18 x 16 units). */
internal fun DrawScope.certIcon() {
    drawRoundRect(Color(0xFFFFE6EF), Offset(1f, 1f), Size(16f, 11f), CornerRadius(2f))
    drawRoundRect(GTPink, Offset(1f, 1f), Size(16f, 11f), CornerRadius(2f), style = Stroke(1.6f))
    line("M4 4.5h7M4 7.5h5", GTPink, 1.4f)
    drawCircle(GTPink, 2.6f, Offset(13f, 9f))
}

/** The eye of the abacus-mode chip (16 units); [off] crosses it out. */
internal fun DrawScope.eye(c: Color, off: Boolean) {
    drawPath(P.of("M1 8s2.6-5 7-5 7 5 7 5-2.6 5-7 5-7-5-7-5z"), c, style = Stroke(1.8f))
    drawCircle(c, 2.2f, Offset(8f, 8f))
    if (off) line("M2 14 14 2", c, 1.8f)
}

/** Rules row icons (14 units). */
internal fun DrawScope.target(c: Color) {
    drawCircle(c, 5.6f, Offset(7f, 7f), style = Stroke(1.6f)); drawCircle(c, 2.2f, Offset(7f, 7f))
}

internal fun DrawScope.clock(c: Color) {
    drawCircle(c, 5.6f, Offset(7f, 7f), style = Stroke(1.6f)); line("M7 4v3.2l2 1.4", c, 1.6f)
}

/** Play triangle (14 units) and the Premium crown (14 x 12 units). */
internal fun DrawScope.play(c: Color) = fill("M3 1.5v11l9-5.5z", c)
internal fun DrawScope.smallCrown(c: Color) = fill("M1 3l3 3 3-5 3 5 3-3-1 8H2z", c)

/** The speaker of the listen part (24 units), [wave] 0..1 lights the sound waves one after the other. */
internal fun DrawScope.speaker(c: Color, wave: Float) {
    fill("M3 9h4l5-4v14l-5-4H3z", c)
    drawPath(P.of("M16 8.5a5 5 0 0 1 0 7"), c.copy(alpha = if (wave > 0.2f) 1f else 0.25f), style = Stroke(2f, cap = StrokeCap.Round))
    drawPath(P.of("M18.5 6a8.5 8.5 0 0 1 0 12"), c.copy(alpha = if (wave > 0.6f) 1f else 0.25f), style = Stroke(2f, cap = StrokeCap.Round))
}

/** A Canvas of [w] x [h] dp that draws [body] in a [units]-wide viewBox (height follows the aspect). */
@Composable
internal fun GTGlyph(w: Dp, h: Dp, units: Float, modifier: Modifier = Modifier, body: DrawScope.() -> Unit) {
    Canvas(modifier.size(w, h)) { inBox(0f, 0f, size.width, units, body) }
}

// ─── The scene behind the map and the start screen ───

private val farHill = "M0 200 Q70 160 150 185 T300 175 T460 180 T626 165 V282 H0Z"
private val nearHill = "M0 238 Q110 205 230 228 T470 222 T626 215 V282 H0Z"
private val spots = listOf(Triple(262f, 16f, .4f), Triple(452f, 20f, .4f), Triple(22f, 232f, .45f), Triple(586f, 236f, .45f), Triple(70f, 190f, .3f), Triple(548f, 180f, .3f))

/**
 * The world of [grade]: sky gradient, two drifting clouds, a far and a near hill and six twinkling world icons. The mockup's 626 x 282 frame is stretched over the whole screen; colours glide to the next world (0.7 s).
 * [decorate] false = no twinkling icons (the start screen).
 */
@Composable
internal fun GTScene(grade: GTGrade, modifier: Modifier = Modifier, decorate: Boolean = true) {
    val spec = tween<Color>(700, easing = FastOutSlowInEasing)
    val skyTop by animateColorAsState(Color(grade.skyTop), spec, label = "gtSkyTop")
    val skyBottom by animateColorAsState(Color(grade.skyBottom), spec, label = "gtSkyBottom")
    val far by animateColorAsState(Color(grade.farHill), spec, label = "gtFar")
    val near by animateColorAsState(Color(grade.nearHill), spec, label = "gtNear")
    val iconColor by animateColorAsState(grade.c(), spec, label = "gtIconColor")
    val loop = rememberInfiniteTransition(label = "gtScene")
    val cloudA by loop.animateFloat(0f, 1f, infiniteRepeatable(tween(38_000, easing = LinearEasing)), label = "gtCloudA")
    val cloudB by loop.animateFloat(0f, 1f, infiniteRepeatable(tween(52_000, easing = LinearEasing)), label = "gtCloudB")
    val tw by loop.animateFloat(0f, 1f, infiniteRepeatable(tween(4_000, easing = LinearEasing)), label = "gtTwinkle")
    val dusk = com.jigar.me.ui.view.ab.LocalAbColors.current.isDark
    Canvas(modifier.fillMaxSize().drawWithContent { drawContent(); if (dusk) drawRect(Color(0xFF1C1C1E).copy(alpha = 0.72f)) }) {
        val sx = size.width / 626f
        val sy = size.height / 282f
        drawRect(Brush.verticalGradient(listOf(skyTop, skyBottom)))
        if (decorate) {
            spots.forEachIndexed { k, (x, y, a) ->
                // each icon breathes on its own beat (2 s + 0.4 s per icon in the mockup)
                val period = 2f + k * 0.4f
                val phase = ((tw * 4f) % period) / period
                val wave = (kotlin.math.cos(phase * 2 * Math.PI).toFloat() + 1f) / 2f   // 1 -> 0 -> 1
                val alpha = (0.3f + 0.6f * wave) / 0.9f * a
                val sc = 0.6f + 0.4f * wave
                val side = 24f * 0.9f * minOf(sx, sy)
                val cx = (x + 12f * 0.9f) * sx
                val cy = (y + 12f * 0.9f) * sy
                withTransform({ scale(sc, sc, Offset(cx, cy)) }) {
                    inBox(cx - side / 2f, cy - side / 2f, side) { worldIcon(grade.icon, iconColor.copy(alpha = alpha)) }
                }
            }
        }
        fun cloud(t: Float, y: Float, a: Float, startShift: Float) {
            val x = ((t + startShift) % 1f) * 840f - 120f
            translate(x * sx, y * sy) {
                val k = minOf(sx, sy)
                val w = Color.White.copy(alpha = a)
                drawCircle(w, 11f * k, Offset(0f, 0f)); drawCircle(w, 14f * k, Offset(13f * k, -5f * k)); drawCircle(w, 10f * k, Offset(27f * k, 0f))
                drawRoundRect(w, Offset(-5f * k, 0f), Size(37f * k, 9f * k), CornerRadius(4.5f * k))
            }
        }
        cloud(cloudA, 70f, 0.85f, 8f / 38f)
        cloud(cloudB, 110f, 0.6f, 30f / 52f)
        scale(sx, sy, Offset.Zero) {
            drawPath(P.of(farHill), far)
            drawPath(P.of(nearHill), near)
        }
    }
}

// ─── A small abacus for the start screen's wide tiles (shown / hidden readout above it) ───

/** Three rods with hexagon beads set to 7, 3, 5 (the mockup's "735"), drawn to fill the canvas. */
@Composable
internal fun GTMiniAbacus(modifier: Modifier = Modifier) {
    val night = LocalGTPalette.current.night
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val rodColors = listOf(Color(0xFF388E3C), Color(0xFFA4B42B), Color(0xFFF57C00))   // the app's place colours: hundreds, tens, ones
        val beadColors = listOf(Color(0xFFFFC107), Color(0xFFFB8C00), Color(0xFFF48FB1))
        val values = listOf(7, 3, 5)
        val frame = h * 0.05f
        // no board inside the frame, the tile shows through, like the test's abacus (owner 2026-12-11 "remove background of abacus")
        // the rods run the full height under the frame, so they meet its inner side at top and bottom (owner 2026-12-11)
        for (i in 0 until 3) {
            val cx = w * (i + 0.5f) / 3f
            drawLine(rodColors[i], Offset(cx, 0f), Offset(cx, h), w * 0.02f)
        }
        drawRoundRect(Color(0xFFB8702E), Offset.Zero, size, CornerRadius(h * 0.08f), style = Stroke(frame))
        val top = frame
        val bottom = h - frame
        val slot = (bottom - top) / 7.6f
        val beamY = top + slot * 2f
        val lowerTop = beamY + slot * 0.6f
        for (i in 0 until 3) {
            val cx = w * (i + 0.5f) / 3f
            val bw = w / 3f * 0.78f
            // the beads that make 735 in full colour, the others lighter (owner 2026-12-10), so the value reads at a glance
            fun bead(y: Float, active: Boolean) {
                // resting: paler by day, a clean light gray in Dark (the darkened colour looked muddy, owner 2026-12-11)
                val fill = if (active) beadColors[i] else if (night) Color(0xFF9A9AA0) else androidx.compose.ui.graphics.lerp(beadColors[i], Color.White, 0.6f)
                val hh = slot * 0.92f
                val p = Path().apply {
                    moveTo(cx - bw / 2f, y + hh / 2f); lineTo(cx - bw / 4f, y); lineTo(cx + bw / 4f, y); lineTo(cx + bw / 2f, y + hh / 2f)
                    lineTo(cx + bw / 4f, y + hh); lineTo(cx - bw / 4f, y + hh); close()
                }
                drawPath(p, fill)
                drawPath(p, fill.copy(red = fill.red * 0.8f, green = fill.green * 0.8f, blue = fill.blue * 0.8f), style = Stroke(w * 0.012f))
            }
            val v = values[i]
            bead(if (v >= 5) beamY - slot else top, active = v >= 5)
            val up = v % 5
            for (j in 0 until 4) bead(if (j < up) lowerTop + j * slot else bottom - (4 - j) * slot, active = j < up)
        }
        // the beam last, so the rods pass behind it as on a real abacus (owner 2026-12-10: rods were drawn over the beam)
        drawRect(Color(0xFFB8702E), Offset(0f, beamY), Size(w, slot * 0.6f))
    }
}
