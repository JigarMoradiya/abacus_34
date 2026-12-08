package com.jigar.me

import com.jigar.me.ui.view.home.common_ui.dialogs.PaywallContext
import com.jigar.me.ui.view.home.screens.worksheets.WSAlign
import com.jigar.me.ui.view.home.screens.worksheets.WSCard
import com.jigar.me.ui.view.home.screens.worksheets.WSColor
import com.jigar.me.ui.view.home.screens.worksheets.WSDivSign
import com.jigar.me.ui.view.home.screens.worksheets.WSDivStyle
import com.jigar.me.ui.view.home.screens.worksheets.WSFormulaMode
import com.jigar.me.ui.view.home.screens.worksheets.WSOptions
import com.jigar.me.ui.view.home.screens.worksheets.WSPaper
import com.jigar.me.ui.view.home.screens.worksheets.WSPrim
import com.jigar.me.ui.view.home.screens.worksheets.WSSheetMode
import com.jigar.me.ui.view.home.screens.worksheets.WSText
import com.jigar.me.ui.view.home.screens.worksheets.WorksheetAllowance
import com.jigar.me.ui.view.home.screens.worksheets.WorksheetDownloads
import com.jigar.me.ui.view.home.screens.worksheets.WorksheetFiles
import com.jigar.me.ui.view.home.screens.worksheets.WorksheetModel
import com.jigar.me.ui.view.home.screens.worksheets.WorksheetPage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs

/**
 * The maker's small rules (mirror of iOS Scripts/WorksheetTests/logic_tests.swift): the free daily sheet (owner 2026-12-04),
 * the sheet id behind it, the "changed filters" count on the Filters button, the question numbers next to their times-table
 * question, and the pages of one PDF.
 */
class WorksheetLogicTest {

    private val failures = mutableListOf<String>()
    private fun expect(ok: Boolean, what: () -> String) { if (!ok) failures += what() }
    private fun done() = assertTrue(failures.take(30).joinToString("\n"), failures.isEmpty())

    // ─── 1 free sheet a day (Premium and the free window: no limit) ───
    @Test
    fun allowance() {
        val a = "addSub-1-x"
        val b = "addSub-2-x"
        expect(WorksheetAllowance.allowed(unlimited = true, sheet = b, today = "2026-12-04", usedDay = "2026-12-04", usedSheet = a)) { "unlimited prints a 2nd sheet" }
        expect(WorksheetAllowance.allowed(unlimited = false, sheet = a, today = "2026-12-04", usedDay = null, usedSheet = null)) { "first sheet ever is free" }
        expect(WorksheetAllowance.allowed(unlimited = false, sheet = b, today = "2026-12-04", usedDay = "2026-12-03", usedSheet = a)) { "a new day gives a new free sheet" }
        expect(WorksheetAllowance.allowed(unlimited = false, sheet = a, today = "2026-12-04", usedDay = "2026-12-04", usedSheet = a)) { "the same sheet again (print, then share) is not a 2nd sheet" }
        expect(!WorksheetAllowance.allowed(unlimited = false, sheet = b, today = "2026-12-04", usedDay = "2026-12-04", usedSheet = a)) { "a 2nd different sheet on the same day is blocked" }
        done()
    }

    // ─── "Nothing free" mode (owner 2026-12-05): no free daily sheet; Premium is never locked ───
    @Test
    fun nothingFreeMode() {
        expect(!WorksheetAllowance.allowed(unlimited = false, locked = true, sheet = "a", today = "2026-12-04", usedDay = null, usedSheet = null)) { "nothing-free mode has no free sheet" }
        expect(!WorksheetAllowance.allowed(unlimited = false, locked = true, sheet = "a", today = "2026-12-04", usedDay = "2026-12-04", usedSheet = "a")) { "nothing-free mode blocks a reprint too" }
        expect(WorksheetAllowance.allowed(unlimited = true, locked = true, sheet = "b", today = "2026-12-04", usedDay = null, usedSheet = null)) { "Premium is never locked" }
        done()
    }

    // ─── The worksheet paywall keeps its own headline after the free week (owner 2026-12-05) ───
    @Test
    fun worksheetPaywallHeadline() {
        assertEquals(PaywallContext.WORKSHEETS, PaywallContext.WORKSHEETS.headline(freeTierExpired = true))
        assertEquals(PaywallContext.FREE_ENDED, PaywallContext.LEVEL2.headline(freeTierExpired = true))
        assertEquals(PaywallContext.ONBOARDING, PaywallContext.ONBOARDING.headline(freeTierExpired = true))
        assertEquals(PaywallContext.LEVEL2, PaywallContext.LEVEL2.headline(freeTierExpired = false))
    }

    // ─── Old PDFs are kept 1 day (owner 2026-12-05): a slow Drive upload of the last sheet must not lose its file ───
    @Test
    fun oldPdfsKeptOneDay() {
        val root = kotlin.io.path.createTempDirectory("ws_files").toFile()
        val now = System.currentTimeMillis()
        val old = File(root, "old").apply { mkdirs(); File(this, "x.pdf").writeText("x"); setLastModified(now - 2 * 86_400_000L) }
        val first = WorksheetFiles.newPdf(root, "Abacus Kids - Times", now)
        first.writeText("1")
        val second = WorksheetFiles.newPdf(root, "Abacus Kids - Times", now)
        expect(first != second) { "2 PDFs with the same name never share a file" }
        expect(first.name == "Abacus Kids - Times.pdf") { "the shared file keeps its clean name: ${first.name}" }
        expect(!old.exists()) { "a PDF older than 1 day is deleted" }
        expect(first.exists()) { "today's PDF is kept" }
        root.deleteRecursively()
        done()
    }

    // ─── Sheet id: the same questions = the same sheet ───
    // ─── Today's free sheet comes back when the maker opens again (print now, share later = still 1 sheet) ───
    @Test
    fun startSeed() {
        val used = WorksheetAllowance.sheetId(WSCard.MULTIPLY, WSOptions(), seed = -5)
        val day = "2026-12-05"
        val back = WorksheetAllowance.startSeed(WSCard.MULTIPLY, unlimited = false, today = day, usedDay = day, usedSheet = used, fresh = 9)
        expect(back == -5) { "a free user gets today's used sheet back on the same card ($back)" }
        expect(WorksheetAllowance.sheetId(WSCard.MULTIPLY, WSOptions(), seed = back) == used) { "the sheet that comes back is the same sheet" }
        expect(WorksheetAllowance.startSeed(WSCard.DIVIDE, unlimited = false, today = day, usedDay = day, usedSheet = used, fresh = 9) == 9) { "another card starts on a new sheet" }
        expect(WorksheetAllowance.startSeed(WSCard.MULTIPLY, unlimited = false, today = day, usedDay = "2026-12-04", usedSheet = used, fresh = 9) == 9) { "a new day starts on a new sheet" }
        expect(WorksheetAllowance.startSeed(WSCard.MULTIPLY, unlimited = true, today = day, usedDay = day, usedSheet = used, fresh = 9) == 9) { "Premium / the free window start on a new sheet" }
        expect(WorksheetAllowance.startSeed(WSCard.MULTIPLY, unlimited = false, today = day, usedDay = null, usedSheet = null, fresh = 9) == 9) { "nothing used yet = a new sheet" }
        expect(WorksheetAllowance.startSeed(WSCard.MULTIPLY, unlimited = false, today = day, usedDay = day, usedSheet = "multiply-x-{}", fresh = 9) == 9) { "a broken saved id = a new sheet" }
        done()
    }

    @Test
    fun sheetId() {
        val base = WorksheetAllowance.sheetId(WSCard.ADD_SUB, WSOptions(), seed = 7)
        val o = WSOptions().let { it.copy(answerKey = !it.answerKey, nameLine = !it.nameLine, paper = WSPaper.LETTER) }
        expect(WorksheetAllowance.sheetId(WSCard.ADD_SUB, o, seed = 7) == base) { "answer page, name line and paper keep the same sheet" }
        expect(WorksheetAllowance.sheetId(WSCard.ADD_SUB, WSOptions(), seed = 8) != base) { "a new seed is a new sheet" }
        expect(WorksheetAllowance.sheetId(WSCard.ADD_SUB, WSOptions(digits = 2), seed = 7) != base) { "other numbers are a new sheet" }
        expect(WorksheetAllowance.sheetId(WSCard.MULTIPLY, WSOptions(), seed = 7) != base) { "another card is a new sheet" }
        expect(WorksheetAllowance.sheetId(WSCard.DIVIDE, WSOptions(divSign = WSDivSign.COLON), seed = 7) == WorksheetAllowance.sheetId(WSCard.DIVIDE, WSOptions(), seed = 7)) {
            "÷ or : is only the printed sign, the same questions = the same sheet (release check 2026-12-05)"
        }
        expect(WorksheetAllowance.sheetId(WSCard.ADD_SUB, WSOptions(), seed = 7) == WorksheetAllowance.sheetId(WSCard.ADD_SUB, WSOptions(), seed = 7)) { "stable" }
        // a seed above Int.MAX_VALUE (iOS UInt32) still gives one id
        expect(WorksheetAllowance.sheetId(WSCard.ADD_SUB, WSOptions(), seed = -5).contains("-4294967291-")) { "seed printed as an unsigned number" }
        done()
    }

    // ─── Changed filters: only the ones the card shows ───
    @Test
    fun changedCount() {
        val def = WSOptions.defaults(WSDivSign.OBELUS, "IN")
        for (card in WSCard.entries) expect(def.changedCount(card, def) == 0) { "defaults = 0 on $card" }
        expect(def.copy(digits = 2).changedCount(WSCard.ADD_SUB, def) == 1) { "digits" }
        var a = def.copy(chips = listOf("bf+9"))
        expect(a.changedCount(WSCard.ADD_SUB, def) == 0) { "chips do not count while Formula is Any" }
        a = a.copy(formula = WSFormulaMode.CHIPS)
        expect(a.changedCount(WSCard.ADD_SUB, def) == 2) { "formula + chips" }
        a = def.copy(minus = false, formula = WSFormulaMode.DIRECT)
        expect(a.changedCount(WSCard.ADD_SUB, def) == 1) { "minus only counts with Formula Any" }
        a = def.copy(sheet = WSSheetMode.READ, rods = 3, digits = 3)
        expect(a.changedCount(WSCard.ADD_SUB, def) == 2) { "read sheet counts sheet + rods, not the sum filters" }
        a = def.copy(tables = "x7", divStyle = WSDivStyle.CORNER)
        expect(a.changedCount(WSCard.MULTIPLY, def) == 1) { "tables on Multiplication, style not shown there" }
        expect(a.changedCount(WSCard.ADD_SUB, def) == 0) { "tables are not an Add-Sub filter" }
        a = def.copy(mtype = "3/1", divStyle = WSDivStyle.CORNER, tables = "x7")
        expect(a.changedCount(WSCard.DIVIDE, def) == 2) { "long division counts type + style, not tables" }
        a = def.copy(paper = WSPaper.LETTER, answerKey = false)
        expect(a.changedCount(WSCard.DIVIDE, def) == 2) { "page filters count on every card" }
        expect(WSOptions(pages = 5).changedCount(WSCard.ADD_SUB, WSOptions()) == 1) { "pages counts as a filter" }
        // the chips are a set: the same chips in another order are not a change
        val chipsDef = def.copy(formula = WSFormulaMode.CHIPS, chips = listOf("sf+4", "bf+9"))
        expect(chipsDef.copy(chips = listOf("bf+9", "sf+4")).changedCount(WSCard.ADD_SUB, chipsDef) == 0) { "chip order is not a change" }
        done()
    }

    @Test
    fun defaultsFollowRegionAndSign() {
        assertEquals(WSPaper.LETTER, WSOptions.defaults(WSDivSign.OBELUS, "US").paper)
        assertEquals(WSPaper.LETTER, WSOptions.defaults(WSDivSign.OBELUS, "PH").paper)
        assertEquals(WSPaper.A4, WSOptions.defaults(WSDivSign.OBELUS, "IN").paper)
        assertEquals(WSPaper.A4, WSOptions.defaults(WSDivSign.OBELUS, null).paper)
        val de = WSOptions.defaults(WSDivSign.COLON, "DE")
        assertEquals(WSDivSign.COLON, de.divSign)
        assertEquals(WSDivStyle.COLON, de.divStyle)
        assertEquals(WSDivStyle.BRACKET, WSOptions.defaults(WSDivSign.OBELUS, "IN").divStyle)
    }

    @Test
    fun optionsSurviveSaving() {
        val o = WSOptions(sheet = WSSheetMode.READ, formula = WSFormulaMode.CHIPS, chips = listOf("sf+4", "fa-6"), digits = 3, rows = 5,
            minus = false, rods = 3, mtype = "4/2", tables = "x7", upTo = 20, workLines = false, divStyle = WSDivStyle.TAIL,
            divSign = WSDivSign.COLON, answerKey = false, nameLine = false, paper = WSPaper.LETTER, pages = 10)
        assertEquals(o, WSOptions.fromJson(o.toJson()))
        // missing or broken fields fall back to the defaults (an older app version saved fewer filters)
        assertEquals(WSOptions(digits = 2), WSOptions.fromJson("""{"digits":2,"paper":"nope"}"""))
        assertEquals(WSOptions(), WSOptions.fromJson("not json"))
    }

    // ─── Times tables / division facts: each question number sits right next to its question (owner 2026-12-04) ───
    @Test
    fun tablesIndexSitsNextToItsQuestion() {
        /** Width guess made here, apart from the page code: digits and signs ~0.6 em, a space ~0.28 em, ":" ~0.3 em. */
        fun guessWidth(s: String, size: Double) = s.sumOf { size * (if (it == ' ') 0.28 else if (it == ':') 0.3 else 0.6) }
        val sets = listOf(
            WSCard.MULTIPLY to WSOptions(),
            WSCard.DIVIDE to WSOptions(),
            WSCard.DIVIDE to WSOptions(divSign = WSDivSign.COLON),
            WSCard.MULTIPLY to WSOptions(tables = "mix11-20", upTo = 20),
        )
        for ((card, opts) in sets) {
            val prims = WorksheetPage.build(card, opts, seed = 5, answers = false, text = WSText()).prims
            val indexes = mutableListOf<Pair<Double, Double>>()
            val facts = mutableListOf<WSPrim.Text>()
            for (p in prims) {
                if (p !is WSPrim.Text) continue
                if (p.color == WSColor.LABEL && p.size == 10.0 && p.s.toIntOrNull() != null && p.align == WSAlign.RIGHT) indexes += p.x to p.y
                if (p.s.endsWith(" =") && p.align == WSAlign.RIGHT) facts += p
            }
            expect(facts.isNotEmpty() && indexes.size == facts.size) { "$card ${opts.tables} one right-aligned number per question (${indexes.size} vs ${facts.size})" }
            indexes.zip(facts).forEachIndexed { i, (n, f) ->
                val gap = (f.x - guessWidth(f.s, f.size)) - n.first
                expect(gap in 2.0..14.0) { "$card #${i + 1} gap ${gap.toInt()} to '${f.s}'" }
                expect(abs(n.second - f.y) <= 6) { "$card #${i + 1} same line" }
            }
        }
        done()
    }

    // ─── Pages: 1, 3, 5 or 10 sheets in one PDF; more than 1 only with Premium; watermark on every page (owner 2026-12-04) ───
    @Test
    fun pages() {
        expect(WSOptions().pages == 1) { "one page by default" }
        expect(WSOptions.pageChoices == listOf(1, 3, 5, 10)) { "the choices are 1, 3, 5, 10" }
        expect(WorksheetAllowance.pages(10, paid = false) == 1) { "a free user gets 1 page" }
        expect(WorksheetAllowance.pages(10, paid = true) == 10) { "a paid user gets 10 pages" }
        expect(WorksheetAllowance.pages(7, paid = true) == 1) { "a number that is not a choice falls back to 1" }
        fun texts(p: List<WSPrim>) = p.filterIsInstance<WSPrim.Text>().map { it.s }
        fun hasWatermark(p: List<WSPrim>) = p.any { it is WSPrim.Watermark }
        for (card in WSCard.entries) {
            var o = WSOptions(pages = 3, answerKey = true)
            val all = WorksheetPage.allPages(card, o, seed = 7, text = WSText())
            expect(all.size == 6) { "$card 3 question pages, then 3 answer pages (${all.size})" }
            expect(all.all(::hasWatermark)) { "$card the watermark is on every page" }
            val q = WorksheetPage.pages(card, o, seed = 7, answers = false, text = WSText())
            val a = WorksheetPage.pages(card, o, seed = 7, answers = true, text = WSText())
            expect(q.map { it.toString() }.toSet().size == 3) { "$card every page has its own questions" }
            expect(all.map { it.toString() } == (q + a).map { it.toString() }) { "$card answer pages follow the question pages in the same order" }
            expect(q[0].toString() == WorksheetPage.build(card, o, seed = 7, answers = false, text = WSText()).prims.toString()) { "$card the preview is page 1" }
            expect(texts(q[1]).contains("2 / 3") && texts(a[1]).contains("2 / 3")) { "$card page 2 and its answers say 2 / 3" }
            o = o.copy(answerKey = false)
            expect(WorksheetPage.allPages(card, o, seed = 7, text = WSText()).size == 3) { "$card no answer pages when the key is off" }
            o = o.copy(pages = 1)
            val one = WorksheetPage.allPages(card, o, seed = 7, text = WSText())
            expect(one.size == 1 && texts(one[0]).none { it.contains(" / ") && it.first().isDigit() }) { "$card one page has no page number" }
        }
        done()
    }

    // ─── Final answer only: a small answer area, more questions on the page (owner 2026-12-05: it was too tall) ───
    @Test
    fun finalOnlyAnswerAreaIsSmall() {
        for (t in listOf("2x1", "3x2", "4x3")) {
            val l = WorksheetModel.layout(WSCard.MULTIPLY, WSOptions(mtype = t, workLines = false))
            val cellH = (866 - 10.0 * (l.gridRows - 1)) / l.gridRows
            val under = cellH - 20 - 46 - 1          // below the line under "× b"
            expect(under <= 36) { "final only: multiply $t answer area ${under.toInt()} units (at most 36)" }
        }
        done()
    }

    // ─── Watermark: lighter than before (owner 2026-12-05: was 14 %), still there on every page ───
    @Test
    fun watermarkIsLighter() {
        val a = WorksheetPage.watermarkOpacity
        assertTrue("watermark: lighter, 5-8 % (now $a)", a in 0.05..0.08)
    }

    // ─── Header: our bead logo at the start of the header, its words beside it (owner 2026-12-05) ───
    @Test
    fun beadLogoInHeader() {
        for (rtl in listOf(false, true)) {
            val t = WSText(rtl = rtl)
            for ((card, answers) in listOf(WSCard.MULTIPLY to false, WSCard.ADD_SUB to true, WSCard.DIVIDE to false)) {
                val prims = WorksheetPage.build(card, WSOptions(), seed = 1, answers = answers, text = t).prims
                val logos = prims.filterIsInstance<WSPrim.Logo>()
                expect(logos.size == 1) { "logo: one bead logo in the header (rtl $rtl, $card)" }
                val l = logos.firstOrNull() ?: continue
                val left = WorksheetPage.pad
                val right = WorksheetPage.pad + WorksheetPage.contentW
                expect(if (rtl) abs(l.x + l.w - right) < 0.5 else abs(l.x - left) < 0.5) { "logo: at the ${if (rtl) "right" else "left"} edge (rtl $rtl)" }
                expect(l.y >= 40 && l.y + l.h <= 116) { "logo: inside the header, above its line (y ${l.y}...${l.y + l.h})" }
                expect(abs(l.w / l.h - 2445.0 / 1675.0) < 0.01) { "logo: not stretched" }
                for (x in prims.filterIsInstance<WSPrim.Text>().filter { it.y < 116 && it.align == (if (rtl) WSAlign.RIGHT else WSAlign.LEFT) }) {
                    expect(if (rtl) x.x <= l.x - 8 else x.x >= l.x + l.w + 8) { "logo: header word '${x.s}' beside the logo, not on it (rtl $rtl)" }
                }
            }
        }
        done()
    }

    @Test
    fun pageSeedWrapsLikeUInt32() {
        // iOS: seed &+ UInt32(page - 1) &* 0x9E3779B9 (wrapping). The Int bit pattern must be the same.
        assertEquals(7, WorksheetPage.pageSeed(7, 1))
        assertEquals((7L + 0x9E3779B9L).toInt(), WorksheetPage.pageSeed(7, 2))
        assertEquals(((7L + 9L * 0x9E3779B9L) and 0xFFFFFFFFL).toInt(), WorksheetPage.pageSeed(7, 10))
    }

    // ─── Sheets made per card, for the admin's student report (read by ProgressSyncManager as "worksheets") ───
    private fun dlCounts(text: String) = com.jigar.me.utils.progress.WorksheetCounts.read(text)

    @Test
    fun downloadsCountEachFinishedSheetPerCard() {
        val first = WorksheetDownloads.adding(WSCard.ADD_SUB, "2026-12-04", null)
        assertEquals(mapOf("n" to 1, "d" to "2026-12-04"), dlCounts(first)["addSub"])
        val second = WorksheetDownloads.adding(WSCard.ADD_SUB, "2026-12-05", first)
        assertEquals(mapOf("n" to 2, "d" to "2026-12-05"), dlCounts(second)["addSub"])
        val other = WorksheetDownloads.adding(WSCard.DIVIDE, "2026-12-05", second)
        assertEquals(2, (dlCounts(other)["addSub"] as Map<*, *>)["n"])
        assertEquals(1, (dlCounts(other)["divide"] as Map<*, *>)["n"])
    }

    @Test
    fun downloadsStartAgainFromUnreadableText() {
        assertEquals(1, dlCounts(WorksheetDownloads.adding(WSCard.MULTIPLY, "2026-12-05", "not json")).size)
        assertEquals("worksheet_downloads", WorksheetDownloads.KEY)
        assertEquals(com.jigar.me.utils.progress.WorksheetCounts.KEY, WorksheetDownloads.KEY)
    }

    // Home tile (owner 2026-12-08): shown only when the Firebase "display_menu" list names "worksheets" (mirror of iOS)
    private val liveMenu = listOf("abacus_free_mode", "practice_abacus", "abacus_exercise", "exam", "ccm", "math_game", "purchase_store", "video_tutorial")

    @Test
    fun homeTileHiddenWhileFirebaseListHasNoWorksheets() {
        assertEquals(null, com.jigar.me.ui.view.home.screens.worksheets.WorksheetsTile.insertAt(liveMenu, liveMenu))
    }

    @Test
    fun homeTileRightAfterCustomChallenge() {
        assertEquals(5, com.jigar.me.ui.view.home.screens.worksheets.WorksheetsTile.insertAt(liveMenu, liveMenu + "worksheets"))
    }

    @Test
    fun homeTileAtTheEndWhenCustomChallengeIsHidden() {
        assertEquals(2, com.jigar.me.ui.view.home.screens.worksheets.WorksheetsTile.insertAt(listOf("exam", "math_game"), listOf("exam", "math_game", "worksheets")))
    }

    @Test
    fun homeTileNotTwiceWhenServerSendsItsOwn() {
        assertEquals(null, com.jigar.me.ui.view.home.screens.worksheets.WorksheetsTile.insertAt(listOf("exam", "worksheets"), listOf("exam", "worksheets")))
    }
}
