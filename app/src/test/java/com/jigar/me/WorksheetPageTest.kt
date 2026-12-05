package com.jigar.me

import com.jigar.me.ui.view.home.screens.worksheets.WSCard
import com.jigar.me.ui.view.home.screens.worksheets.WSColor
import com.jigar.me.ui.view.home.screens.worksheets.WSDivStyle
import com.jigar.me.ui.view.home.screens.worksheets.WSFormulaMode
import com.jigar.me.ui.view.home.screens.worksheets.WSOptions
import com.jigar.me.ui.view.home.screens.worksheets.WSPageResult
import com.jigar.me.ui.view.home.screens.worksheets.WSPrim
import com.jigar.me.ui.view.home.screens.worksheets.WSReadMode
import com.jigar.me.ui.view.home.screens.worksheets.WSSheetMode
import com.jigar.me.ui.view.home.screens.worksheets.WSText
import com.jigar.me.ui.view.home.screens.worksheets.WorksheetGen
import com.jigar.me.ui.view.home.screens.worksheets.WorksheetModel
import com.jigar.me.ui.view.home.screens.worksheets.WorksheetPage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Layout and page tests (mirror of iOS Scripts/WorksheetTests/page_tests.swift): the same counts as the website's layoutFor,
 * and every page of every option set fits the paper. Same numbers as iOS, so a sheet looks the same on both phones.
 */
class WorksheetPageTest {

    private val failures = mutableListOf<String>()
    private fun expect(ok: Boolean, what: () -> String) { if (!ok) failures += what() }
    private fun done() = assertTrue(failures.take(30).joinToString("\n"), failures.isEmpty())

    private fun allOptionSets(): List<Triple<WSCard, WSOptions, String>> {
        val out = mutableListOf<Triple<WSCard, WSOptions, String>>()
        for (digits in 1..3) for (rows in listOf(0, 3, 4, 5, 6, 7)) for (formula in WSFormulaMode.entries) {
            val chips = if (formula == WSFormulaMode.CHIPS) (if (digits == 1) WorksheetGen.chipKeys.sf else WorksheetGen.chipKeys.bf) else WSOptions().chips
            out += Triple(WSCard.ADD_SUB, WSOptions(digits = digits, rows = rows, formula = formula, chips = chips), "addSub d$digits r$rows $formula")
        }
        for (rods in 1..3) for (mode in WSReadMode.entries) {
            out += Triple(WSCard.ADD_SUB, WSOptions(sheet = WSSheetMode.READ, rods = rods, readMode = mode), "read $rods $mode")
        }
        for (card in listOf(WSCard.MULTIPLY, WSCard.DIVIDE)) {
            for (tables in listOf("mix2-10", "mix11-20", "x7")) for (upTo in listOf(10, 12, 20)) {
                out += Triple(card, WSOptions(tables = tables, upTo = upTo), "$card tables $tables $upTo")
            }
            val types = if (card == WSCard.MULTIPLY) WorksheetGen.multiplyTypes else WorksheetGen.divideTypes
            for (t in types) for (work in listOf(true, false)) for (style in (if (card == WSCard.DIVIDE) WSDivStyle.entries else listOf(WSDivStyle.BRACKET))) {
                out += Triple(card, WSOptions(mtype = t.id, workLines = work, divStyle = style), "$card ${t.id} work $work $style")
            }
        }
        return out
    }

    private fun page0(c: WSCard, o: WSOptions): WSPageResult = WorksheetPage.build(c, o, seed = 1, answers = false, text = WSText())

    @Test
    fun websiteCounts() {
        // Website counts (layoutFor), checked by hand from the website code.
        for ((rows, n) in mapOf(0 to 40, 3 to 48, 4 to 40, 5 to 40, 6 to 32, 7 to 32)) {
            val got = WorksheetModel.layout(WSCard.ADD_SUB, WSOptions(rows = rows)).count
            expect(got == n) { "sums rows $rows = $got, want $n" }
        }
        expect(WorksheetModel.layout(WSCard.ADD_SUB, WSOptions(digits = 3)).count == 30) { "3-digit mixed = 30" }
        expect(WorksheetModel.layout(WSCard.MULTIPLY, WSOptions()).count == 54) { "tables = 54" }
        // Column sums with no working lines (final answer only, and every "× 1-digit") have a smaller answer space than the
        // website, so one more row fits (owner 2026-12-05); the ones with working lines are the website's.
        val column = mapOf("2x1" to (64 to 64), "3x1" to (64 to 64), "4x1" to (56 to 56), "2x2" to (40 to 64), "3x2" to (35 to 56),
            "4x2" to (30 to 48), "3x3" to (24 to 48), "4x3" to (20 to 40))
        for ((id, want) in column) {
            val work = WorksheetModel.layout(WSCard.MULTIPLY, WSOptions(mtype = id)).count
            expect(work == want.first) { "column $id work = $work" }
            val final = WorksheetModel.layout(WSCard.MULTIPLY, WSOptions(mtype = id, workLines = false)).count
            expect(final == want.second) { "column $id final = $final" }
        }
        val r = WSOptions(sheet = WSSheetMode.READ, readMode = WSReadMode.WRITE)
        expect(WorksheetModel.layout(WSCard.ADD_SUB, r).count == 30) { "read write 2 rods = 30" }
        val both = WorksheetModel.layout(WSCard.ADD_SUB, r.copy(readMode = WSReadMode.BOTH))
        expect(both.count == 24 && both.drawCount == 6) { "read both = 24 + 6" }
        val both3 = WorksheetModel.layout(WSCard.ADD_SUB, r.copy(readMode = WSReadMode.BOTH, rods = 3))
        expect(both3.count == 20 && both3.drawCount == 5) { "read both 3 rods = 20 + 5" }
        done()
    }

    /** Every option set, question copy and answer key: everything on the paper, sums fit their boxes. */
    @Test
    fun everyPageFitsThePaper() {
        for ((card, opts, name) in allOptionSets()) {
            for (answers in listOf(false, true)) {
                val page = WorksheetPage.build(card, opts, seed = 12345, answers = answers, text = WSText())
                expect(!page.empty) { "$name empty" }
                var answerTexts = 0
                for (prim in page.prims) {
                    when (prim) {
                        is WSPrim.Text -> {
                            expect(prim.x >= 45 - 0.01 && prim.x <= 749 + 0.01 && prim.y - prim.size / 2 >= 45 && prim.y + prim.size / 2 <= 1078) {
                                "$name text '${prim.s}' at ${prim.x},${prim.y}"
                            }
                            if (prim.color == WSColor.ANSWER) answerTexts++
                        }
                        is WSPrim.Line -> expect(minOf(prim.x1, prim.x2) >= 44 && maxOf(prim.x1, prim.x2) <= 750 && minOf(prim.y1, prim.y2) >= 44 && maxOf(prim.y1, prim.y2) <= 1079) { "$name line" }
                        is WSPrim.Rect -> expect(prim.x >= 44 && prim.x + prim.w <= 750 && prim.y >= 44 && prim.y + prim.h <= 1079 && prim.w > 0 && prim.h > 0) {
                            "$name rect ${prim.x},${prim.y} ${prim.w}x${prim.h}"
                        }
                        is WSPrim.Ellipse -> expect(prim.cx - prim.rx >= 45 && prim.cx + prim.rx <= 749 && prim.cy - prim.ry >= 143 && prim.cy + prim.ry <= 1009) {
                            "$name bead at ${prim.cx},${prim.cy}"
                        }
                        else -> {}
                    }
                }
                if (answers && !(card == WSCard.ADD_SUB && opts.sheet == WSSheetMode.READ && opts.readMode == WSReadMode.COLOUR)) {
                    expect(answerTexts == page.layout.count) { "$name answers $answerTexts of ${page.layout.count}" }
                }
                if (!answers) expect(answerTexts == 0) { "$name question copy shows $answerTexts answers" }
            }
            // Sum boxes: the numbers must fit between the box top and the answer rule.
            if (card == WSCard.ADD_SUB && opts.sheet == WSSheetMode.SUMS) {
                val l = page0(card, opts).layout
                val fr = l.rowFr ?: continue
                val lens = l.rowLens ?: continue
                val space = 866.0 - (fr.size - 1) * 10
                val total = fr.sum()
                for ((h0, n) in fr.zip(lens)) {
                    val h = space * h0 / total
                    expect(h - 20 - 40 >= n * 21.0) { "$name $n numbers do not fit a $h box" }
                }
            }
        }
        done()
    }

    @Test
    fun noChipsGivesAHintPage() {
        assertTrue(WorksheetPage.build(WSCard.ADD_SUB, WSOptions(formula = WSFormulaMode.CHIPS, chips = emptyList()), seed = 1, answers = false, text = WSText()).empty)
    }

    @Test
    fun sameSeedSamePage() {
        val a = WorksheetPage.build(WSCard.ADD_SUB, WSOptions(), seed = 9, answers = false, text = WSText()).prims
        val b = WorksheetPage.build(WSCard.ADD_SUB, WSOptions(), seed = 9, answers = false, text = WSText()).prims
        assertEquals(a, b)
    }

    @Test
    fun subtitleAndTitle() {
        val t = WSText()
        val sums = WorksheetPage.build(WSCard.ADD_SUB, WSOptions(), seed = 1, answers = false, text = t)
        assertEquals("40 sums · 1-digit · 3 to 6 numbers", WorksheetPage.subtitle(WSCard.ADD_SUB, WSOptions(), sums.layout, t))
        val chips = WSOptions(formula = WSFormulaMode.CHIPS, chips = listOf("sf+4", "bf-6"))
        assertEquals("40 sums · 1-digit · 3 to 6 numbers · Formulas Small Friend +4, Big Friend −6",
            WorksheetPage.subtitle(WSCard.ADD_SUB, chips, WorksheetModel.layout(WSCard.ADD_SUB, chips), t))
        val times = WSOptions()
        assertEquals("Mix 2–10 · up to ×10 · 54 facts", WorksheetPage.subtitle(WSCard.MULTIPLY, times, WorksheetModel.layout(WSCard.MULTIPLY, times), t))
        val div = WSOptions(mtype = "3/1", workLines = false)
        assertEquals("3-digit ÷ 1-digit · 56 questions · no remainders · final answer only",
            WorksheetPage.subtitle(WSCard.DIVIDE, div, WorksheetModel.layout(WSCard.DIVIDE, div), t).replace(Regex("\\d+ questions"), "56 questions"))
        assertEquals("Read the Abacus", WorksheetPage.title(WSCard.ADD_SUB, WSOptions(sheet = WSSheetMode.READ), t))
        assertEquals("Division", WorksheetPage.title(WSCard.DIVIDE, WSOptions(), t))
    }

    @Test
    fun arabicHeaderRunsFromTheRightButMathsStaysLeftToRight() {
        val rtl = WSText(rtl = true)
        val p = WorksheetPage.build(WSCard.ADD_SUB, WSOptions(), seed = 3, answers = false, text = rtl).prims.filterIsInstance<WSPrim.Text>()
        val title = p.first { it.s == rtl.titleAddSub }
        // right edge (749), minus our bead logo and its gap (owner 2026-12-05)
        assertEquals(749.0 - 60 * WorksheetPage.logoRatio - 12, title.x, 0.001)
        // sums keep their right-aligned columns at the same x as in a left-to-right page
        val ltr = WorksheetPage.build(WSCard.ADD_SUB, WSOptions(), seed = 3, answers = false, text = WSText()).prims.filterIsInstance<WSPrim.Text>()
        fun body(l: List<WSPrim.Text>) = l.filter { it.color == WSColor.INK && it.y > WorksheetPage.bodyTop }.map { it.x }
        assertTrue(body(ltr).isNotEmpty())
        assertEquals(body(ltr), body(p))
    }
}
