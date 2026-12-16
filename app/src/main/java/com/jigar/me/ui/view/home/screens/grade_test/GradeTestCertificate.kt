package com.jigar.me.ui.view.home.screens.grade_test

import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.runtime.CompositionLocalProvider
import android.app.Activity
import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.provider.MediaStore
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.jigar.me.R
import com.jigar.me.ui.view.ab.AbButton
import com.jigar.me.ui.view.ab.AbIconButton
import com.jigar.me.ui.view.ab.AbPopupCard
import com.jigar.me.ui.view.ab.AbPopupLayer
import com.jigar.me.ui.view.ab.AbShrinkText
import com.jigar.me.ui.view.ab.AbSize
import com.jigar.me.ui.view.ab.AbSound
import com.jigar.me.ui.view.ab.AbTextField
import com.jigar.me.ui.view.ab.AbTone
import com.jigar.me.ui.view.ab.AppDirection
import com.jigar.me.ui.view.ab.LocalAbScale
import com.jigar.me.ui.view.ab.LtrIsland
import com.jigar.me.ui.view.ab.abFixedStyle
import com.jigar.me.ui.view.ab.abSquash
import com.jigar.me.utils.LanguageManager
import com.jigar.me.utils.inAppLanguage
import com.jigar.me.utils.LocalizedNumberFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

/** Everything printed on a certificate, already in the app's language. */
internal data class GTCertText(
    val title: String,
    val ribbon: String,
    val given: String,
    val forPassing: String,
    val gradeLine: String,
    val score: String,
    val dateLabel: String,
    val date: String,
    val scan: String,
    val sealWord: String,
    val sealNumber: String,
    val rtl: Boolean,
    /** "Awarded by the Vedaavi Abacus app … Not an official qualification." (owner 2026-12-16) */
    val disclaimer: String = "",
)

/** The texts of the certificate of [record] for [name] (composable: reads the app's strings and language). */
@Composable
internal fun gtCertText(record: GTRecord, name: String): Pair<GTCertText, String> {
    val n = record.grade
    val (word, number, suffix) = gradeParts(n)
    val tag = LanguageManager.currentTag()
    val locale = LocalizedNumberFormat.latinDigits(Locale.forLanguageTag(LanguageManager.localeTag(tag)))
    val date = remember(record.playedAt, tag) { DateFormat.getDateInstance(DateFormat.LONG, locale).format(Date(record.playedAt)) }
    val text = GTCertText(
        title = stringResource(R.string.grade_test_cert_title),
        ribbon = stringResource(R.string.grade_test_cert_ribbon),
        given = stringResource(R.string.grade_test_cert_given),
        forPassing = stringResource(R.string.grade_test_cert_for),
        gradeLine = "${gradeLabel(n)} · ${stringResource(nameRes(n))}",
        score = stringResource(R.string.grade_test_cert_score, "${record.right} / ${record.total}"),
        dateLabel = stringResource(R.string.grade_test_cert_date),
        date = date,
        scan = stringResource(R.string.grade_test_cert_scan),
        sealWord = word.ifEmpty { suffix }.uppercase(locale),
        sealNumber = number,
        rtl = LocalLayoutDirection.current == LayoutDirection.Rtl,
        disclaimer = stringResource(R.string.grade_test_cert_disclaimer),
    )
    return text to name
}

/**
 * Draws the certificate (mockups/certificate.html, 640 x 452 units) on a 1280 x 904 picture: cream paper, ink frame, two
 * abacus rods, confetti, the app's logo in its language, the title, the ribbon, the child's name (shrinks to fit), the grade,
 * stars + score, the QR to the website, the date and the gold seal. Ribbon and seal tails take the grade's colour.
 */
internal object GTCertificatePainter {
    const val W = 1280
    const val H = 904
    private const val K = 2f

    private val RB = listOf(0xFFF57C00, 0xFFAFB42B, 0xFF388E3C, 0xFF00796B, 0xFF0097A7, 0xFF1976D2, 0xFF303F9F).map { Color(it) }

    private val QR = listOf(
        "0000000000000000000000000000000", "0111111100011111001110011111110", "0100000100101001111001010000010",
        "0101110101100001110100010111010", "0101110101000011001010010111010", "0101110101100001010111010111010",
        "0100000101100100111100010000010", "0111111101010101010101011111110", "0000000001110001010011000000000",
        "0101111100000011001001011111000", "0100000001101001011111011100010", "0111110101000010101001001000000",
        "0111111010111000000000000110100", "0100101101110000111000000011000", "0100000011000110011111011100010",
        "0010101100001011100001101111000", "0100101011010010010000010100100", "0010101110111101101100100011000",
        "0111010010011000011111111101010", "0100001100000000111000010001000", "0101000010010101010001110100100",
        "0100011101101100011001111101110", "0000000001000111000101000111110", "0111111100111111111011010111000",
        "0100000101100010010011000100010", "0101110101011001001001111101000", "0101110101010010000110000011110",
        "0101110101100111100010011111100", "0100000100110110110001001110100", "0111111101110011111010110101000",
        "0000000000000000000000000000000",
    )

    private val paths = HashMap<String, androidx.compose.ui.graphics.Path>()
    private fun p(d: String) = paths.getOrPut(d) { PathParser().parsePathString(d).toPath() }

    @Volatile private var bold: Typeface? = null
    @Volatile private var semi: Typeface? = null
    private fun bold(c: Context): Typeface = bold ?: (runCatching { ResourcesCompat.getFont(c, R.font.baloo2_extrabold) }.getOrNull() ?: Typeface.DEFAULT_BOLD).also { bold = it }
    private fun semi(c: Context): Typeface = semi ?: (runCatching { ResourcesCompat.getFont(c, R.font.baloo2_semibold) }.getOrNull() ?: Typeface.DEFAULT).also { semi = it }

    fun render(context: Context, record: GTRecord, name: String, t: GTCertText): Bitmap {
        val grade = GradeTestContent.grade(record.grade)
        val bitmap = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val canvas = androidx.compose.ui.graphics.Canvas(bitmap.asImageBitmap())
        val logo = runCatching { BitmapFactory.decodeResource(context.inAppLanguage().resources, R.drawable.logo) }.getOrNull()
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, canvas, Size(W.toFloat(), H.toFloat())) {
            scale(K, K, Offset.Zero) { paint(context, grade, record, name, t) }
            // the app's logo in its language: top 30, 50 high, centred (drawn in pixels for a sharp picture)
            if (logo != null && logo.height > 0) {
                val h = (50f * K).toInt()
                val w = h * logo.width / logo.height
                drawImage(
                    logo.asImageBitmap(), srcOffset = androidx.compose.ui.unit.IntOffset.Zero,
                    srcSize = androidx.compose.ui.unit.IntSize(logo.width, logo.height),
                    dstOffset = androidx.compose.ui.unit.IntOffset(W / 2 - w / 2, (30f * K).toInt()),
                    dstSize = androidx.compose.ui.unit.IntSize(w, h),
                    filterQuality = androidx.compose.ui.graphics.FilterQuality.High,
                )
            }
        }
        logo?.recycle()
        return bitmap
    }

    private fun DrawScope.paint(context: Context, grade: GTGrade, record: GTRecord, name: String, t: GTCertText) {
        val ink = GTInk
        // paper
        drawRect(
            Brush.radialGradient(
                0f to Color.White, 0.55f to Color(0xFFFFFBEF), 1f to Color(0xFFFFF3D6),
                center = Offset(320f, 135.6f), radius = 450f,
            ),
            Offset.Zero, Size(640f, 452f),
        )
        // frames
        drawRoundRect(ink, Offset(12f, 12f), Size(616f, 428f), CornerRadius(12f), style = Stroke(8f))
        drawRoundRect(Color(0xFFFFC53D), Offset(23f, 23f), Size(594f, 406f), CornerRadius(9f), style = Stroke(2f))
        // the two rods
        rod(42f, 0, heavenDown = false, up = 3)
        rod(598f, 3, heavenDown = true, up = 2)
        // confetti + sparkles
        listOf(
            listOf(70f, 40f, 0xFFF5538A, 20f), listOf(110f, 60f, 0xFFFFC53D, -30f), listOf(530f, 44f, 0xFF3F5CE0, 40f),
            listOf(566f, 70f, 0xFF2FC48D, -15f), listOf(86f, 300f, 0xFF7E5CF0, 25f), listOf(548f, 260f, 0xFFF5538A, -35f),
            listOf(150f, 92f, 0xFF2FC48D, 10f), listOf(488f, 98f, 0xFFFFC53D, 60f),
        ).forEach { c ->
            val x = c[0] as Float; val y = c[1] as Float
            rotate(c[3] as Float, Offset(x + 4f, y + 2f)) {
                drawRoundRect(Color(c[2] as Long).copy(alpha = 0.8f), Offset(x, y), Size(9f, 5f), CornerRadius(1.5f))
            }
        }
        listOf(124f to 36f, 514f to 124f, 96f to 170f, 560f to 200f).forEach { (x, y) ->
            translate(x, y) { drawPath(p("M0 -6l1.6 4.4 4.4 1.6-4.4 1.6-1.6 4.4-1.6-4.4-4.4-1.6 4.4-1.6z"), GTGold) }
        }
        val bold = bold(context)
        val semi = semi(context)
        // title
        text(t.title, 320f, 80f, 31f, bold, ink, maxW = 500f, lineHeight = 1.1f, spacing = 0.3f)
        // ribbon
        translate(195f, 120f) {
            drawPath(p("M0 6h26v22H0l8-11z"), grade.dark())
            drawPath(p("M250 6h-26v22h26l-8-11z"), grade.dark())
            drawPath(p("M14 0h222v22H14z"), grade.c())
        }
        text(t.ribbon, 320f, 120f, 13f, bold, Color.White, maxW = 206f, lineHeight = 22f / 13f, spacing = 2.5f)
        // given to
        text(t.given, 320f, 158f, 14f, semi, GTInk2, maxW = 480f)
        // the name, shrinking by 2 until it fits 430
        var size = 48f
        while (size > 26f && measure(name, size, bold, 0f) > 430f) size -= 2f
        text(
            name, 320f, 176f, size, bold, ink, maxW = 430f, lineHeight = 1.15f * 48f / size,
            gradient = listOf(GTBlue, GTPurple, GTPink),
        )
        // 21 dots
        var dx = 320f - 116f
        for (i in 0 until 21) {
            val d = if (i % 7 == 3) 8f else 6f
            drawCircle(RB[i % 7], d / 2f, Offset(dx + d / 2f, 240f))
            dx += d + 5f
        }
        // for passing (world) Grade 3 · Small friends
        forPassingLine(t, grade, semi, bold)
        // stars + score
        val pillText = measure(t.score, 15f, bold, 0f).coerceAtMost(200f)
        val pillW = pillText + 28f + 4f
        val groupW = 90f + 10f + pillW
        val gx = 320f - groupW / 2f
        val starY = 282f
        listOf(Triple(26f, -12f, 0), Triple(34f, 0f, 1), Triple(26f, 12f, 2)).fold(gx) { x, (s, r, i) ->
            val on = record.stars > i
            val cy = starY + 34f - s / 2f
            rotate(r, Offset(x + s / 2f, cy)) {
                translate(x + s / 2f, cy) {
                    scale(s / 20f, s / 20f, Offset.Zero) {
                        val star = p("M0-9 2.6-3.6 8.6-2.8 4.2 1.4 5.3 7.3 0 4.5-5.3 7.3-4.2 1.4-8.6-2.8-2.6-3.6Z")
                        drawPath(star, if (on) GTGold else Color(0xFFEFE7CF))
                        drawPath(star, Color(0xFFE0A800), style = Stroke(0.8f))
                    }
                }
            }
            x + s + 2f
        }
        val px = gx + 100f
        val py = starY + 34f - 32f / 2f
        drawRoundRect(Color.White, Offset(px, py), Size(pillW, 32f), CornerRadius(16f))
        drawRoundRect(Color(0xFFF1E3B5), Offset(px + 1f, py + 1f), Size(pillW - 2f, 30f), CornerRadius(15f), style = Stroke(2f))
        text(t.score, px + pillW / 2f, py, 15f, bold, ink, maxW = pillW - 28f, lineHeight = 32f / 15f)
        // QR + "Scan to learn abacus"
        drawRoundRect(Color.White, Offset(60f, 338f), Size(70f, 70f), CornerRadius(10f))
        drawRoundRect(Color(0xFFE8E2F7), Offset(61f, 339f), Size(68f, 68f), CornerRadius(9f), style = Stroke(2f))
        val cell = 60f / 31f
        QR.forEachIndexed { r, row ->
            row.forEachIndexed { c, v ->
                if (v == '1') drawRect(Color(0xFF1E1B4B), Offset(65f + c * cell, 343f + r * cell), Size(cell + 0.05f, cell + 0.05f))
            }
        }
        text(t.scan, 138f, 356f, 12f, bold, ink, maxW = 112f, align = Paint.Align.LEFT, lineHeight = 1.2f)
        text("abacus.vedaavi.com", 138f, 371f, 11f, semi, GTInk2, maxW = 112f, align = Paint.Align.LEFT, lineHeight = 1.2f)
        // date
        text(t.date, 320f, 350f, 15f, bold, ink, maxW = 150f, lineHeight = 1.2f)
        drawRect(ink.copy(alpha = 0.25f), Offset(245f, 372f), Size(150f, 2f))
        text(t.dateLabel, 320f, 376f, 11f, semi, GTInk2, maxW = 150f, lineHeight = 1.2f)
        // seal
        translate(486f, 304f) { seal(grade, t, bold) }
        // between the QR block and the seal, above the gold frame (as iOS: top 401, 300 wide, 9.5): an app certificate,
        // not an official one. One line when it fits, else two at the space nearest the middle.
        if (t.disclaimer.isNotEmpty()) {
            // up to 10% smaller stays one line (as on iOS, where English fits one line)
            val lines = if (measure(t.disclaimer, 9.5f, semi, 0f) <= 330f) listOf(t.disclaimer) else twoLines(t.disclaimer)
            val top = if (lines.size == 1) 407f else 401f
            lines.forEachIndexed { i, line -> text(line, 320f, top + i * 12f, 9.5f, semi, GTInk2, maxW = 300f, lineHeight = 12f / 9.5f) }
        }
    }

    /**
     * [text] in two lines, split at the break nearest the middle: a space (dropped), or after 。、， (Chinese, Japanese:
     * the only space in "Vedaavi Abacusアプリ…" is far from the middle). No break: at the middle letter. iOS: GTStartText.
     */
    internal fun twoLines(text: String): List<String> {
        if (text.length < 2) return listOf(text)
        val mid = text.length / 2
        // (end of line 1, start of line 2)
        val breaks = text.indices.mapNotNull { i ->
            when (text[i]) {
                ' ' -> i to i + 1
                '。', '、', '，' -> (i + 1) to (i + 1)
                else -> null
            }
        }.filter { (end, start) -> text.substring(0, end).isNotBlank() && text.substring(start).isNotBlank() }
        val (end, start) = breaks.minByOrNull { kotlin.math.abs(it.first - mid) } ?: (mid to mid)
        return listOf(text.substring(0, end), text.substring(start))
    }

    private fun DrawScope.rod(x: Float, shift: Int, heavenDown: Boolean, up: Int) {
        drawRoundRect(Color(0xFFD9B47A), Offset(x - 2f, 40f), Size(4f, 226f), CornerRadius(2f))
        listOf(36f, 106f, 262f).forEach { y -> drawRoundRect(Color(0xFFB98A4E), Offset(x - 19f, y), Size(38f, 7f), CornerRadius(3.5f)) }
        bead(x, if (heavenDown) 94f else 54f, RB[shift % 7])
        for (i in 0 until 4) {
            val y = if (i < up) 124f + i * 20f else 250f - (3 - i) * 20f
            bead(x, y, RB[(i + 1 + shift) % 7])
        }
    }

    private fun DrawScope.bead(x: Float, y: Float, c: Color) {
        translate(x - 17f, y - 9f) {
            drawPath(p("M0 9 8 0h18l8 9-8 9H8z"), c)
            drawPath(p("M3 7 9 2h16l5 5z"), Color.White.copy(alpha = 0.35f))
            drawLine(Color.Black.copy(alpha = 0.08f), Offset(0f, 9f), Offset(34f, 9f), 1f)
        }
    }

    private fun DrawScope.seal(grade: GTGrade, t: GTCertText, bold: Typeface) {
        drawPath(p("M30 70 18 116l14-8 8 12 10-44z"), grade.c())
        drawPath(p("M66 70l12 46-14-8-8 12-10-44z"), grade.dark())
        for (i in 0 until 18) {
            val a = i / 18.0 * Math.PI * 2
            drawCircle(Color(0xFFF2B92C), 6f, Offset(48f + 38f * cos(a).toFloat(), 48f + 38f * sin(a).toFloat()))
        }
        drawCircle(Brush.linearGradient(listOf(Color(0xFFFFE07A), Color(0xFFF2B92C)), Offset(14f, 14f), Offset(82f, 82f)), 34f, Offset(48f, 48f))
        drawCircle(Color(0xFFFFF6D6), 27f, Offset(48f, 48f))
        drawCircle(Color(0xFFE0A800), 27f, Offset(48f, 48f), style = Stroke(1.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 3f))))
        if (t.sealWord.isNotEmpty()) baseline(t.sealWord, 48f, 40f, 11f, bold, Color(0xFFB07800), maxW = 46f, spacing = 1.5f)
        val numSize = if (t.sealNumber.length > 1) 26f else 30f
        baseline(t.sealNumber, 48f, if (t.sealWord.isEmpty()) 60f else 67f, numSize, bold, GTInk, maxW = 48f)
    }

    private fun DrawScope.forPassingLine(t: GTCertText, grade: GTGrade, semi: Typeface, bold: Typeface) {
        val gap = 6f
        var a = measure(t.forPassing, 15f, semi, 0f)
        var b = measure(t.gradeLine, 17f, bold, 0f)
        var aSize = 15f
        var bSize = 17f
        val maxW = 480f
        val total = a + gap + 22f + gap + b
        if (total > maxW) {
            val k = ((maxW - 22f - 2 * gap) / (a + b)).coerceAtLeast(0.5f)
            aSize *= k; bSize *= k; a *= k; b *= k
        }
        val w = a + gap + 22f + gap + b
        var x = 320f - w / 2f
        val top = 250f
        val rowH = 24f
        // left to right, or right to left in Arabic
        val pieces = listOf(0, 1, 2).let { if (t.rtl) it.reversed() else it }
        for (piece in pieces) when (piece) {
            0 -> { text(t.forPassing, x, top + (rowH - 15f * 1.5f) / 2f, aSize, semi, GTInk2, maxW = a + 1f, align = Paint.Align.LEFT, lineHeight = 1.5f * 15f / aSize); x += a + gap }
            1 -> {
                drawCircle(grade.c(), 11f, Offset(x + 11f, top + rowH / 2f))
                translate(x + 4f, top + rowH / 2f - 7f) { scale(14f / 24f, 14f / 24f, Offset.Zero) { worldIcon(grade.icon, Color.White) } }
                x += 22f + gap
            }
            else -> { text(t.gradeLine, x, top + (rowH - 17f * 1.4f) / 2f, bSize, bold, GTInk, maxW = b + 1f, align = Paint.Align.LEFT, lineHeight = 1.4f * 17f / bSize); x += b + gap }
        }
    }

    private fun paintFor(size: Float, face: Typeface, color: Color, spacing: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = face
        textSize = size
        this.color = color.toArgb()
        if (spacing != 0f) letterSpacing = spacing / size
    }

    private fun measure(text: String, size: Float, face: Typeface, spacing: Float): Float = paintFor(size, face, Color.Black, spacing).measureText(text)

    /**
     * Draws one line of [text] in a CSS-like line box that starts at [top] ([lineHeight] x size tall), centred on [x]
     * (or starting at [x] for LEFT). Shrinks to [maxW]. [gradient] paints it left to right.
     */
    private fun DrawScope.text(
        text: String, x: Float, top: Float, size: Float, face: Typeface, color: Color, maxW: Float,
        align: Paint.Align = Paint.Align.CENTER, lineHeight: Float = 1.25f, spacing: Float = 0f, gradient: List<Color>? = null,
    ) {
        val paint = paintFor(size, face, color, spacing)
        val w = paint.measureText(text)
        if (w > maxW && w > 0f) { paint.textSize = size * maxW / w; if (spacing != 0f) paint.letterSpacing = spacing / paint.textSize }
        val fm = paint.fontMetrics
        val box = size * lineHeight
        val base = top + (box - (fm.descent - fm.ascent)) / 2f - fm.ascent
        paint.textAlign = align
        if (gradient != null) {
            val tw = paint.measureText(text)
            val left = if (align == Paint.Align.CENTER) x - tw / 2f else x
            paint.shader = LinearGradient(left, 0f, left + tw, 0f, gradient.map { it.toArgb() }.toIntArray(), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        }
        drawContext.canvas.nativeCanvas.drawText(text, x, base, paint)
    }

    /** A centred line with its baseline at [y] (SVG text). */
    private fun DrawScope.baseline(text: String, x: Float, y: Float, size: Float, face: Typeface, color: Color, maxW: Float, spacing: Float = 0f) {
        val paint = paintFor(size, face, color, spacing)
        val w = paint.measureText(text)
        if (w > maxW && w > 0f) paint.textSize = size * maxW / w
        paint.textAlign = Paint.Align.CENTER
        drawContext.canvas.nativeCanvas.drawText(text, x, y, paint)
    }

    // ── share / save ──

    private fun file(context: Context, grade: Int): File {
        val dir = File(context.cacheDir, "GradeTest").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        return File(dir, "Abacus-Grade-$grade-certificate.png")
    }

    /** The share sheet with the certificate picture. Its own FileProvider (authority "<applicationId>.gradetest"). */
    /**
     * The share sheet with the certificate. [text] goes with the picture (WhatsApp caption, mail body); with a text Android shows a
     * small thumbnail instead of the big picture preview, so the apps are visible at once on a landscape phone.
     */
    fun share(activity: Activity, bitmap: Bitmap, grade: Int, text: String? = null): Boolean {
        val f = file(activity, grade)
        val ok = runCatching { FileOutputStream(f).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) } }.isSuccess
        if (!ok) return false
        val uri = runCatching { FileProvider.getUriForFile(activity, activity.packageName + ".gradetest", f) }.getOrNull() ?: return false
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            if (!text.isNullOrBlank()) putExtra(Intent.EXTRA_TEXT, text)
            // ClipData built by hand (ClipData.newUri asks the provider and crashed on the Xiaomi), so the share sheet can read it
            clipData = ClipData(f.name, arrayOf("image/png"), ClipData.Item(uri))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return runCatching { activity.startActivity(Intent.createChooser(send, null)) }.isSuccess
    }

    /** Saves to Pictures/Abacus (Android 10+, no permission). Returns false below Android 10 (then the caller shares). */
    fun saveToPhotos(context: Context, bitmap: Bitmap, grade: Int): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "Abacus-Grade-$grade-${System.currentTimeMillis()}.png")
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Abacus")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = runCatching { resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) }.getOrNull() ?: return false
        val ok = runCatching {
            resolver.openOutputStream(uri)?.use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) } ?: false
        }.getOrDefault(false)
        if (!ok) { runCatching { resolver.delete(uri, null, null) }; return false }
        values.clear()
        values.put(MediaStore.Images.Media.IS_PENDING, 0)
        runCatching { resolver.update(uri, values, null, null) }
        return true
    }
}

/**
 * The certificate popup: the picture (drawn once), paper confetti falling around it, Share, Save to photos and a close X.
 * The picture is ~62% of the screen height so the popup stays inside the 65% rule; the buttons sit on its right.
 */
@Composable
internal fun GTCertificatePopup(
    record: GTRecord,
    name: String,
    onShare: (Bitmap) -> Unit,
    onSave: (Bitmap) -> Boolean,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val s = LocalAbScale.current.factor
    val (text, _) = gtCertText(record, name)
    var picture by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(record, name, text) {
        picture = withContext(Dispatchers.Default) { runCatching { GTCertificatePainter.render(context, record, name, text) }.getOrNull() }
    }
    val image: ImageBitmap? = remember(picture) { picture?.asImageBitmap() }
    val grade = GradeTestContent.grade(record.grade)
    val guard = remember { GTPopupGuard(android.os.SystemClock.uptimeMillis()) }
    var saved by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize()) {
        AbPopupLayer(onScrimTap = { guard.run(onClose) }) { layerW, layerH, shown ->
            // never below 0: in a very small window (split screen) a negative size would crash
            val certH = minOf(layerH * 0.56f, (layerW - 260.dp * s) / 1.416f).coerceAtLeast(0.dp)
            val certW = certH * 1.416f
            AbPopupCard(
                width = certW + 200.dp * s,
                shown = shown,
                tone = grade.c(),
                lightBorderAlpha = 0.55f,
                padding = 12.dp * s,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(certW, certH).clip(RoundedCornerShape(10.dp * s)).background(Color(0xFFFFFBEF)),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (image != null) Image(image, null, Modifier.fillMaxSize())
                    }
                    Spacer(Modifier.width(12.dp * s))
                    Column(
                        Modifier.width(164.dp * s).height(certH),
                        verticalArrangement = Arrangement.spacedBy(10.dp * s),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopEnd) {
                            AbIconButton(Icons.Rounded.Close, tone = AbTone.Ghost, sound = AbSound.Back) { guard.run(onClose) }
                        }
                        Spacer(Modifier.weight(1f))
                        // labels shrink to fit (owner 2026-12-10 on the Xiaomi: "Save to photos" was cut to "Save to"; French is longer)
                        CompositionLocalProvider(LocalGTUnits provides GTUnits(s)) {
                            val shareOn = image != null
                            GTChunkyButton(
                                stringResource(R.string.grade_test_share), GTGreen, GTGreenEdge, Color.White, 42f, 16f,
                                Modifier.fillMaxWidth().alpha(if (shareOn) 1f else 0.55f), enabled = shareOn, horizontalPadding = 10f,
                                leading = { Icon(Icons.Rounded.Share, null, Modifier.size(18.dp * s), tint = Color.White) },
                            ) { guard.run { picture?.let(onShare) } }
                            val saveOn = image != null && !saved
                            GTChunkyButton(
                                stringResource(if (saved) R.string.grade_test_saved else R.string.grade_test_save_photos), GTBlue, GTBlueEdge,
                                Color.White, 42f, 16f, Modifier.fillMaxWidth().alpha(if (saveOn || saved) 1f else 0.55f), enabled = saveOn,
                                horizontalPadding = 10f,
                                leading = { Icon(if (saved) Icons.Rounded.Check else Icons.Rounded.Download, null, Modifier.size(18.dp * s), tint = Color.White) },
                            ) { guard.run { picture?.let { if (onSave(it)) saved = true } } }
                        }
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
        GTFallingConfetti()
    }
}

/** Paper pieces falling over the whole screen without end (the mockup's cFall), not taking taps. */
@Composable
internal fun GTFallingConfetti() {
    val loop = rememberInfiniteTransition(label = "gtFall")
    val t by loop.animateFloat(0f, 1f, infiniteRepeatable(tween(60_000, easing = LinearEasing)), label = "gtFallT")
    val colors = listOf(GTGold, GTPink, GTGreen, GTBlue, GTPurple)
    Canvas(Modifier.fillMaxSize()) {
        val sec = t * 60f
        for (i in 0 until 18) {
            val seed = i + 1
            val x = ((sin(seed * 12.9898) * 43758.5453) % 1.0 + 1.0) % 1.0
            val dur = 4f + (((sin(seed * 78.233) * 43758.5453) % 1.0 + 1.0) % 1.0).toFloat() * 3f
            val off = (((sin(seed * 39.425) * 43758.5453) % 1.0 + 1.0) % 1.0).toFloat() * 6f
            val p = ((sec + off) % dur) / dur
            val y = -30.dp.toPx() + p * (size.height + 60.dp.toPx())
            val px = (x * size.width).toFloat()
            val h = (4 + (seed % 5)).dp.toPx()
            rotate(p * 540f, Offset(px, y)) {
                drawRoundRect(colors[i % 5].copy(alpha = 0.85f), Offset(px - 4.dp.toPx(), y - h / 2f), Size(8.dp.toPx(), h), CornerRadius(2.dp.toPx()))
            }
        }
    }
}

/** The name popup: "Child's first name for the certificate", a text field (20 letters), Save (needs a name). */
@Composable
internal fun GTNamePopup(initial: String, onSave: (String) -> Unit, onClose: () -> Unit) {
    val s = LocalAbScale.current.factor
    var name by remember { mutableStateOf(initial) }
    // false: the app's own small keyboard (GTLetterKeyboard, inside the card) types the name. true: the globe key handed over to
    // the phone's keyboard (other languages and scripts); when that keyboard closes, the app's keyboard comes back. Languages not
    // written in A-Z start with the phone's keyboard (owner 2026-12-11, same as iOS).
    var phoneKeyboard by remember { mutableStateOf(GTName.startsOnPhoneKeyboard(LanguageManager.currentTag())) }
    val imeOpen = WindowInsets.ime.getBottom(androidx.compose.ui.platform.LocalDensity.current) > 0
    var imeSeen by remember { mutableStateOf(false) }
    LaunchedEffect(imeOpen, phoneKeyboard) {
        if (phoneKeyboard && imeOpen) imeSeen = true
        if (phoneKeyboard && !imeOpen && imeSeen) { imeSeen = false; phoneKeyboard = false }
    }
    // the keys' row height: the whole card stays about two thirds of the screen height
    val screenH = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp.toFloat()
    val rowH = minOf(36f * s, maxOf(26f, (screenH * 0.68f - 162f * s) / 4f)).dp
    // compact like the iPhone's (title + X, then the name and Save side by side, then the keys); with the phone's keyboard it sits
    // in the room above it and slides with it, the screen behind stays full size (owner 2026-12-11)
    GTPopup(tone = GTPurple, onDismiss = onClose, widthFraction = 0.70f, maxWidth = 580.dp, aboveKeyboard = true, padding = 14.dp, spacing = 10.dp) { guard ->
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp * s)) {
            Box(Modifier.size(32.dp * s).background(GTPurple, CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Edit, null, Modifier.size(17.dp * s), tint = Color.White)
            }
            AbShrinkText(
                stringResource(R.string.grade_test_name_title), abFixedStyle(17f * s), com.jigar.me.ui.view.ab.LocalAbColors.current.textPrimary,
                Modifier.weight(1f), minScale = 0.65f, maxLines = 2,
            )
            AbIconButton(Icons.Rounded.Close, tone = AbTone.Ghost, sound = AbSound.Back) { guard.run(onClose) }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp * s)) {
            if (phoneKeyboard) {
                AbTextField(
                    placeholder = stringResource(R.string.grade_test_name_hint),
                    text = name,
                    onTextChange = { name = it.take(GTName.MAX) },
                    modifier = Modifier.weight(1f),
                    keyboardType = KeyboardType.Text,
                    autoFocus = true,
                )
            } else {
                GTNameField(name, stringResource(R.string.grade_test_name_hint), Modifier.weight(1f))
            }
            AbButton(
                stringResource(R.string.grade_test_save), tone = AbTone.Success, size = AbSize.Medium,
                enabled = GTName.clean(name).isNotEmpty(),
            ) { guard.run { onSave(GTName.clean(name)) } }
        }
        if (!phoneKeyboard) {
            // the globe hands over to the phone's keyboard, the other keys type (GTName.type)
            GTLetterKeyboard(rowH) { key -> if (key == GTNameKey.Globe) phoneKeyboard = true else name = GTName.type(name, key) }
        }
    }
}

/**
 * My certificates: a small card per grade actually passed (seal, grade, stars, score, date); tap = the certificate.
 * "Edit name" (behind the grown-up question). Empty: "No certificates yet. Pass a grade to get one!".
 */
@Composable
internal fun GradeTestCertificates(
    progress: GTProgress,
    onBack: () -> Unit,
    onOpen: (GTRecord) -> Unit,
    onEditName: () -> Unit,
) {
    val s = LocalAbScale.current.factor
    val certs = progress.certificates
    val top = GradeTestContent.grade(maxOf(1, progress.highestPassed))
    GTPaletteFor(top) { Box(Modifier.fillMaxSize()) {
        GTScene(top, decorate = false)
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.exclude(WindowInsets.ime)).padding(top = com.jigar.me.data.local.data.DeviceInfo.screenTopPadding(), bottom = 10.dp * s)) {
            GTDesignFrameHeader(onBack, onEditName)
            Spacer(Modifier.height(10.dp * s))
            if (certs.isEmpty()) {
                Box(Modifier.fillMaxWidth().weight(1f).padding(horizontal = 14.dp * s), contentAlignment = Alignment.Center) {
                    Column(
                        Modifier.background(LocalGTPalette.current.card.copy(alpha = 0.95f), RoundedCornerShape(22.dp * s)).padding(horizontal = 28.dp * s, vertical = 20.dp * s),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        GTGlyph(54.dp * s, 48.dp * s, 18f) { certIcon() }
                        Spacer(Modifier.height(10.dp * s))
                        AppDirection {
                            Text(stringResource(R.string.grade_test_no_certs), style = abFixedStyle(18f * s), color = LocalGTPalette.current.ink, textAlign = TextAlign.Center)
                        }
                    }
                }
            } else {
                // all 10 grades, 5 a row: a certificate for each grade passed, a faded slot for the rest, so the page is never one
                // lonely card and the next goals show (owner 2026-12-11 "this page look like empty"). Sized to the room, never scrolls.
                BoxWithConstraints(Modifier.fillMaxWidth().weight(1f).padding(horizontal = 14.dp * s)) {
                    val gap = 10.dp * s
                    val cardW = minOf((maxWidth - gap * 4) / 5, (maxHeight - gap) / 2 * 1.3f, 190.dp * s)
                    val cardH = cardW / 1.3f
                    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(gap, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally) {
                        (1..10).chunked(5).forEach { line ->
                            LtrIsland {
                                Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                                    line.forEach { n ->
                                        val r = certs.firstOrNull { it.grade == n }
                                        if (r != null) GTCertCard(r, Modifier.size(cardW, cardH)) { onOpen(r) }
                                        else GTCertSlot(n, Modifier.size(cardW, cardH))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    } }
}

@Composable
private fun GTDesignFrameHeader(onBack: () -> Unit, onEditName: () -> Unit) {
    // the app's own top bar, placed like every screen's (owner 2026-12-10)
    com.jigar.me.ui.view.ab.AbTopBar(
        title = stringResource(R.string.grade_test_my_certificates),
        onBack = onBack,
        modifier = Modifier.padding(
            start = com.jigar.me.data.local.data.DeviceInfo.screenHorizontalPadding(),
            end = com.jigar.me.ui.view.home.theme.AppDimens.Dimens16,
        ),
    ) {
        // Compact: same text size as Small, a lower and narrower button (owner 2026-12-10: "edit name card make smaller")
        AbButton(stringResource(R.string.grade_test_edit_name), tone = AbTone.Secondary, size = AbSize.Compact, icon = Icons.Rounded.Edit, onClick = onEditName)
    }
}

/** A small certificate: cream paper, ink frame, the grade's ribbon, seal number, stars, score and date. */
@Composable
private fun GTCertCard(r: GTRecord, modifier: Modifier, onClick: () -> Unit) {
    val grade = GradeTestContent.grade(r.grade)
    val k = LocalAbScale.current.factor
    val tag = LanguageManager.currentTag()
    val locale = LocalizedNumberFormat.latinDigits(Locale.forLanguageTag(LanguageManager.localeTag(tag)))
    val date = remember(r.playedAt, tag) { DateFormat.getDateInstance(DateFormat.MEDIUM, locale).format(Date(r.playedAt)) }
    val shape = RoundedCornerShape(14.dp * k)
    // cream paper with an ink frame by day; the dark gray card with a gold frame in the app's Dark mode
    // (owner 2026-12-11 "card color not proper for dark mode")
    val pal = LocalGTPalette.current
    Box(
        modifier
            .shadow(6.dp * k, shape)
            .abSquash(face = if (pal.night) pal.card else Color(0xFFFFFBEF), edge = null, cornerRadius = 14.dp * k, edgeHeight = 0.dp, onClick = onClick)
            .border(3.dp * k, if (pal.night) GTGold.copy(alpha = 0.8f) else GTInk, shape)
            .padding(5.dp * k)
            .border(1.dp, if (pal.night) GTGold.copy(alpha = 0.4f) else GTGold, RoundedCornerShape(10.dp * k)),
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val u = maxWidth.value / 150f
            Column(Modifier.fillMaxSize().padding(horizontal = (6 * u).dp, vertical = (5 * u).dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.fillMaxWidth().height((20 * u).dp).background(grade.c(), RoundedCornerShape((5 * u).dp)), contentAlignment = Alignment.Center) {
                    AbShrinkText(gradeLabel(r.grade), abFixedStyle(12f * u), Color.White, Modifier.padding(horizontal = (4 * u).dp), minScale = 0.6f)
                }
                Spacer(Modifier.weight(1f))
                AppDirection {
                    AbShrinkText(stringResource(nameRes(r.grade)), abFixedStyle(12f * u), pal.ink, Modifier.fillMaxWidth(), minScale = 0.6f, textAlign = TextAlign.Center)
                }
                Row(horizontalArrangement = Arrangement.spacedBy((2 * u).dp), verticalAlignment = Alignment.CenterVertically) {
                    repeat(3) { i -> GTGlyph((15 * u).dp, (15 * u).dp, 20f) { star(Offset(10f, 10f), 10f, if (r.stars > i) GTGold else if (pal.night) GTStarOff else Color(0xFFEFE7CF)) } }
                }
                Text("${r.right} / ${r.total}", style = abFixedStyle(12f * u, tabular = true), color = pal.ink, maxLines = 1)
                Spacer(Modifier.weight(1f))
                AbShrinkText(date, abFixedStyle(10f * u, FontWeight.SemiBold), pal.ink2, minScale = 0.6f)
            }
        }
    }
}

/** A grade not passed yet on My certificates: a soft wash of the grade's colour (never plain white, owner 2026-12-11 "card
 *  background look plain"), its world picture big and faint in the corner, a dashed edge in its colour, the grade ribbon,
 *  its name and three clear empty stars. Not a button. */
@Composable
private fun GTCertSlot(n: Int, modifier: Modifier) {
    val k = LocalAbScale.current.factor
    val pal = LocalGTPalette.current
    val grade = GradeTestContent.grade(n)
    val tone = grade.c()
    val corner = 14.dp * k
    val shape = RoundedCornerShape(corner)
    val base = if (pal.night) pal.card else Color.White
    val top = androidx.compose.ui.graphics.lerp(base, tone, if (pal.night) 0.10f else 0.10f)
    val bottom = androidx.compose.ui.graphics.lerp(base, tone, if (pal.night) 0.22f else 0.26f)
    val dash = tone.copy(alpha = if (pal.night) 0.6f else 0.55f)
    // empty stars: solid, so they read on the wash (owner 2026-12-11 "star gray color not visible clear on disable card")
    val starOff = if (pal.night) Color(0xFF6E6E73) else Color(0xFFC4C2D6)
    Box(
        modifier
            .clip(shape)
            .background(Brush.verticalGradient(listOf(top, bottom)))
            .drawBehind {
                // the grade's world picture, big and faint (the whole picture, fixed-colour parts too), tucked into the bottom corner
                val side = minOf(size.width, size.height) * 0.38f   // from the card's size (owner 2026-12-11: "slight smaller")
                val cx = size.width - side * 0.44f
                val cy = size.height - side * 0.42f
                drawContext.canvas.saveLayer(
                    androidx.compose.ui.geometry.Rect(Offset.Zero, size),
                    androidx.compose.ui.graphics.Paint().apply { alpha = if (pal.night) 0.30f else 0.24f },
                )
                rotate(-12f, Offset(cx, cy)) {
                    inBox(cx - side / 2f, cy - side / 2f, side) { worldIcon(grade.icon, tone) }
                }
                drawContext.canvas.restore()
                val w = 1.5.dp.toPx() * k
                drawRoundRect(
                    dash, Offset(w / 2f, w / 2f), Size(size.width - w, size.height - w), CornerRadius(corner.toPx() - w / 2f),
                    style = Stroke(w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx() * k, 4.dp.toPx() * k))),
                )
            }
            .padding(5.dp * k),
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val u = maxWidth.value / 150f
            Column(Modifier.fillMaxSize().padding(horizontal = (6 * u).dp, vertical = (5 * u).dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.fillMaxWidth().height((20 * u).dp).background(tone.copy(alpha = if (pal.night) 0.6f else 0.8f), RoundedCornerShape((5 * u).dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    AbShrinkText(gradeLabel(n), abFixedStyle(12f * u), Color.White, Modifier.padding(horizontal = (4 * u).dp), minScale = 0.6f)
                }
                Spacer(Modifier.weight(1f))
                AppDirection {
                    AbShrinkText(stringResource(nameRes(n)), abFixedStyle(12f * u), pal.ink2, Modifier.fillMaxWidth(), minScale = 0.6f, textAlign = TextAlign.Center)
                }
                Row(horizontalArrangement = Arrangement.spacedBy((2 * u).dp), verticalAlignment = Alignment.CenterVertically) {
                    repeat(3) { GTGlyph((15 * u).dp, (15 * u).dp, 20f) { star(Offset(10f, 10f), 10f, starOff) } }
                }
                Spacer(Modifier.weight(1.4f))
            }
        }
    }
}
