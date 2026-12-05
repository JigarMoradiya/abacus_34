package com.jigar.me.ui.view.home.screens.worksheets

import kotlin.math.abs
import kotlin.math.max

/*
 * One printed worksheet page as a list of simple shapes (text, lines, boxes, beads). The screen preview and the PDF both
 * paint this same list (WorksheetPainter), so what you see is what prints. Port of the website's A4 page
 * (WorksheetSheet.tsx: header, SheetBody, LongDivision, PrintAbacus, footer, watermark).
 * Units: A4 at 96 dpi, 794 x 1123, like the website. Pure Kotlin, no Android UI.
 * iOS mirror: Abacus/Main/Worksheets/WorksheetPage.swift (same numbers: the same sheet on both phones).
 */

enum class WSWeight { REGULAR, SEMIBOLD, BOLD, HEAVY, BLACK }
enum class WSAlign { LEFT, CENTER, RIGHT }
enum class WSColor {
    INK,        // #0f172a numbers and rules
    BEAD,       // #1e1b4b abacus pictures
    ANSWER,     // #4338ca answers on the answer key
    LABEL,      // #94a3b8 question numbers
    BORDER,     // #cbd5e1 question boxes, working lines
    SUB,        // #64748b subtitle
    BODY,       // #334155 name line, footer
    BRAND,      // #4f46e5 top line
    SPOT,       // #f1f5f9 answer spot of long division
    RULE,       // #e2e8f0 footer rule
    BOX,        // #94a3b8 final-answer box
    WHITE,
}

sealed class WSPrim {
    /** [y] is the middle of the text line. [maxWidth] > 0: the painter shrinks the text to fit. */
    data class Text(val s: String, val x: Double, val y: Double, val size: Double, val weight: WSWeight, val color: WSColor,
                    val align: WSAlign, val maxWidth: Double) : WSPrim()
    data class Line(val x1: Double, val y1: Double, val x2: Double, val y2: Double, val width: Double, val color: WSColor,
                    val dashed: Boolean) : WSPrim()
    data class Rect(val x: Double, val y: Double, val w: Double, val h: Double, val radius: Double, val stroke: WSColor?,
                    val lineWidth: Double, val fill: WSColor?, val roundTopOnly: Boolean) : WSPrim()
    data class Ellipse(val cx: Double, val cy: Double, val rx: Double, val ry: Double, val fill: WSColor, val stroke: WSColor,
                       val width: Double) : WSPrim()
    /** Long-division bracket: up the left side from [yBottom], a rounded corner, then along the top to [xRight]. */
    data class Bracket(val x: Double, val yTop: Double, val yBottom: Double, val xRight: Double, val radius: Double,
                       val width: Double) : WSPrim()
    data class Qr(val x: Double, val y: Double, val size: Double) : WSPrim()
    /** Our two-bead logo (blue and purple bead), at the start of the header (owner 2026-12-05). */
    data class Logo(val x: Double, val y: Double, val w: Double, val h: Double) : WSPrim()
    /** The faint bead logo and "Vedaavi Abacus" at -45 degrees over the middle of the page. */
    data object Watermark : WSPrim()
}

/** Every word printed on a sheet. English defaults; the app passes the app language's words (WorksheetStore.text). */
data class WSText(
    val brand: String = "Abacus Kids",
    val titleAddSub: String = "Addition & Subtraction",
    val titleMultiply: String = "Multiplication",
    val titleDivide: String = "Division",
    val titleRead: String = "Read the Abacus",
    val answerKey: String = "Answer key",
    val name: String = "Name",
    val date: String = "Date",
    val score: String = "Score",
    val footerApp: String = "Abacus Kids app: free on Google Play and the App Store. Scan to download.",
    val rights: String = "© 2018 Vedaavi. All rights reserved.",
    val colourBeads: String = "Colour the beads that touch the bar",
    val writeNumber: String = "Write the number shown",
    val pickFormula: String = "Pick at least one formula to make the sheet.",
    val readWrite: String = "Write the number",
    val readColour: String = "Colour the beads",
    val readBoth: String = "Both",
    val pictures: String = "{n} pictures",
    val rodOne: String = "{n} rod",
    val rodMany: String = "{n} rods",
    val digit: String = "{n}-digit",
    val digitOne: String = "{n}-digit",
    val digitTwo: String = "{n}-digit",
    val questions: String = "{n} questions",
    val noRemainders: String = "no remainders",
    val finalOnlyNote: String = "final answer only",
    val upTo: String = "up to ×{n}",
    val facts: String = "{n} facts",
    val sums: String = "{n} sums",
    val numbersRange: String = "3 to {n} numbers",
    val numbersEach: String = "{n} numbers each",
    val formulasList: String = "Formulas {list}",
    val formulasCount: String = "{n} formulas",
    val allFormulas: String = "All formulas",
    val directOnly: String = "Direct only",
    val smallFriend: String = "Small Friend",
    val bigFriend: String = "Big Friend",
    val family: String = "Family",
    val mix: String = "Mix {range}",
    /** Header text from the right (Arabic). The maths always stays left to right. */
    val rtl: Boolean = false,
) {
    fun fill(template: String, vars: Map<String, String>): String =
        vars.entries.fold(template) { acc, (k, v) -> acc.replace("{$k}", v) }
    fun n(template: String, n: Int): String = fill(template, mapOf("n" to "$n"))
    fun digitText(n: Int): String = n(if (n == 1) digitOne else if (n == 2) digitTwo else digit, n)
    fun tablesText(id: String): String =
        if (id.startsWith("mix")) fill(mix, mapOf("range" to id.drop(3).replace("-", "–"))) else "×" + id.drop(1)
    fun chipText(chip: String): String {
        val group = if (chip.startsWith("sf")) smallFriend else if (chip.startsWith("bf")) bigFriend else family
        return "$group ${chip.drop(2).replace("-", "−")}"
    }
}

data class WSPageResult(
    val prims: List<WSPrim>,
    val layout: WSLayout,
    /** Questions on the page (pictures for "Read the abacus"). */
    val count: Int,
    /** "Choose formulas" with nothing chosen: the page shows a hint instead of sums. */
    val empty: Boolean,
)

object WorksheetPage {
    const val pad = 45.0
    /** Width ÷ height of the bead logo picture (store_screenshots/logo/final/beads_only.png, 2445 × 1675). */
    const val logoRatio = 2445.0 / 1675.0
    /** Strength of the watermark (bead logo + "Vedaavi Abacus" across the page): light (owner 2026-12-05: 14 % was too strong). */
    const val watermarkOpacity = 0.08
    const val contentW = WorksheetModel.pageW - 2 * pad          // 704
    const val bodyTop = 143.0
    const val bodyBottom = 1009.0                                // body = 866

    fun title(card: WSCard, o: WSOptions, t: WSText): String = when (card) {
        WSCard.ADD_SUB -> if (o.sheet == WSSheetMode.READ) t.titleRead else t.titleAddSub
        WSCard.MULTIPLY -> t.titleMultiply
        WSCard.DIVIDE -> t.titleDivide
    }

    fun subtitle(card: WSCard, o: WSOptions, l: WSLayout, t: WSText): String {
        val parts = mutableListOf<String>()
        val dt = if (card != WSCard.ADD_SUB) WorksheetModel.digitType(card, o.mtype) else null
        if (card == WSCard.ADD_SUB && o.sheet == WSSheetMode.READ) {
            parts += if (o.readMode == WSReadMode.WRITE) t.readWrite else if (o.readMode == WSReadMode.COLOUR) t.readColour else t.readBoth
            parts += t.n(t.pictures, l.count + l.drawCount)
            parts += t.n(if (o.rods > 1) t.rodMany else t.rodOne, o.rods)
        } else if (dt != null) {
            parts += "${t.digitText(dt.a)} ${if (card == WSCard.DIVIDE) "÷" else "×"} ${t.digitText(dt.b)}"
            parts += t.n(t.questions, l.count)
            if (card == WSCard.DIVIDE) parts += t.noRemainders
            if (!o.workLines) parts += t.finalOnlyNote
        } else if (card != WSCard.ADD_SUB) {
            parts += listOf(t.tablesText(o.tables), t.n(t.upTo, o.upTo), t.n(t.facts, l.count))
        } else {
            val most = l.rowLens?.maxOrNull() ?: 3
            parts += listOf(t.n(t.sums, l.count), t.digitText(o.digits), if (o.rows == 0) t.n(t.numbersRange, most) else t.n(t.numbersEach, o.rows))
            val all = WorksheetGen.chipKeys.sf.size + WorksheetGen.chipKeys.bf.size + WorksheetGen.chipKeys.fa.size
            when (o.formula) {
                WSFormulaMode.ANY -> {}
                WSFormulaMode.DIRECT -> parts += t.directOnly
                WSFormulaMode.CHIPS -> when {
                    o.chips.size == all -> parts += t.allFormulas
                    o.chips.size <= 4 -> parts += t.fill(t.formulasList, mapOf("list" to o.chips.joinToString(", ") { t.chipText(it) }))
                    o.chips.isNotEmpty() -> parts += t.n(t.formulasCount, o.chips.size)
                }
            }
        }
        return parts.joinToString(" · ")
    }

    /**
     * The whole page. Page [page] of [o].pages: page 1 uses [seed] itself (the preview), every other page gets its own
     * questions. [answers] = the answer key copy of the same page.
     */
    fun build(card: WSCard, o: WSOptions, seed: Int, answers: Boolean, text: WSText, page: Int = 1): WSPageResult {
        val t = text
        val l = WorksheetModel.layout(card, o)
        val built = WorksheetModel.build(card, pageSeed(seed, page), o, l)
        val p = mutableListOf<WSPrim>()
        header(p, card, o, l, answers, t)
        var empty = false
        when (built) {
            is WSBuilt.Sums -> if (built.sums.isEmpty()) {
                empty = true
                p += WSPrim.Text(t.pickFormula, WorksheetModel.pageW / 2, (bodyTop + bodyBottom) / 2, 18.0, WSWeight.BOLD, WSColor.LABEL, WSAlign.CENTER, contentW - 80)
            } else sumsBody(p, built.sums, l, answers)
            is WSBuilt.Times -> tablesBody(p, built.op, built.facts, l, answers)
            is WSBuilt.Column -> columnBody(p, built.facts, built.workLines, l, answers)
            is WSBuilt.LongDiv -> longDivBody(p, built.facts, built.workLines, built.style, built.sign, l, answers)
            is WSBuilt.Read -> readBody(p, built.read, built.draw, built.rods, l, answers, t)
        }
        footer(p, t, pageLabel = if (o.pages > 1) "$page / ${o.pages}" else null)
        p += WSPrim.Watermark        // on every page, for every user (owner 2026-12-04)
        return WSPageResult(p, l, l.count + l.drawCount, empty)
    }

    /** iOS `seed &+ UInt32(page - 1) &* 0x9E3779B9`: Int arithmetic wraps the same way, so the bit pattern matches. */
    fun pageSeed(seed: Int, page: Int): Int = if (page <= 1) seed else seed + (page - 1) * 0x9E3779B9L.toInt()

    /** The question pages (or their answer pages) of one PDF. */
    fun pages(card: WSCard, o: WSOptions, seed: Int, answers: Boolean, text: WSText): List<List<WSPrim>> =
        (1..max(1, o.pages)).map { build(card, o, seed, answers, text, page = it).prims }

    /**
     * Every page of the PDF: the question pages, then their answer pages in the same order (when the key is on), so a
     * parent can keep the answers apart.
     */
    fun allPages(card: WSCard, o: WSOptions, seed: Int, text: WSText): List<List<WSPrim>> =
        pages(card, o, seed, false, text) + (if (o.answerKey) pages(card, o, seed, true, text) else emptyList())

    // ─── Header: top line, title, subtitle, name / date / score ───
    private fun header(p: MutableList<WSPrim>, card: WSCard, o: WSOptions, l: WSLayout, answers: Boolean, t: WSText) {
        val left = pad
        val right = pad + contentW
        val nameBlock = 270.0
        val showName = !answers && o.nameLine
        // the bead logo first (left; right in Arabic), the words beside it
        val logoH = 60.0
        val logoW = logoH * logoRatio
        val logoGap = 12.0
        p += WSPrim.Logo(if (t.rtl) right - logoW else left, 46.0, logoW, logoH)
        val textW = contentW - logoW - logoGap - (if (showName) nameBlock + 16 else 0.0)
        val tx = if (t.rtl) right - logoW - logoGap else left + logoW + logoGap
        val align = if (t.rtl) WSAlign.RIGHT else WSAlign.LEFT
        val top = (if (answers) "${t.brand} · ${t.answerKey}" else t.brand).uppercase()
        p += WSPrim.Text(top, tx, 53.0, 11.0, WSWeight.BOLD, WSColor.BRAND, align, textW)
        p += WSPrim.Text(title(card, o, t), tx, 76.5, 24.0, WSWeight.HEAVY, WSColor.INK, align, textW)
        p += WSPrim.Text(subtitle(card, o, l, t), tx, 101.5, 12.0, WSWeight.REGULAR, WSColor.SUB, align, textW)
        if (showName) {
            // "Name ______" / "Date ____ Score ___": the lines are drawn, the words sit at their start.
            val bx = if (t.rtl) left else right - nameBlock
            p += WSPrim.Text(t.name, bx, 61.0, 14.0, WSWeight.REGULAR, WSColor.BODY, WSAlign.LEFT, 80.0)
            p += WSPrim.Line(bx + 84, 70.0, bx + nameBlock, 70.0, 1.0, WSColor.BODY, false)
            p += WSPrim.Text(t.date, bx, 93.0, 14.0, WSWeight.REGULAR, WSColor.BODY, WSAlign.LEFT, 70.0)
            p += WSPrim.Line(bx + 74, 102.0, bx + 160, 102.0, 1.0, WSColor.BODY, false)
            p += WSPrim.Text(t.score, bx + 168, 93.0, 14.0, WSWeight.REGULAR, WSColor.BODY, WSAlign.LEFT, 52.0)
            p += WSPrim.Line(bx + 224, 102.0, bx + nameBlock, 102.0, 1.0, WSColor.BODY, false)
        }
        p += WSPrim.Line(left, 122.0, right, 122.0, 2.0, WSColor.INK, false)
    }

    // ─── Footer: QR to the app, app line, rights ───
    private fun footer(p: MutableList<WSPrim>, t: WSText, pageLabel: String?) {
        val left = pad
        val right = pad + contentW
        p += WSPrim.Line(left, 1021.0, right, 1021.0, 1.0, WSColor.RULE, false)
        val qrX = if (t.rtl) right - 48 else left
        p += WSPrim.Qr(qrX, 1030.0, 48.0)
        val tx = if (t.rtl) right - 60 else left + 60
        val align = if (t.rtl) WSAlign.RIGHT else WSAlign.LEFT
        val room = if (pageLabel == null) 0.0 else 70.0
        p += WSPrim.Text(t.footerApp, tx, 1046.0, 11.0, WSWeight.BOLD, WSColor.BODY, align, contentW - 60 - room)
        p += WSPrim.Text(t.rights, tx, 1062.0, 11.0, WSWeight.REGULAR, WSColor.SUB, align, contentW - 60 - room)
        // "2 / 5" at the other end of the footer, so each answer page matches its sheet
        if (pageLabel != null) {
            p += WSPrim.Text(pageLabel, if (t.rtl) left else right, 1054.0, 13.0, WSWeight.BOLD, WSColor.SUB,
                if (t.rtl) WSAlign.LEFT else WSAlign.RIGHT, 64.0)
        }
    }

    // ─── Grid: column x positions and row y positions (rows share the body by their weight, like CSS fr) ───
    private data class Cell(val x: Double, val y: Double, val w: Double, val h: Double)

    private fun grid(cols: Int, rowWeights: List<Double>, gapX: Double, gapY: Double, top: Double = bodyTop, bottom: Double = bodyBottom): List<Cell> {
        val w = (contentW - (cols - 1) * gapX) / cols
        val total = rowWeights.sum()
        val space = bottom - top - (rowWeights.size - 1) * gapY
        val cells = mutableListOf<Cell>()
        var y = top
        for (rw in rowWeights) {
            val h = space * rw / total
            for (c in 0 until cols) cells += Cell(pad + c * (w + gapX), y, w, h)
            y += h + gapY
        }
        return cells
    }

    private fun ones(n: Int) = List(n) { 1.0 }

    private fun box(p: MutableList<WSPrim>, c: Cell, index: Int) {
        p += WSPrim.Rect(c.x, c.y, c.w, c.h, 8.0, WSColor.BORDER, 1.5, null, false)
        p += WSPrim.Text("$index", c.x + 8, c.y + 13, 10.0, WSWeight.BOLD, WSColor.LABEL, WSAlign.LEFT, 0.0)
    }

    private fun rowText(v: Int, i: Int) = if (i == 0) "$v" else if (v < 0) "− ${abs(v)}" else "+ $v"

    // ─── Sums: a column of numbers, a rule, an answer box ───
    private fun sumsBody(p: MutableList<WSPrim>, sums: List<WSSum>, l: WSLayout, answers: Boolean) {
        val cells = grid(l.cols, l.rowFr.orEmpty(), 10.0, 10.0)
        sums.zip(cells).forEachIndexed { i, (s, c) ->
            box(p, c, i + 1)
            val rx = c.x + c.w - 8
            val areaTop = c.y + 20
            val answerTop = c.y + c.h - 4 - 32
            val areaBottom = answerTop - 4
            val lh = l.font + 6
            val gap = max(0.0, (areaBottom - areaTop - s.rows.size * lh) / (s.rows.size + 1))
            s.rows.forEachIndexed { j, v ->
                val y = areaTop + gap * (j + 1) + lh * j + lh / 2
                p += WSPrim.Text(rowText(v, j), rx, y, l.font, WSWeight.BOLD, WSColor.INK, WSAlign.RIGHT, c.w - 16)
            }
            p += WSPrim.Line(c.x + 8, answerTop, c.x + c.w - 8, answerTop, 2.0, WSColor.INK, false)
            if (answers) p += WSPrim.Text("${s.answer}", rx, answerTop + 17, l.font + 2, WSWeight.BLACK, WSColor.ANSWER, WSAlign.RIGHT, c.w - 16)
        }
    }

    // ─── Times tables / division facts: "7 × 8 = ____" in 3 columns ───
    /** Rough printed width of a line of maths in the bold page font: digits and signs ~0.6 em, a space ~0.28 em, ":" ~0.3 em. */
    fun mathWidth(s: String, size: Double): Double = s.sumOf { size * (if (it == ' ') 0.28 else if (it == ':') 0.3 else 0.6) }

    private fun tablesBody(p: MutableList<WSPrim>, op: String, facts: List<WSFact>, l: WSLayout, answers: Boolean) {
        val cells = grid(l.cols, ones(l.gridRows), 32.0, 6.0)
        // The "=" signs line up: the questions are right-aligned in a column as wide as the longest one. Each question
        // number sits just left of its own question (owner 2026-12-04: at the cell's edge it was too far from it).
        val questions = facts.map { "${it.a} $op ${it.b} =" }
        val qWidth = questions.maxOfOrNull { mathWidth(it, l.font) } ?: 0.0
        val indexRoom = mathWidth("${facts.size}", 10.0) + 8
        facts.zip(cells).forEachIndexed { i, (f, c) ->
            val bottom = c.y + c.h - 4
            val qRight = c.x + indexRoom + qWidth
            p += WSPrim.Text(questions[i], qRight, bottom - 14, l.font, WSWeight.BOLD, WSColor.INK, WSAlign.RIGHT, 0.0)
            p += WSPrim.Text("${i + 1}", qRight - mathWidth(questions[i], l.font) - 8, bottom - 11, 10.0, WSWeight.BOLD, WSColor.LABEL, WSAlign.RIGHT, 0.0)
            val lineL = qRight + 8
            p += WSPrim.Line(lineL, bottom, c.x + c.w, bottom, 2.0, WSColor.INK, false)
            if (answers) p += WSPrim.Text("${f.answer}", (lineL + c.x + c.w) / 2, bottom - 14, l.font, WSWeight.BLACK, WSColor.ANSWER, WSAlign.CENTER, 0.0)
        }
    }

    // ─── Column multiplication: number, × number, rule, working lines, answer ───
    private fun columnBody(p: MutableList<WSPrim>, facts: List<WSFact>, work: Int, l: WSLayout, answers: Boolean) {
        val cells = grid(l.cols, ones(l.gridRows), 10.0, 10.0)
        facts.zip(cells).forEachIndexed { i, (f, c) ->
            box(p, c, i + 1)
            val rx = c.x + c.w - 8
            val lx = c.x + 8
            val top = c.y + 20
            p += WSPrim.Text("${f.a}", rx, top + 10.5, l.font, WSWeight.BOLD, WSColor.INK, WSAlign.RIGHT, 0.0)
            p += WSPrim.Text("× ${f.b}", rx, top + 31.5, l.font, WSWeight.BOLD, WSColor.INK, WSAlign.RIGHT, 0.0)
            val rule1 = top + 46
            p += WSPrim.Line(lx, rule1, rx, rule1, 2.0, WSColor.INK, false)
            var answerTop = rule1 + 1
            if (work > 0) {
                answerTop = c.y + c.h - 4 - 32
                val rule2 = answerTop - 1
                workLines(p, work, 21.0, rule1 + 1, rule2 - 1, lx, rx)
                p += WSPrim.Line(lx, rule2, rx, rule2, 2.0, WSColor.INK, false)
            }
            if (answers) p += WSPrim.Text("${f.answer}", rx, answerTop + 16, l.font + 2, WSWeight.BLACK, WSColor.ANSWER, WSAlign.RIGHT, 0.0)
        }
    }

    /** [count] dashed lines, each at the bottom of a [lineH]-high slot, spread evenly between [top] and [bottom]. */
    private fun workLines(p: MutableList<WSPrim>, count: Int, lineH: Double, top: Double, bottom: Double, x1: Double, x2: Double) {
        val gap = max(0.0, (bottom - top - count * lineH) / (count + 1))
        for (j in 0 until count) {
            val y = top + gap * (j + 1) + lineH * (j + 1)
            p += WSPrim.Line(x1, y, x2, y, 1.0, WSColor.BORDER, true)
        }
    }

    // ─── Long division in the chosen country style ───
    private fun longDivBody(p: MutableList<WSPrim>, facts: List<WSFact>, work: Int, style: WSDivStyle, sign: WSDivSign, l: WSLayout, answers: Boolean) {
        val cells = grid(l.cols, ones(l.gridRows), 10.0, 10.0)
        facts.zip(cells).forEachIndexed { i, (f, c) ->
            box(p, c, i + 1)
            val cx = c.x + c.w / 2
            if (work == 0) {
                // "790 ÷ 5 =" and a box for the answer under it, the pair in the middle of the box.
                val mid = c.y + 20 + (c.h - 26) / 2
                p += WSPrim.Text("${f.a} ${sign.raw} ${f.b} =", cx, mid - 20, l.font, WSWeight.BOLD, WSColor.INK, WSAlign.CENTER, c.w - 12)
                p += WSPrim.Rect(c.x + 8, mid - 3, c.w - 16, 34.0, 6.0, WSColor.BOX, 2.0, null, false)
                if (answers) p += WSPrim.Text("${f.answer}", cx, mid + 14, l.font + 2, WSWeight.BLACK, WSColor.ANSWER, WSAlign.CENTER, 0.0)
                return@forEachIndexed
            }
            val font = l.font + 3
            val top = c.y + 24
            val bottom = longDivision(p, style, f.a, f.b, if (answers) "${f.answer}" else "", cx, top, font)
            workLines(p, work, 20.0, bottom + 4, c.y + c.h - 6, c.x + 12, c.x + c.w - 12)
        }
    }

    private data class Part(val s: String, val w: Double, val weight: WSWeight, val size: Double)

    /** One long division. Returns the y where it ends (working lines go below). */
    private fun longDivision(p: MutableList<WSPrim>, style: WSDivStyle, a: Int, b: Int, answer: String, cx: Double, top: Double, font: Double): Double {
        val cw = 0.62 * font
        val sa = "$a"
        val sb = "$b"
        val qDigits = (sa.length - sb.length + 1).toDouble()
        val spotW = qDigits * cw + 12
        fun spot(x: Double, y: Double, w: Double, topOnly: Boolean) {
            p += WSPrim.Rect(x, y, w, 28.0, 6.0, null, 0.0, WSColor.SPOT, topOnly)
            if (answer.isNotEmpty()) p += WSPrim.Text(answer, x + w - 6, y + 14, font, WSWeight.BLACK, WSColor.ANSWER, WSAlign.RIGHT, 0.0)
        }
        when (style) {
            WSDivStyle.BRACKET -> {
                //      [158]
                //   5 )‾790‾
                val bW = sb.length * cw + 6
                val col2 = max(sa.length * cw + 12, spotW)
                val x0 = cx - (bW + col2) / 2
                val x1 = x0 + bW
                spot(x1, top, col2, topOnly = true)
                val r2 = top + 30
                p += WSPrim.Bracket(x1, r2, r2 + 30, x1 + col2, 12.0, 2.0)
                p += WSPrim.Text(sa, x1 + col2 - 6, r2 + 16, font, WSWeight.BOLD, WSColor.INK, WSAlign.RIGHT, 0.0)
                p += WSPrim.Text(sb, x1 - 6, r2 + 15, font, WSWeight.BOLD, WSColor.INK, WSAlign.RIGHT, 0.0)
                return r2 + 30
            }
            WSDivStyle.CORNER -> {
                // 790 │ 5
                //     │ 158
                val col1 = sa.length * cw + 8
                val col2 = max(sb.length * cw + 22, spotW + 10)
                val x0 = cx - (col1 + col2) / 2
                val x1 = x0 + col1
                p += WSPrim.Text(sa, x1 - 8, top + 15, font, WSWeight.BOLD, WSColor.INK, WSAlign.RIGHT, 0.0)
                p += WSPrim.Text(sb, x1 + 10, top + 15, font, WSWeight.BOLD, WSColor.INK, WSAlign.LEFT, 0.0)
                p += WSPrim.Line(x1, top, x1, top + 64, 2.0, WSColor.INK, false)
                p += WSPrim.Line(x1, top + 31, x1 + col2, top + 31, 2.0, WSColor.INK, false)
                spot(x1 + 8, top + 36, spotW, topOnly = false)
                return top + 64
            }
            WSDivStyle.COLON, WSDivStyle.TAIL -> {
                // 790 : 5 = [158]     or     5 / 790 \ [158]
                val parts = if (style == WSDivStyle.COLON) listOf(
                    Part(sa, sa.length * cw, WSWeight.BOLD, font), Part(":", 0.35 * font + 12, WSWeight.BOLD, font),
                    Part(sb, sb.length * cw, WSWeight.BOLD, font), Part("=", 0.6 * font + 12, WSWeight.BOLD, font),
                ) else listOf(
                    Part(sb, sb.length * cw, WSWeight.BOLD, font), Part("/", 0.45 * font * 1.3 + 8, WSWeight.REGULAR, font * 1.3),
                    Part(sa, sa.length * cw, WSWeight.BOLD, font), Part("\\", 0.45 * font * 1.3 + 8, WSWeight.REGULAR, font * 1.3),
                )
                val total = parts.sumOf { it.w } + spotW + 2
                var x = cx - total / 2
                for (part in parts) {
                    p += WSPrim.Text(part.s, x + part.w / 2, top + 15, part.size, part.weight,
                        if (part.s == "/" || part.s == "\\") WSColor.BODY else WSColor.INK, WSAlign.CENTER, 0.0)
                    x += part.w
                }
                spot(x + 2, top + 1, spotW, topOnly = false)
                return top + 30
            }
        }
    }

    // ─── Read the abacus ───
    const val abacusH = 112.0
    fun abacusW(rods: Int): Double = rods * 34.0 + 12

    /** Ink-friendly abacus picture, top-left at (x, y). [blank]: every bead resting (to colour in). */
    private fun abacus(p: MutableList<WSPrim>, value: Int, rods: Int, x: Double, y: Double, blank: Boolean) {
        val w = 34.0
        val h = abacusH
        val bar = 34.0
        val padIn = 6.0
        val width = abacusW(rods)
        p += WSPrim.Rect(x + 1, y + 1, width - 2, h - 2, 5.0, WSColor.BEAD, 2.0, null, false)
        p += WSPrim.Line(x + 1, y + bar, x + width - 1, y + bar, 3.0, WSColor.BEAD, false)
        var v = value
        val digits = IntArray(rods)
        for (i in rods - 1 downTo 0) { digits[i] = v % 10; v /= 10 }
        digits.forEachIndexed { i, d ->
            val cx = x + padIn + w * i + w / 2
            p += WSPrim.Line(cx, y + 4, cx, y + h - 4, 1.2, WSColor.BEAD, false)
            val upperOn = d >= 5 && !blank
            p += WSPrim.Ellipse(cx, y + (if (upperOn) bar - 9 else 12.0), 13.0, 7.0, if (upperOn) WSColor.BEAD else WSColor.WHITE, WSColor.BEAD, 1.5)
            for (k in 0 until 4) {
                val counted = k < d % 5 && !blank
                val cy = if (counted) bar + 9 + k * 15.0 else h - 10 - (3 - k) * 15.0
                p += WSPrim.Ellipse(cx, y + cy, 13.0, 7.0, if (counted) WSColor.BEAD else WSColor.WHITE, WSColor.BEAD, 1.5)
            }
        }
    }

    private fun readBody(p: MutableList<WSPrim>, read: List<Int>, draw: List<Int>, rods: Int, l: WSLayout, answers: Boolean, t: WSText) {
        val aw = abacusW(rods)
        fun ax(c: Cell) = c.x + (c.w - aw) / 2
        if (read.isEmpty()) {
            // A whole page of "colour the beads": the number on top, an empty abacus below.
            p += WSPrim.Text(t.colourBeads, pad, bodyTop + 10, 15.0, WSWeight.BOLD, WSColor.INK, WSAlign.LEFT, contentW)
            val cells = grid(l.cols, ones(l.gridRows), 12.0, 12.0, top = bodyTop + 29)
            for ((v, c) in draw.zip(cells)) {
                val blockTop = c.y + (c.h - 144) / 2
                p += WSPrim.Text("$v", c.x + c.w / 2, blockTop + 14, 20.0, WSWeight.BLACK, WSColor.INK, WSAlign.CENTER, 0.0)
                abacus(p, v, rods, ax(c), blockTop + 32, blank = !answers)
            }
            return
        }
        p += WSPrim.Text((if (draw.isEmpty()) "" else "A. ") + t.writeNumber, pad, bodyTop + 10, 15.0, WSWeight.BOLD, WSColor.INK, WSAlign.LEFT, contentW)
        val partB = if (draw.isEmpty()) 0.0 else 21.0 + 8 + 144
        val gridBottom = bodyBottom - (if (draw.isEmpty()) 0.0 else partB + 16)
        val cells = grid(l.cols, ones(l.gridRows), 12.0, 12.0, top = bodyTop + 29, bottom = gridBottom)
        for ((v, c) in read.zip(cells)) {
            val blockTop = c.y + (c.h - 150) / 2
            abacus(p, v, rods, ax(c), blockTop, blank = false)
            val lineY = blockTop + abacusH + 6 + 32
            p += WSPrim.Line(c.x + c.w / 2 - 40, lineY, c.x + c.w / 2 + 40, lineY, 2.0, WSColor.INK, false)
            if (answers) p += WSPrim.Text("$v", c.x + c.w / 2, lineY - 14, 18.0, WSWeight.BLACK, WSColor.ANSWER, WSAlign.CENTER, 0.0)
        }
        if (draw.isEmpty()) return
        val bTop = gridBottom + 16
        p += WSPrim.Text("B. " + t.colourBeads, pad, bTop + 10, 15.0, WSWeight.BOLD, WSColor.INK, WSAlign.LEFT, contentW)
        val row = grid(l.cols, listOf(1.0), 12.0, 0.0, top = bTop + 29, bottom = bodyBottom)
        for ((v, c) in draw.zip(row)) {
            p += WSPrim.Text("$v", c.x + c.w / 2, c.y + 14, 20.0, WSWeight.BLACK, WSColor.INK, WSAlign.CENTER, 0.0)
            abacus(p, v, rods, ax(c), c.y + 32, blank = !answers)
        }
    }

    /** QR code to abacus.vedaavi.com/get/?from=app-worksheet (33 x 33 modules, level M). Same rows as iOS. */
    val qrRows: List<String> = listOf(
        "111111100101111011111011001111111",
        "100000100101111111000000001000001",
        "101110101001010111111110001011101",
        "101110101111101110001010101011101",
        "101110101001100101100111001011101",
        "100000101111101110101000101000001",
        "111111101010101010101010101111111",
        "000000001010000100000111100000000",
        "101111100000110101101000001111100",
        "111110001101000010111101001101111",
        "111000100110000110101000000010110",
        "001010001110101010000111100011101",
        "010001101000000100100010010011010",
        "101001001011111111001001011000111",
        "000001101111000001010010011000010",
        "100110000100000010111101011101100",
        "011111100001001001010011110110001",
        "111001011100010011111011001101101",
        "000100101100011111001100000110110",
        "001010011000101011100100100111111",
        "110011100100100010000010100111011",
        "101000000101101100100101001001001",
        "101100100100100111100010000001010",
        "100111001110101100001101010011101",
        "100101111111010101000010111110000",
        "000000001000111000111100100010111",
        "111111100001011110100111101010100",
        "100000101001100110001111100011111",
        "101110101010011000101010111111011",
        "101110101011110111011100010011011",
        "101110101110101001001110101101100",
        "100000100000011010001111011010100",
        "111111101111101001000011110101010",
    )
}
