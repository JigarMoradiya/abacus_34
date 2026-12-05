package com.jigar.me.ui.view.home.screens.worksheets

import kotlin.math.abs
import kotlin.math.floor

/*
 * Sum generators for printable worksheets. Port of the website's website/src/lib/practice.ts: same seed and options
 * give the same numbers (checked by WorksheetGeneratorTest). Pure Kotlin, no Android UI.
 * iOS mirror: Abacus/Main/Worksheets/WorksheetGenerator.swift
 */

/** mulberry32: small, fast, deterministic. Same output as the website's seededRng. */
class WorksheetRng(seed: Int) {
    private var a = seed
    fun next(): Double {
        a += 0x6D2B79F5
        var t = a
        t = (t xor (t ushr 15)) * (t or 1)
        t = t xor (t + ((t xor (t ushr 7)) * (t or 61)))
        return ((t xor (t ushr 14)).toLong() and 0xFFFFFFFFL).toDouble() / 4294967296.0
    }
}

data class WSSum(val rows: List<Int>, val answer: Int)
data class WSFact(val a: Int, val b: Int, val answer: Int)

/** Digits of the first number × (or ÷) digits of the second, e.g. "3x2" or "4/1". */
data class WSDigitType(val id: String, val a: Int, val b: Int)

enum class WSMoveKind { DIRECT, SMALL_FRIEND, BIG_FRIEND, FAMILY }

object WorksheetGen {
    fun randInt(rng: WorksheetRng, min: Int, max: Int): Int = min + floor(rng.next() * (max - min + 1)).toInt()
    private fun <T> pick(rng: WorksheetRng, items: List<T>): T = items[floor(rng.next() * items.size).toInt()]
    private fun pow10(n: Int): Int { var p = 1; repeat(n) { p *= 10 }; return p }

    // ─── One rod: which move does "digit d, then +n / −n" need? Upper bead = 5, four lower beads = 1 each. ───
    fun moveKind(d: Int, n: Int, add: Boolean): WSMoveKind {
        val lower = d % 5
        if (add) {
            if (d + n >= 10) return if (moveKind(d, 10 - n, false) == WSMoveKind.DIRECT) WSMoveKind.BIG_FRIEND else WSMoveKind.FAMILY
            if (n == 5) return WSMoveKind.DIRECT
            if (n < 5) return if (lower + n <= 4) WSMoveKind.DIRECT else WSMoveKind.SMALL_FRIEND
            return if (lower + (n - 5) <= 4) WSMoveKind.DIRECT else WSMoveKind.SMALL_FRIEND
        }
        if (d - n < 0) return if (moveKind(d, 10 - n, true) == WSMoveKind.DIRECT) WSMoveKind.BIG_FRIEND else WSMoveKind.FAMILY
        if (n == 5) return WSMoveKind.DIRECT
        if (n < 5) return if (lower >= n) WSMoveKind.DIRECT else WSMoveKind.SMALL_FRIEND
        return if (lower >= n - 5) WSMoveKind.DIRECT else WSMoveKind.SMALL_FRIEND
    }

    // ─── Formula chips: "sf+4" = Small Friend +4, "bf-7" = Big Friend −7, "fa+6" = Family +6 ───
    class ChipKeys(val sf: List<String>, val bf: List<String>, val fa: List<String>)

    private fun chipRange(prefix: String, top: Int, low: Int): List<String> {
        val ns = (top downTo low).toList()
        return ns.map { "$prefix+$it" } + ns.map { "$prefix-$it" }
    }

    /** Small Friend ±4..±1, Big Friend ±9..±1, Family ±9..±6: 34 chips. */
    val chipKeys = ChipKeys(chipRange("sf", 4, 1), chipRange("bf", 9, 1), chipRange("fa", 9, 6))

    private fun prefix(k: WSMoveKind) = when (k) {
        WSMoveKind.SMALL_FRIEND -> "sf"; WSMoveKind.BIG_FRIEND -> "bf"; WSMoveKind.FAMILY -> "fa"; WSMoveKind.DIRECT -> ""
    }

    /**
     * Adds (or takes) k on rod i (0 = ones rod). Crossing 10 carries +1 / borrows −1 on the next rod, which can need
     * its own formula. Adds every chip needed to [used]. False when the carry runs off the frame. Changes [digits].
     */
    private fun moveOnRod(digits: IntArray, i: Int, k: Int, add: Boolean, used: MutableList<String>): Boolean {
        if (i >= digits.size) return false
        val d = digits[i]
        val kind = moveKind(d, k, add)
        if (kind != WSMoveKind.DIRECT) used += "${prefix(kind)}${if (add) "+" else "-"}$k"
        val crosses = if (add) d + k >= 10 else d - k < 0
        digits[i] = (d + (if (add) k else -k) + 10) % 10
        return if (crosses) moveOnRod(digits, i + 1, 1, add, used) else true
    }

    private class Cand(val k: Int, val f: IntArray, val u: List<String>)
    private class Row(val value: Int, val frame: IntArray, val used: List<String>)

    /**
     * One sum of [rowCount] numbers with [digits] digits, added rod by rod (ones rod first). Every bead move is direct
     * or one of [chips], and the sum uses at least one chip (owner rule 2026-12-03). [usage] counts chips across one
     * sheet so a mix is practised evenly. App addition: an empty [chips] set gives "direct only" sums.
     */
    fun chipSum(rng: WorksheetRng, rowCount: Int, digits: Int, chips: Set<String>, usage: MutableMap<String, Int>): WSSum {
        val rods = digits + 1
        val lo = pow10(digits - 1)
        val needChip = chips.isNotEmpty()
        fun toFrame(v: Int) = IntArray(rods) { (v / pow10(it)) % 10 }
        repeat(800) { attempt ->
            val first = randInt(rng, lo, if (attempt < 250) pow10(digits) - 1 else pow10(rods) - 1)
            var frame = toFrame(first)
            val rows = mutableListOf(first)
            val local = mutableMapOf<String, Int>()
            fun count(c: String) = (usage[c] ?: 0) + (local[c] ?: 0)
            fun buildRow(add: Boolean): Row? {
                var f = frame
                var value = 0
                val used = mutableListOf<String>()
                for (i in 0 until digits) {
                    val cands = mutableListOf<Cand>()
                    for (k in (if (i == digits - 1) 1 else 0)..9) {
                        val next = f.copyOf()
                        val u = mutableListOf<String>()
                        if (k > 0 && !moveOnRod(next, i, k, add, u)) continue
                        if (u.any { it !in chips }) continue
                        cands += Cand(k, next, u)
                    }
                    if (cands.isEmpty()) return null
                    // Half the time take a formula move, leaning to the chips this sheet has used least.
                    val withChip = cands.filter { it.u.isNotEmpty() }
                    val c = if (withChip.isNotEmpty() && rng.next() < 0.5) {
                        fun score(x: Cand) = x.u.minOf { count(it) }
                        val best = withChip.minOf { score(it) }
                        pick(rng, withChip.filter { score(it) == best })
                    } else pick(rng, cands)
                    f = c.f
                    value += c.k * pow10(i)
                    used += c.u
                }
                return Row(if (add) value else -value, f, used)
            }
            var ok = true
            var practised = false
            for (r in 1 until rowCount) {
                val order = if (rng.next() < 0.55) listOf(true, false) else listOf(false, true)
                val row = buildRow(order[0]) ?: buildRow(order[1])
                if (row == null) { ok = false; break }
                rows += row.value
                frame = row.frame
                for (c in row.used) local[c] = (local[c] ?: 0) + 1
                if (row.used.isNotEmpty()) practised = true
            }
            if (!ok || (needChip && !practised)) return@repeat
            for ((c, n) in local) usage[c] = (usage[c] ?: 0) + n
            return WSSum(rows, rows.sum())
        }
        // Not reachable for the chip sets the app offers (tests try every chip alone); never crash a sheet.
        return WSSum(listOf(lo), lo)
    }

    /** Mixed add / subtract with [digits]-digit numbers, running total never below 0 (formula "Any"). */
    fun mixedSum(rng: WorksheetRng, rowCount: Int, digits: Int, allowMinus: Boolean): WSSum {
        val lo = if (digits == 1) 1 else pow10(digits - 1)
        val hi = pow10(digits) - 1
        val rows = mutableListOf<Int>()
        var total = 0
        for (r in 0 until rowCount) {
            var v = randInt(rng, lo, hi)
            var guard = 0
            while (guard < 20 && rows.isNotEmpty() && abs(rows.last()) == v) { v = randInt(rng, lo, hi); guard++ }
            val minus = allowMinus && r > 0 && total - v >= 0 && rng.next() < 0.4
            rows += if (minus) -v else v
            total += if (minus) -v else v
        }
        return WSSum(rows, total)
    }

    /** a × b facts for [tables], b from 1 to [upTo]. Every fact once before any repeat, never the same fact twice in a row. */
    fun timesFacts(rng: WorksheetRng, count: Int, tables: List<Int>, upTo: Int = 10): List<WSFact> {
        val pool = tables.flatMap { a -> (1..upTo).map { b -> WSFact(a, b, a * b) } }
        val out = mutableListOf<WSFact>()
        while (out.size < count) {
            val round = pool.toMutableList()
            for (i in round.size - 1 downTo 1) {
                val j = floor(rng.next() * (i + 1)).toInt()
                val tmp = round[i]; round[i] = round[j]; round[j] = tmp
            }
            val last = out.lastOrNull()
            if (last != null && round.size > 1 && round[0].a == last.a && round[0].b == last.b) {
                val tmp = round[0]; round[0] = round[1]; round[1] = tmp
            }
            out += round.take(count - out.size)
        }
        return out
    }

    val multiplyTypes = listOf(
        WSDigitType("2x1", 2, 1), WSDigitType("2x2", 2, 2),
        WSDigitType("3x1", 3, 1), WSDigitType("3x2", 3, 2), WSDigitType("3x3", 3, 3),
        WSDigitType("4x1", 4, 1), WSDigitType("4x2", 4, 2), WSDigitType("4x3", 4, 3),
    )
    val divideTypes = listOf(
        WSDigitType("2/1", 2, 1), WSDigitType("3/1", 3, 1), WSDigitType("3/2", 3, 2),
        WSDigitType("4/1", 4, 1), WSDigitType("4/2", 4, 2), WSDigitType("4/3", 4, 3),
    )

    /** A number with exactly [digits] digits. 1-digit numbers are 2 to 9, so there is no × 1 or ÷ 1. */
    private fun nDigit(rng: WorksheetRng, digits: Int) =
        if (digits == 1) randInt(rng, 2, 9) else randInt(rng, pow10(digits - 1), pow10(digits) - 1)

    /** [count] multiplication facts of type a-digit × b-digit, never the same fact twice in a row. */
    fun multiplyFacts(rng: WorksheetRng, count: Int, t: WSDigitType): List<WSFact> {
        val out = mutableListOf<WSFact>()
        while (out.size < count) {
            val a = nDigit(rng, t.a)
            val b = nDigit(rng, t.b)
            val last = out.lastOrNull()
            if (last != null && last.a == a && last.b == b) continue
            out += WSFact(a, b, a * b)
        }
        return out
    }

    /** [count] division facts: a-digit number ÷ b-digit divisor, whole answer ≥ 2. Built from divisor × answer: no remainder. */
    fun divideFacts(rng: WorksheetRng, count: Int, t: WSDigitType): List<WSFact> {
        val lo = pow10(t.a - 1)
        val hi = pow10(t.a) - 1
        val out = mutableListOf<WSFact>()
        var guard = 0
        while (out.size < count && guard++ < count * 200) {
            val d = nDigit(rng, t.b)
            val qMin = maxOf(2, (lo + d - 1) / d)
            val qMax = hi / d
            if (qMin > qMax) continue
            val q = randInt(rng, qMin, qMax)
            val last = out.lastOrNull()
            if (last != null && last.b == d && last.answer == q) continue
            out += WSFact(d * q, d, q)
        }
        return out
    }

    /** One number for "Read the abacus": up to [rods] digits, with 1-9 three times in ten when rods > 1. */
    fun readNumber(rng: WorksheetRng, rods: Int): Int =
        if (rods > 1 && rng.next() < 0.3) randInt(rng, 1, 9) else randInt(rng, 1, pow10(rods) - 1)
}
