package com.jigar.me.ui.view.home.screens.worksheets

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/*
 * Worksheet options for the 3 cards (Addition & Subtraction, Multiplication, Division), how much fits on one A4 page,
 * and building the questions. Port of the pure parts of the website's WorksheetSheet.tsx (defaults, layoutFor, build,
 * subtitle). Pure Kotlin, no Android UI: same numbers as iOS for the same seed and filters.
 * iOS mirror: Abacus/Main/Worksheets/WorksheetModel.swift
 */

/** [raw] is the iOS rawValue: saved filters, the sheet id and analytics use it. */
enum class WSCard(val raw: String) { ADD_SUB("addSub"), MULTIPLY("multiply"), DIVIDE("divide") }

/** Addition & Subtraction: real sums, or the beginner "Read the abacus" sheet (owner 2026-12-04). */
enum class WSSheetMode(val raw: String) { SUMS("sums"), READ("read") }

/** Any = no formula rule (mental maths), direct = only direct bead moves, chips = only the chosen formulas. */
enum class WSFormulaMode(val raw: String) { ANY("any"), DIRECT("direct"), CHIPS("chips") }
enum class WSReadMode(val raw: String) { WRITE("write"), COLOUR("colour"), BOTH("both") }
enum class WSDivStyle(val raw: String) { BRACKET("bracket"), CORNER("corner"), COLON("colon"), TAIL("tail") }
enum class WSDivSign(val raw: String) { OBELUS("÷"), COLON(":") }
enum class WSPaper(val raw: String) { A4("a4"), LETTER("letter") }

/** "Mix 2–10", "×7" ... for Times tables and Division facts. */
data class WSTablesChoice(val id: String, val tables: List<Int>)

data class WSOptions(
    // Addition & Subtraction
    val sheet: WSSheetMode = WSSheetMode.SUMS,
    val formula: WSFormulaMode = WSFormulaMode.ANY,
    val chips: List<String> = WorksheetGen.chipKeys.sf,
    val digits: Int = 1,
    /** Numbers in each sum: 0 = mixed (3 to 7), else 3...7. */
    val rows: Int = 0,
    val minus: Boolean = true,
    val rods: Int = 2,
    val readMode: WSReadMode = WSReadMode.BOTH,
    // Multiplication / Division: "tables" or a digit type id ("3x2", "4/1")
    val mtype: String = "tables",
    val tables: String = "mix2-10",
    val upTo: Int = 10,
    val workLines: Boolean = true,
    val divStyle: WSDivStyle = WSDivStyle.BRACKET,
    val divSign: WSDivSign = WSDivSign.OBELUS,
    // Every card
    val answerKey: Boolean = true,
    val nameLine: Boolean = true,
    val paper: WSPaper = WSPaper.A4,
    /** Sheets in one PDF, each with new questions (owner 2026-12-04). More than 1 is Premium only. */
    val pages: Int = 1,
) {
    /**
     * How many filters the card shows that differ from [d] (the number on the Filters button). Filters the card hides at
     * the moment (chips while Formula is Any, tables on a long division ...) do not count.
     */
    fun changedCount(card: WSCard, d: WSOptions): Int {
        var n = listOf(answerKey != d.answerKey, nameLine != d.nameLine, paper != d.paper, pages != d.pages).count { it }
        fun add(changed: Boolean) { if (changed) n++ }
        when (card) {
            WSCard.ADD_SUB -> {
                add(sheet != d.sheet)
                if (sheet == WSSheetMode.READ) {
                    add(rods != d.rods)
                    add(readMode != d.readMode)
                } else {
                    add(formula != d.formula)
                    add(digits != d.digits)
                    add(rows != d.rows)
                    if (formula == WSFormulaMode.ANY) add(minus != d.minus)
                    if (formula == WSFormulaMode.CHIPS) add(chips.toSet() != d.chips.toSet())
                }
            }
            WSCard.MULTIPLY, WSCard.DIVIDE -> {
                add(mtype != d.mtype)
                if (card == WSCard.DIVIDE) add(divSign != d.divSign)
                if (mtype == "tables") {
                    add(tables != d.tables)
                    add(upTo != d.upTo)
                } else {
                    if (card == WSCard.DIVIDE) add(divStyle != d.divStyle)
                    add(workLines != d.workLines)
                }
            }
        }
        return n
    }

    /** The filters as JSON with the keys in sorted order (saved per card; also the base of the sheet id). */
    fun toJson(): String = JsonObject().apply {
        addProperty("answerKey", answerKey)
        add("chips", com.google.gson.JsonArray().also { a -> chips.forEach { a.add(it) } })
        addProperty("digits", digits)
        addProperty("divSign", divSign.raw)
        addProperty("divStyle", divStyle.raw)
        addProperty("formula", formula.raw)
        addProperty("minus", minus)
        addProperty("mtype", mtype)
        addProperty("nameLine", nameLine)
        addProperty("pages", pages)
        addProperty("paper", paper.raw)
        addProperty("readMode", readMode.raw)
        addProperty("rods", rods)
        addProperty("rows", rows)
        addProperty("sheet", sheet.raw)
        addProperty("tables", tables)
        addProperty("upTo", upTo)
        addProperty("workLines", workLines)
    }.toString()

    companion object {
        val pageChoices = listOf(1, 3, 5, 10)

        /** The app's Division sign setting decides the first sign; Letter paper for US, Canada, Mexico, Philippines. */
        fun defaults(divSign: WSDivSign, region: String?): WSOptions = WSOptions(
            divSign = divSign,
            divStyle = if (divSign == WSDivSign.COLON) WSDivStyle.COLON else WSDivStyle.BRACKET,
            paper = if (region in listOf("US", "CA", "MX", "PH")) WSPaper.LETTER else WSPaper.A4,
        )

        /** Saved filters back; a missing or unknown field keeps its default (an older version saved fewer). */
        fun fromJson(json: String?, base: WSOptions = WSOptions()): WSOptions {
            val o = runCatching { JsonParser.parseString(json ?: "").asJsonObject }.getOrNull() ?: return base
            fun str(k: String) = runCatching { o.get(k)?.takeIf { it.isJsonPrimitive }?.asString }.getOrNull()
            fun int(k: String) = runCatching { o.get(k)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isNumber }?.asInt }.getOrNull()
            fun bool(k: String) = runCatching { o.get(k)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isBoolean }?.asBoolean }.getOrNull()
            val chips = runCatching { o.getAsJsonArray("chips")?.map { it.asString } }.getOrNull()
            return WSOptions(
                sheet = WSSheetMode.entries.firstOrNull { it.raw == str("sheet") } ?: base.sheet,
                formula = WSFormulaMode.entries.firstOrNull { it.raw == str("formula") } ?: base.formula,
                chips = chips?.filter { it in WorksheetGen.chipKeys.sf + WorksheetGen.chipKeys.bf + WorksheetGen.chipKeys.fa } ?: base.chips,
                digits = int("digits")?.takeIf { it in 1..3 } ?: base.digits,
                rows = int("rows")?.takeIf { it == 0 || it in 3..7 } ?: base.rows,
                minus = bool("minus") ?: base.minus,
                rods = int("rods")?.takeIf { it in 1..3 } ?: base.rods,
                readMode = WSReadMode.entries.firstOrNull { it.raw == str("readMode") } ?: base.readMode,
                mtype = str("mtype")?.takeIf { it == "tables" || (WorksheetGen.multiplyTypes + WorksheetGen.divideTypes).any { t -> t.id == it } } ?: base.mtype,
                tables = str("tables")?.takeIf { id -> WorksheetModel.tablesChoices.any { it.id == id } } ?: base.tables,
                upTo = int("upTo")?.takeIf { it in listOf(10, 12, 20) } ?: base.upTo,
                workLines = bool("workLines") ?: base.workLines,
                divStyle = WSDivStyle.entries.firstOrNull { it.raw == str("divStyle") } ?: base.divStyle,
                divSign = WSDivSign.entries.firstOrNull { it.raw == str("divSign") } ?: base.divSign,
                answerKey = bool("answerKey") ?: base.answerKey,
                nameLine = bool("nameLine") ?: base.nameLine,
                paper = WSPaper.entries.firstOrNull { it.raw == str("paper") } ?: base.paper,
                pages = int("pages")?.takeIf { it in pageChoices } ?: base.pages,
            )
        }
    }
}

/** How the page is filled. Units: A4 at 96 dpi (794 x 1123), same as the website. */
data class WSLayout(
    val cols: Int,
    val gridRows: Int,
    val count: Int,
    val drawCount: Int,
    val font: Double,
    val rowLens: List<Int>? = null,
    val rowFr: List<Double>? = null,
    val workLines: Int = 0,
)

sealed class WSBuilt {
    data class Read(val read: List<Int>, val draw: List<Int>, val rods: Int) : WSBuilt()
    data class Sums(val sums: List<WSSum>) : WSBuilt()
    data class Times(val op: String, val facts: List<WSFact>) : WSBuilt()
    data class Column(val facts: List<WSFact>, val workLines: Int) : WSBuilt()
    data class LongDiv(val facts: List<WSFact>, val workLines: Int, val style: WSDivStyle, val sign: WSDivSign) : WSBuilt()
}

private fun Double.floorInt(): Int = floor(this).toInt()

object WorksheetModel {
    const val pageW = 794.0
    const val pageH = 1123.0
    /** Planned height for questions (the real body is 866: rows stretch to fill it), same as the website. */
    const val bodyPlan = 858.0

    val tablesChoices: List<WSTablesChoice> = listOf(
        WSTablesChoice("mix2-10", (2..10).toList()),
        WSTablesChoice("mix11-20", (11..20).toList()),
        WSTablesChoice("mix2-20", (2..20).toList()),
    ) + (2..20).map { WSTablesChoice("x$it", listOf(it)) }

    fun digitType(card: WSCard, id: String): WSDigitType? = when (card) {
        WSCard.MULTIPLY -> WorksheetGen.multiplyTypes.firstOrNull { it.id == id }
        WSCard.DIVIDE -> WorksheetGen.divideTypes.firstOrNull { it.id == id }
        WSCard.ADD_SUB -> null
    }

    /** Rough number of characters across one long division, to pick how many fit side by side. */
    fun divChars(st: WSDivStyle, a: Int, b: Int): Int {
        val q = a - b + 1
        return when (st) {
            WSDivStyle.BRACKET -> a + b + 1
            WSDivStyle.CORNER -> a + max(b, q) + 2
            WSDivStyle.COLON, WSDivStyle.TAIL -> a + b + q + 3
        }
    }

    fun layout(card: WSCard, o: WSOptions): WSLayout {
        val body = bodyPlan
        if (card == WSCard.ADD_SUB && o.sheet == WSSheetMode.READ) {
            val cols = if (o.rods == 3) 5 else 6
            val gap = 12.0
            if (o.readMode == WSReadMode.COLOUR) {
                val gridRows = max(1, ((body - 30 + gap) / (140 + gap)).floorInt())
                return WSLayout(cols, gridRows, count = 0, drawCount = cols * gridRows, font = 18.0)
            }
            val partB = if (o.readMode == WSReadMode.BOTH) 28.0 + 22 + 112 + 30 else 0.0
            val gridRows = max(1, ((body - 30 - partB + gap) / (150 + gap)).floorInt())
            return WSLayout(cols, gridRows, count = cols * gridRows, drawCount = if (o.readMode == WSReadMode.BOTH) cols else 0, font = 18.0)
        }
        val t = if (card != WSCard.ADD_SUB) digitType(card, o.mtype) else null
        if (t != null) {
            val width = t.a + t.b
            val gap = 10.0
            val finalOnly = !o.workLines
            if (card == WSCard.MULTIPLY) {
                val cols = if (width <= 4) 8 else if (width == 5) 7 else if (width == 6) 6 else 5
                val workLines = if (t.b >= 2 && !finalOnly) t.b else 0
                val workSpace = if (workLines > 0) workLines * 21.0 + 6 else 0.0
                // final answer only: a small answer space (owner 2026-12-05: it was too tall)
                val boxMin = if (workLines > 0) 22.0 + 42 + 4 + workSpace + 32 + 8 else 22.0 + 42 + 4 + 26 + 4
                val gridRows = max(1, ((body + gap) / (boxMin + gap)).floorInt())
                return WSLayout(cols, gridRows, count = cols * gridRows, drawCount = 0, font = 15.0, workLines = workLines)
            }
            val workLines = if (finalOnly) 0 else min(8, 2 * (t.a - t.b + 1))
            val need = if (finalOnly) (t.a + t.b + 4) * 9.5 + 26 else divChars(o.divStyle, t.a, t.b) * 11.2 + 34
            val cols = max(4, min(8, ((704 + gap) / (need + gap)).floorInt()))
            val oneLine = o.divStyle == WSDivStyle.TAIL || o.divStyle == WSDivStyle.COLON
            val sumH = if (oneLine) 32.0 else 60.0
            val boxMin = if (finalOnly) 22.0 + 21 + 6 + 34 + 8 else 22 + sumH + workLines * 20.0 + 10
            val gridRows = max(1, ((body + gap) / (boxMin + gap)).floorInt())
            return WSLayout(cols, gridRows, count = cols * gridRows, drawCount = 0, font = 15.0, workLines = workLines)
        }
        if (card != WSCard.ADD_SUB) {
            val gridRows = ((body + 6) / 46).floorInt()
            return WSLayout(cols = 3, gridRows = gridRows, count = 3 * gridRows, drawCount = 0, font = 20.0)
        }
        // Sums: 8 columns, 6 for 3-digit numbers. Mixed = row 1 has 3 numbers per sum, row 2 has 4 ... up to 7.
        val cols = if (o.digits == 3) 6 else 8
        val font = 15.0
        val gap = 10.0
        fun boxMin(n: Int) = 22 + n * (font + 6) + 32 + 8
        val rowLens = mutableListOf<Int>()
        var used = 0.0
        for (r in 0 until 12) {
            val n = if (o.rows == 0) min(3 + r, 7) else o.rows
            val need = boxMin(n) + (if (r > 0) gap else 0.0)
            if (used + need > body) break
            rowLens += n
            used += need
        }
        // Space left at the bottom? Add short rows (4 numbers, else 3) so the page is full of questions.
        for (n in listOf(4, 3)) {
            while (used + gap + boxMin(n) <= body) {
                rowLens += n
                used += gap + boxMin(n)
            }
        }
        return WSLayout(cols, rowLens.size, count = cols * rowLens.size, drawCount = 0, font = font,
            rowLens = rowLens, rowFr = rowLens.map(::boxMin))
    }

    fun build(card: WSCard, seed: Int, o: WSOptions, l: WSLayout): WSBuilt {
        val rng = WorksheetRng(seed)
        val n = l.count
        when (card) {
            WSCard.ADD_SUB -> {
                if (o.sheet == WSSheetMode.READ) {
                    val read = (0 until n).map { WorksheetGen.readNumber(rng, o.rods) }
                    val draw = (0 until l.drawCount).map { WorksheetGen.readNumber(rng, o.rods) }
                    return WSBuilt.Read(read, draw, o.rods)
                }
                if (o.formula == WSFormulaMode.CHIPS && o.chips.isEmpty()) return WSBuilt.Sums(emptyList())
                val chips: Set<String> = if (o.formula == WSFormulaMode.CHIPS) o.chips.toSet() else emptySet()
                val usage = mutableMapOf<String, Int>()
                val sums = mutableListOf<WSSum>()
                for (len in l.rowLens.orEmpty()) {
                    repeat(l.cols) {
                        sums += if (o.formula == WSFormulaMode.ANY) WorksheetGen.mixedSum(rng, len, o.digits, o.minus)
                        else WorksheetGen.chipSum(rng, len, o.digits, chips, usage)
                    }
                }
                return WSBuilt.Sums(sums)
            }
            WSCard.MULTIPLY, WSCard.DIVIDE -> {
                val t = digitType(card, o.mtype)
                if (t != null) {
                    return if (card == WSCard.DIVIDE) WSBuilt.LongDiv(WorksheetGen.divideFacts(rng, n, t), l.workLines, o.divStyle, o.divSign)
                    else WSBuilt.Column(WorksheetGen.multiplyFacts(rng, n, t), l.workLines)
                }
                val tables = (tablesChoices.firstOrNull { it.id == o.tables } ?: tablesChoices[0]).tables
                val facts = WorksheetGen.timesFacts(rng, n, tables, o.upTo)
                // Division is the same fact turned round: 7 x 8 = 56 becomes 56 ÷ 7 = 8, so the answer is always whole.
                return if (card == WSCard.DIVIDE) WSBuilt.Times(o.divSign.raw, facts.map { WSFact(it.answer, it.a, it.b) })
                else WSBuilt.Times("×", facts)
            }
        }
    }
}

/**
 * Free users after the free window print or share 1 sheet a day (owner 2026-12-04); Premium and the free window have no
 * limit. The answer page belongs to its sheet, and printing then sharing the same sheet counts once.
 */
object WorksheetAllowance {
    /**
     * true = this Print / Share may go ahead. [today] / [usedDay] are local days ("2026-12-04"); [usedSheet] is the sheet
     * that used today's free turn. [locked] = "nothing free" mode (Remote Config `free_core_after_window` = 0): no free
     * sheet at all, every Print / Share opens the paywall (owner 2026-12-05).
     */
    fun allowed(unlimited: Boolean, locked: Boolean = false, sheet: String, today: String, usedDay: String?, usedSheet: String?): Boolean {
        if (unlimited) return true
        if (locked) return false
        return usedDay != today || usedSheet == sheet
    }

    /** Pages in the PDF: the choice for a paid user, always 1 for everyone else, the free window too (owner 2026-12-04). */
    fun pages(wanted: Int, paid: Boolean): Int = if (paid && wanted in WSOptions.pageChoices) wanted else 1

    /**
     * The sheet the maker opens on: a free user who already used today's sheet on this card gets that sheet back (print now,
     * share or reprint later = still the same sheet); everyone else gets [fresh]. The seed is read from today's sheet id.
     */
    fun startSeed(card: WSCard, unlimited: Boolean, today: String, usedDay: String?, usedSheet: String?, fresh: Int): Int {
        if (unlimited || usedDay != today || usedSheet == null) return fresh
        val parts = usedSheet.split("-", limit = 3)
        if (parts.size != 3 || parts[0] != card.raw) return fresh
        return parts[1].toUIntOrNull()?.toInt() ?: fresh
    }

    /** Same id = same questions: the answer page, the name line, the paper size and ÷ / : do not make a new sheet. */
    fun sheetId(card: WSCard, o: WSOptions, seed: Int): String {
        // ÷ or : is only the printed sign: same questions, same sheet
        val q = o.copy(answerKey = true, nameLine = true, paper = WSPaper.A4, divSign = WSDivSign.OBELUS)
        return "${card.raw}-${seed.toUInt()}-${q.toJson()}"
    }
}

/**
 * Sheets printed or shared per card, for the admin's student report: { "<card>": { "n": count, "d": "yyyy-MM-dd" } }.
 * Every finished Print / Share counts (a reprint too); ProgressSyncManager reads it under the same key (WorksheetCounts).
 * Same as iOS.
 */
object WorksheetDownloads {
    const val KEY = "worksheet_downloads"

    /** The saved text after one more sheet of [card] on [day]; an unreadable [text] starts again. */
    fun adding(card: WSCard, day: String, text: String?): String {
        val all = runCatching { JsonParser.parseString(text ?: "").asJsonObject }.getOrNull() ?: JsonObject()
        val old = all.get(card.raw)?.takeIf { it.isJsonObject }?.asJsonObject?.get("n")
        val n = old?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isNumber }?.asInt ?: 0
        all.add(card.raw, JsonObject().apply {
            addProperty("n", maxOf(n, 0) + 1)
            addProperty("d", day)
        })
        return all.toString()
    }
}

/**
 * Where the PDFs live (owner 2026-12-05): one folder per PDF in the app's private cache, so the shared file keeps its
 * clean name and a new PDF never replaces one another app may still be reading (a slow Drive upload). PDFs older than
 * 1 day are deleted when a new one is made. Same as iOS.
 */
object WorksheetFiles {
    const val KEEP_MS = 86_400_000L

    /** Deletes what in [folder] is older than [KEEP_MS]. */
    fun clean(folder: java.io.File, now: Long) {
        folder.listFiles()?.forEach { if (now - it.lastModified() > KEEP_MS) it.deleteRecursively() }
    }

    /** A new, empty place for a PDF called "[name].pdf" (old PDFs cleaned first). */
    fun newPdf(folder: java.io.File, name: String, now: Long): java.io.File {
        clean(folder, now)
        var stamp = now
        var dir = java.io.File(folder, stamp.toString())
        while (dir.exists()) {
            stamp++
            dir = java.io.File(folder, stamp.toString())
        }
        dir.mkdirs()
        return java.io.File(dir, "$name.pdf")
    }
}

/**
 * The Worksheets tile on Home (owner 2026-12-08): the app draws it itself (no server row), and the Firebase "display_menu" list
 * switches it on and off like the other tiles: it shows only when that list names "worksheets". Same rule on iOS.
 */
object WorksheetsTile {
    /**
     * Where to put the tile among the Home tiles [names], or null to leave it out: not in [shown] (the Firebase list), or the
     * server already sends its own. Right after Custom Challenge, else at the end.
     */
    fun insertAt(names: List<String>, shown: List<String>): Int? {
        val name = com.jigar.me.utils.AppConstants.HomeClicks.Menu_Worksheets
        if (name !in shown || name in names) return null
        val ccm = names.indexOf(com.jigar.me.utils.AppConstants.HomeClicks.Menu_CCM)
        return if (ccm >= 0) ccm + 1 else names.size
    }
}
