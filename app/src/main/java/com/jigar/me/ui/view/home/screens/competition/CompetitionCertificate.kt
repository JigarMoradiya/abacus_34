package com.jigar.me.ui.view.home.screens.competition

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
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.jigar.me.R
import com.jigar.me.ui.view.ab.AbButton
import com.jigar.me.ui.view.ab.AbSize
import com.jigar.me.ui.view.ab.AbTone
import com.jigar.me.ui.view.ab.LocalAbScale
import com.jigar.me.ui.view.home.screens.grade_test.GTGold
import com.jigar.me.ui.view.home.screens.grade_test.GTPopup
import com.jigar.me.utils.extensions.findActivity
import java.io.File
import java.io.FileOutputStream
import kotlin.math.cos
import kotlin.math.sin

/** The texts on the certificate, in the app language. */
internal data class CPCertText(
    val event: String, val of: String, val award: String, val given: String, val name: String, val category: String,
    val score: String, val date: String, val dateLabel: String, val scan: String, val disclaimer: String,
)

/**
 * The championship certificate on a 1280 x 904 picture (640 x 452 units, like the Grade Test certificate and iOS
 * CompetitionCertificateView): cream paper, ink frame, logo, the event, the award in its colour, the child's name, the category
 * name (never "Paper B"), the age group, the score with the time, the date, the QR to the website and a gold seal.
 */
internal object CPCertificatePainter {
    const val W = 1280
    const val H = 904
    private const val K = 2f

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

    private val ink = Color(0xFF1E2470)
    private val ink2 = Color(0xFF5F64A0)

    fun tone(award: String?): Pair<Color, Color> = when (award) {
        "champion" -> Color(0xFFE0A800) to Color(0xFFA87C00)
        "runner_up_1", "runner_up_2" -> Color(0xFF3F5CE0) to Color(0xFF2A3FB0)
        // the result names (owner 2026-12-30), as the panel's chips
        "perfect" -> Color(0xFFE0303F) to Color(0xFFAD1F2D)
        "superstar" -> Color(0xFFD63C8F) to Color(0xFFA52470)
        "outstanding" -> Color(0xFF8E5CF7) to Color(0xFF6B3FD1)
        "excellent", "merit" -> Color(0xFF1E9E6E) to Color(0xFF147A54)
        "very_good" -> Color(0xFF1A9BD7) to Color(0xFF0F7EA8)
        "good_effort" -> Color(0xFFF08A24) to Color(0xFFB5600F)
        else -> Color(0xFF7E5CF0) to Color(0xFF5A3CC4)
    }

    fun texts(context: Context, r: CPResult): CPCertText {
        val age = context.getString(R.string.competition_age_group, CompetitionRules.ageGroupNumbers(r.ageGroup))
        return CPCertText(
            event = r.event.name.uppercase(),
            of = context.getString(R.string.competition_cert_of),
            award = context.getString(CompetitionRules.award(r.award)),
            given = context.getString(R.string.grade_test_cert_given),
            name = r.childName,
            category = context.getString(R.string.competition_cert_category, context.getString(CompetitionRules.categoryName(r.paper)), age),
            // a podium child's result name goes with the score ("Excellent · 36 / 40 right · 6 min"), owner 2026-12-30
            score = context.getString(R.string.competition_cert_score, "${r.right} / ${r.total}", CPDates.timeText(context, r.timeMs)).let { sc ->
                if (CompetitionRules.isPodium(r.award) && r.grade != null) "${context.getString(CompetitionRules.award(r.grade))} · $sc" else sc
            },
            date = CPDates.full(r.event.contestEndsAt),
            dateLabel = context.getString(R.string.grade_test_cert_date),
            scan = context.getString(R.string.grade_test_cert_scan),
            disclaimer = context.getString(R.string.competition_cert_disclaimer),
        )
    }

    @Volatile private var bold: Typeface? = null
    @Volatile private var semi: Typeface? = null
    private fun bold(c: Context): Typeface = bold ?: (runCatching { ResourcesCompat.getFont(c, R.font.baloo2_extrabold) }.getOrNull() ?: Typeface.DEFAULT_BOLD).also { bold = it }
    private fun semi(c: Context): Typeface = semi ?: (runCatching { ResourcesCompat.getFont(c, R.font.baloo2_semibold) }.getOrNull() ?: Typeface.DEFAULT).also { semi = it }

    fun render(context: Context, r: CPResult, t: CPCertText): Bitmap {
        val bitmap = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val canvas = androidx.compose.ui.graphics.Canvas(bitmap.asImageBitmap())
        val logo = runCatching { BitmapFactory.decodeResource(context.resources, R.drawable.logo) }.getOrNull()
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, canvas, Size(W.toFloat(), H.toFloat())) {
            scale(K, K, Offset.Zero) { paint(context, r, t) }
            if (logo != null && logo.height > 0) {
                val h = (44f * K).toInt()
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

    private fun DrawScope.paint(context: Context, r: CPResult, t: CPCertText) {
        val (main, dark) = tone(r.award)
        drawRect(
            Brush.radialGradient(0f to Color.White, 0.55f to Color(0xFFFFFBEF), 1f to Color(0xFFFFF3D6), center = Offset(320f, 135.6f), radius = 450f),
            Offset.Zero, Size(640f, 452f),
        )
        drawRoundRect(ink, Offset(12f, 12f), Size(616f, 428f), CornerRadius(12f), style = Stroke(8f))
        drawRoundRect(GTGold, Offset(23f, 23f), Size(594f, 406f), CornerRadius(9f), style = Stroke(2f))
        val b = bold(context)
        val sm = semi(context)
        text(t.event, 320f, 78f, 12f, b, Color(0xFFA87C00), maxW = 520f, spacing = 2f)
        text(t.of, 320f, 98f, 16f, b, ink2, maxW = 400f)
        text("🏆 " + t.award, 320f, 118f, 34f, b, main, maxW = 500f, lineHeight = 1.25f)
        text(t.given, 320f, 166f, 13f, sm, ink2, maxW = 480f)
        var size = 44f
        while (size > 26f && measure(t.name, size, b) > 430f) size -= 2f
        text(t.name, 320f, 184f, size, b, ink, maxW = 430f, lineHeight = 1.15f * 44f / size, gradient = listOf(Color(0xFF3F5CE0), Color(0xFF7E5CF0), Color(0xFFF5538A)))
        text(t.category, 320f, 242f, 16f, b, ink, maxW = 500f)
        // the score pill: right answers · time
        val pillW = measure(t.score, 15f, b).coerceAtMost(360f) + 32f
        val px = 320f - pillW / 2f
        drawRoundRect(Color.White, Offset(px, 274f), Size(pillW, 30f), CornerRadius(15f))
        drawRoundRect(Color(0xFFF1E3B5), Offset(px + 1f, 275f), Size(pillW - 2f, 28f), CornerRadius(14f), style = Stroke(2f))
        text(t.score, 320f, 274f, 15f, b, ink, maxW = pillW - 28f, lineHeight = 30f / 15f)
        // QR
        drawRoundRect(Color.White, Offset(60f, 338f), Size(70f, 70f), CornerRadius(10f))
        drawRoundRect(Color(0xFFE8E2F7), Offset(61f, 339f), Size(68f, 68f), CornerRadius(9f), style = Stroke(2f))
        val cell = 60f / 31f
        QR.forEachIndexed { row, line -> line.forEachIndexed { c, v -> if (v == '1') drawRect(Color(0xFF1E1B4B), Offset(65f + c * cell, 343f + row * cell), Size(cell + 0.05f, cell + 0.05f)) } }
        text(t.scan, 138f, 356f, 12f, b, ink, maxW = 112f, align = Paint.Align.LEFT, lineHeight = 1.2f)
        text("abacus.vedaavi.com", 138f, 371f, 11f, sm, ink2, maxW = 112f, align = Paint.Align.LEFT, lineHeight = 1.2f)
        // date
        text(t.date, 320f, 350f, 15f, b, ink, maxW = 150f, lineHeight = 1.2f)
        drawRect(ink.copy(alpha = 0.25f), Offset(245f, 372f), Size(150f, 2f))
        text(t.dateLabel, 320f, 376f, 11f, sm, ink2, maxW = 150f, lineHeight = 1.2f)
        // seal: tails in the award's colour, gold rosette, a trophy
        translate(486f, 304f) {
            val t1 = androidx.compose.ui.graphics.Path().apply { moveTo(30f, 70f); lineTo(18f, 116f); lineTo(32f, 108f); lineTo(40f, 120f); lineTo(50f, 76f); close() }
            val t2 = androidx.compose.ui.graphics.Path().apply { moveTo(66f, 70f); lineTo(78f, 116f); lineTo(64f, 108f); lineTo(56f, 120f); lineTo(46f, 76f); close() }
            drawPath(t1, main)
            drawPath(t2, dark)
            for (i in 0 until 18) {
                val a = i / 18.0 * Math.PI * 2
                drawCircle(Color(0xFFF2B92C), 6f, Offset(48f + 38f * cos(a).toFloat(), 48f + 38f * sin(a).toFloat()))
            }
            drawCircle(Brush.linearGradient(listOf(Color(0xFFFFE07A), Color(0xFFF2B92C)), Offset(14f, 14f), Offset(82f, 82f)), 34f, Offset(48f, 48f))
            drawCircle(Color(0xFFFFF6D6), 27f, Offset(48f, 48f))
            drawCircle(Color(0xFFE0A800), 27f, Offset(48f, 48f), style = Stroke(1.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 3f))))
            text("🏆", 48f, 30f, 26f, b, Color(0xFFB07800), maxW = 48f, lineHeight = 1.2f)
        }
        // one line when it fits, else two at the break nearest the middle (as the Grade Test certificate)
        if (t.disclaimer.isNotEmpty()) {
            val lines = if (measure(t.disclaimer, 9.5f, sm) <= 330f) listOf(t.disclaimer)
            else com.jigar.me.ui.view.home.screens.grade_test.GTCertificatePainter.twoLines(t.disclaimer)
            val top = if (lines.size == 1) 407f else 401f
            lines.forEachIndexed { i, line -> text(line, 320f, top + i * 12f, 9.5f, sm, ink2, maxW = 300f, lineHeight = 12f / 9.5f) }
        }
    }

    private fun paintFor(size: Float, face: Typeface, color: Color, spacing: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = face
        textSize = size
        this.color = color.toArgb()
        if (spacing != 0f) letterSpacing = spacing / size
    }

    private fun measure(text: String, size: Float, face: Typeface): Float = paintFor(size, face, Color.Black, 0f).measureText(text)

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

    // ── share / save (the Grade Test's share folder and FileProvider) ──

    private fun file(context: Context): File {
        val dir = File(context.cacheDir, "GradeTest").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        return File(dir, "Abacus-Championship-certificate.png")
    }

    fun share(activity: Activity, bitmap: Bitmap): Boolean {
        val f = file(activity)
        val ok = runCatching { FileOutputStream(f).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) } }.isSuccess
        if (!ok) return false
        val uri = runCatching { FileProvider.getUriForFile(activity, activity.packageName + ".gradetest", f) }.getOrNull() ?: return false
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData(f.name, arrayOf("image/png"), ClipData.Item(uri))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return runCatching { activity.startActivity(Intent.createChooser(send, null)) }.isSuccess
    }

    fun saveToPhotos(context: Context, bitmap: Bitmap): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "Abacus-Championship-${System.currentTimeMillis()}.png")
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Abacus")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = runCatching { resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) }.getOrNull() ?: return false
        val ok = runCatching { resolver.openOutputStream(uri)?.use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) } ?: false }.getOrDefault(false)
        if (!ok) { runCatching { resolver.delete(uri, null, null) }; return false }
        values.clear()
        values.put(MediaStore.Images.Media.IS_PENDING, 0)
        runCatching { resolver.update(uri, values, null, null) }
        return true
    }
}

/** The certificate over the screen with Share and Save to photos (the Grade Test popup shell). */
@Composable
internal fun CompetitionCertificatePopup(result: CPResult, onClose: () -> Unit) {
    val context = LocalContext.current
    val s = LocalAbScale.current.factor
    val screenH = LocalConfiguration.current.screenHeightDp.dp
    val bitmap = remember(result) { CPCertificatePainter.render(context, result, CPCertificatePainter.texts(context, result)) }
    GTPopup(tone = GTGold, onDismiss = onClose, widthFraction = 0.7f, maxWidth = 720.dp) { guard ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp * s), verticalAlignment = Alignment.CenterVertically) {
            val h = screenH * 0.5f
            Image(bitmap.asImageBitmap(), null, Modifier.height(h).width(h * (640f / 452f)))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp * s)) {
                AbButton(stringResource(R.string.grade_test_share), tone = AbTone.Success, size = AbSize.Medium, fillWidth = true) {
                    guard.run { context.findActivity()?.let { CPCertificatePainter.share(it, bitmap) } }
                }
                AbButton(stringResource(R.string.grade_test_save_photos), tone = AbTone.Primary, size = AbSize.Medium, fillWidth = true) {
                    guard.run {
                        if (CPCertificatePainter.saveToPhotos(context, bitmap)) Toast.makeText(context, context.getString(R.string.grade_test_saved), Toast.LENGTH_SHORT).show()
                        else context.findActivity()?.let { CPCertificatePainter.share(it, bitmap) }
                    }
                }
                AbButton(stringResource(R.string.close), tone = AbTone.Ghost, size = AbSize.Medium, fillWidth = true) { guard.run(onClose) }
            }
        }
    }
}
