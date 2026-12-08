package com.jigar.me.ui.view.home.screens.worksheets

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import com.jigar.me.R
import java.io.File
import kotlin.math.min

/*
 * Paints a WorksheetPage (list of shapes) on an android.graphics.Canvas. The same code draws the live preview (Compose
 * Canvas -> nativeCanvas), the full-screen viewer (at the zoomed size, so the numbers stay sharp) and the vector PDF
 * (PdfDocument), so the printed sheet is exactly the preview.
 * iOS mirror: Abacus/Main/Worksheets/WorksheetPainter.swift
 */
object WorksheetPainter {

    fun color(c: WSColor): Int = when (c) {
        WSColor.INK -> 0xFF0F172A.toInt()
        WSColor.BEAD -> 0xFF1E1B4B.toInt()
        WSColor.ANSWER -> 0xFF4338CA.toInt()
        WSColor.LABEL, WSColor.BOX -> 0xFF94A3B8.toInt()
        WSColor.BORDER -> 0xFFCBD5E1.toInt()
        WSColor.SUB -> 0xFF64748B.toInt()
        WSColor.BODY -> 0xFF334155.toInt()
        WSColor.BRAND -> 0xFF4F46E5.toInt()
        WSColor.SPOT -> 0xFFF1F5F9.toInt()
        WSColor.RULE -> 0xFFE2E8F0.toInt()
        WSColor.WHITE -> 0xFFFFFFFF.toInt()
    }

    private val typefaces = java.util.concurrent.ConcurrentHashMap<WSWeight, Typeface>()

    /** The system sans (Roboto, with the phone's fonts for Thai, Hindi, CJK, Arabic) at the iOS weight. */
    private fun typeface(w: WSWeight): Typeface = typefaces.getOrPut(w) {
        val weight = when (w) {
            WSWeight.REGULAR -> 400; WSWeight.SEMIBOLD -> 600; WSWeight.BOLD -> 700; WSWeight.HEAVY -> 800; WSWeight.BLACK -> 900
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) Typeface.create(Typeface.DEFAULT, weight, false)
        else if (weight >= 700) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    }

    /** The paints of one drawing pass (the preview draws on the main thread while a PDF may be written in the background). */
    private class Pens {
        val text = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply { fontFeatureSettings = "tnum" }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.BUTT }
        val bitmap = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val dash = DashPathEffect(floatArrayOf(4f, 3f), 0f)
    }

    @Volatile private var watermarkBitmap: Bitmap? = null
    @Volatile private var logoBitmap: Bitmap? = null

    /** The bead logo of the watermark (decoded once). */
    fun watermark(context: Context): Bitmap? = watermarkBitmap ?: runCatching {
        BitmapFactory.decodeResource(context.resources, R.drawable.worksheet_watermark)
    }.getOrNull()?.also { watermarkBitmap = it }

    /** Our bead logo for the start of the header (decoded once). */
    fun logo(context: Context): Bitmap? = logoBitmap ?: runCatching {
        BitmapFactory.decodeResource(context.resources, R.drawable.worksheet_logo)
    }.getOrNull()?.also { logoBitmap = it }

    /**
     * Draws [text] with its line box centred on [y] (SwiftUI draws a resolved Text at an anchor on its frame), shrunk to
     * [maxWidth] when it is wider.
     */
    private fun text(c: Canvas, p: WSPrim.Text, tp: Paint) {
        tp.typeface = typeface(p.weight)
        tp.color = color(p.color)
        tp.textSize = p.size.toFloat()
        if (p.maxWidth > 0) {
            val w = tp.measureText(p.s)
            if (w > p.maxWidth) tp.textSize = (p.size * p.maxWidth / w).toFloat()
        }
        tp.textAlign = when (p.align) { WSAlign.LEFT -> Paint.Align.LEFT; WSAlign.CENTER -> Paint.Align.CENTER; WSAlign.RIGHT -> Paint.Align.RIGHT }
        val fm = tp.fontMetrics
        c.drawText(p.s, p.x.toFloat(), (p.y - (fm.ascent + fm.descent) / 2).toFloat(), tp)
    }

    /** Paints [prims] in page units (794 x 1123); the caller scales the canvas. */
    fun paint(c: Canvas, prims: List<WSPrim>, watermark: Bitmap?, logo: Bitmap? = null) {
        val pens = Pens()
        val fillPaint = pens.fill
        val strokePaint = pens.stroke
        for (prim in prims) {
            when (prim) {
                is WSPrim.Text -> text(c, prim, pens.text)
                is WSPrim.Line -> {
                    strokePaint.color = color(prim.color)
                    strokePaint.strokeWidth = prim.width.toFloat()
                    strokePaint.pathEffect = if (prim.dashed) pens.dash else null
                    c.drawLine(prim.x1.toFloat(), prim.y1.toFloat(), prim.x2.toFloat(), prim.y2.toFloat(), strokePaint)
                    strokePaint.pathEffect = null
                }
                is WSPrim.Rect -> {
                    val r = prim.radius.toFloat()
                    val rect = RectF(prim.x.toFloat(), prim.y.toFloat(), (prim.x + prim.w).toFloat(), (prim.y + prim.h).toFloat())
                    val path = Path().apply {
                        val radii = if (prim.roundTopOnly) floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f) else FloatArray(8) { r }
                        addRoundRect(rect, radii, Path.Direction.CW)
                    }
                    prim.fill?.let { fillPaint.color = color(it); c.drawPath(path, fillPaint) }
                    prim.stroke?.let {
                        strokePaint.color = color(it)
                        strokePaint.strokeWidth = prim.lineWidth.toFloat()
                        c.drawPath(path, strokePaint)
                    }
                }
                is WSPrim.Ellipse -> {
                    val rect = RectF((prim.cx - prim.rx).toFloat(), (prim.cy - prim.ry).toFloat(), (prim.cx + prim.rx).toFloat(), (prim.cy + prim.ry).toFloat())
                    fillPaint.color = color(prim.fill)
                    c.drawOval(rect, fillPaint)
                    strokePaint.color = color(prim.stroke)
                    strokePaint.strokeWidth = prim.width.toFloat()
                    c.drawOval(rect, strokePaint)
                }
                is WSPrim.Bracket -> {
                    val x = prim.x.toFloat()
                    val r = prim.radius.toFloat()
                    val path = Path().apply {
                        moveTo(x, prim.yBottom.toFloat())
                        lineTo(x, prim.yTop.toFloat() + r)
                        quadTo(x, prim.yTop.toFloat(), x + r, prim.yTop.toFloat())
                        lineTo(prim.xRight.toFloat(), prim.yTop.toFloat())
                    }
                    strokePaint.color = color(WSColor.INK)
                    strokePaint.strokeWidth = prim.width.toFloat()
                    c.drawPath(path, strokePaint)
                }
                is WSPrim.Qr -> {
                    val rows = WorksheetPage.qrRows
                    val m = (prim.size / rows.size).toFloat()
                    val path = Path()
                    rows.forEachIndexed { j, row ->
                        row.forEachIndexed { i, ch ->
                            if (ch == '1') {
                                val l = prim.x.toFloat() + i * m
                                val t = prim.y.toFloat() + j * m
                                path.addRect(l, t, l + m, t + m, Path.Direction.CW)
                            }
                        }
                    }
                    fillPaint.color = color(WSColor.BEAD)
                    c.drawPath(path, fillPaint)
                }
                is WSPrim.Logo -> if (logo != null) {
                    pens.bitmap.alpha = 255
                    c.drawBitmap(logo, null, RectF(prim.x.toFloat(), prim.y.toFloat(), (prim.x + prim.w).toFloat(), (prim.y + prim.h).toFloat()), pens.bitmap)
                }
                WSPrim.Watermark -> {
                    // each part at WorksheetPage.watermarkOpacity, like SwiftUI's context opacity (no layer: a PDF keeps it as vector + one image)
                    c.save()
                    c.translate((WorksheetModel.pageW / 2).toFloat(), (WorksheetModel.pageH / 2).toFloat())
                    c.rotate(-45f)
                    if (watermark != null) {
                        pens.bitmap.alpha = (WorksheetPage.watermarkOpacity * 255).toInt()
                        c.drawBitmap(watermark, null, RectF(-150f, -128f, 150f, 37f), pens.bitmap)
                    }
                    val tp = pens.text
                    tp.typeface = typeface(WSWeight.HEAVY)
                    tp.textSize = 72f
                    tp.color = 0xFF475569.toInt()
                    tp.alpha = (WorksheetPage.watermarkOpacity * 255).toInt()
                    tp.textAlign = Paint.Align.CENTER
                    val fm = tp.fontMetrics
                    c.drawText("Vedaavi Abacus", 0f, 86f - (fm.ascent + fm.descent) / 2, tp)
                    tp.alpha = 255
                    c.restore()
                }
            }
        }
    }

    /** A white page that fits [width] x [height] (A4 or Letter): the page is scaled to fit and centred. */
    fun drawPage(c: Canvas, prims: List<WSPrim>, width: Float, height: Float, watermark: Bitmap?, logo: Bitmap? = null) {
        c.drawRect(0f, 0f, width, height, Paint().apply { color = 0xFFFFFFFF.toInt() })
        val s = min(width / WorksheetModel.pageW, height / WorksheetModel.pageH).toFloat()
        c.save()
        c.translate((width - WorksheetModel.pageW.toFloat() * s) / 2, (height - WorksheetModel.pageH.toFloat() * s) / 2)
        c.scale(s, s)
        paint(c, prims, watermark, logo)
        c.restore()
    }
}

/** The live sheet in the app: [prims] painted to fit this box (vector, so it stays sharp at any size). */
@Composable
fun WorksheetPageCanvas(prims: List<WSPrim>, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val watermark = WorksheetPainter.watermark(context)
    val logo = WorksheetPainter.logo(context)
    Canvas(modifier) {
        drawIntoCanvas { WorksheetPainter.drawPage(it.nativeCanvas, prims, size.width, size.height, watermark, logo) }
    }
}

object WorksheetPDF {
    /** Paper size in PDF points (1/72 inch), as iOS. */
    fun paperSize(paper: WSPaper): Pair<Float, Float> = if (paper == WSPaper.LETTER) 612f to 792f else 595.28f to 841.89f

    /** Width / height of the paper. */
    fun ratio(paper: WSPaper): Float = paperSize(paper).let { it.first / it.second }

    /** Writes the pages (questions, then the answer key when asked) to a vector PDF at [file]. */
    fun write(pages: List<List<WSPrim>>, paper: WSPaper, file: File, watermark: Bitmap?, logo: Bitmap? = null): Boolean = runCatching {
        val (w, h) = paperSize(paper)
        val doc = PdfDocument()
        try {
            pages.forEachIndexed { i, prims ->
                val page = doc.startPage(PdfDocument.PageInfo.Builder(Math.round(w), Math.round(h), i + 1).create())
                WorksheetPainter.drawPage(page.canvas, prims, w, h, watermark, logo)
                doc.finishPage(page)
            }
            file.parentFile?.mkdirs()
            file.outputStream().use { doc.writeTo(it) }
        } finally {
            doc.close()
        }
        true
    }.getOrDefault(false)
}
