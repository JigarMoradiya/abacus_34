package com.jigar.me

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.jigar.me.ui.view.home.screens.worksheets.WSFact
import com.jigar.me.ui.view.home.screens.worksheets.WSSum
import com.jigar.me.ui.view.home.screens.worksheets.WorksheetGen
import com.jigar.me.ui.view.home.screens.worksheets.WorksheetRng
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * Worksheet generator (mirror of iOS Scripts/WorksheetTests/main.swift).
 * 1. Same seed + options = same numbers as the website: worksheet_vectors.json is made by
 *    iOS/Scripts/WorksheetTests/make_vectors.mts from website/src/lib/practice.ts.
 * 2. Formula rule (owner 2026-12-03): a sum uses ONLY the chosen formula chips plus direct moves, and at least one
 *    chosen chip. Checked with a bead simulator written from the bead rules, not from moveKind.
 * 3. Multiplication / division answers exact, digit counts right, no remainders.
 */
class WorksheetGeneratorTest {

    private val json: JsonObject by lazy {
        val text = javaClass.classLoader!!.getResourceAsStream("worksheet_vectors.json")!!.bufferedReader().readText()
        JsonParser.parseString(text).asJsonObject
    }

    private fun list(key: String) = json.getAsJsonArray(key).map { it.asJsonObject }
    private fun ints(a: JsonArray) = a.map { it.asInt }
    private fun sums(a: JsonArray) = a.map { val o = it.asJsonObject; WSSum(ints(o.getAsJsonArray("rows")), o.get("answer").asInt) }
    private fun facts(a: JsonArray) = a.map { val o = it.asJsonObject; WSFact(o.get("a").asInt, o.get("b").asInt, o.get("answer").asInt) }
    private fun rng(o: JsonObject) = WorksheetRng(o.get("seed").asLong.toInt())

    @Test
    fun rngMatchesWebsite() {
        for (v in list("rng")) {
            val r = rng(v)
            val want = v.getAsJsonArray("values").map { it.asDouble }
            assertEquals("seed ${v.get("seed")}", want, want.map { r.next() })
        }
    }

    @Test
    fun mixedSumMatchesWebsite() {
        for (v in list("mixed")) {
            val r = rng(v)
            for (w in sums(v.getAsJsonArray("sums"))) {
                assertEquals("mixed seed ${v.get("seed")}", w,
                    WorksheetGen.mixedSum(r, v.get("rows").asInt, v.get("digits").asInt, v.get("minus").asBoolean))
            }
        }
    }

    @Test
    fun chipSumMatchesWebsite() {
        for (v in list("chip")) {
            val r = rng(v)
            val chips = v.getAsJsonArray("chips").map { it.asString }.toSet()
            val usage = mutableMapOf<String, Int>()
            ints(v.getAsJsonArray("rowCounts")).zip(sums(v.getAsJsonArray("sums"))).forEach { (n, w) ->
                assertEquals("chip ${v.get("name")}", w, WorksheetGen.chipSum(r, n, v.get("digits").asInt, chips, usage))
            }
        }
    }

    @Test
    fun factsMatchWebsite() {
        for (v in list("times")) {
            assertEquals("times", facts(v.getAsJsonArray("facts")),
                WorksheetGen.timesFacts(rng(v), v.get("count").asInt, ints(v.getAsJsonArray("tables")), v.get("upTo").asInt))
        }
        for (v in list("multiply")) {
            val t = WorksheetGen.multiplyTypes.first { it.id == v.get("type").asString }
            assertEquals("multiply ${t.id}", facts(v.getAsJsonArray("facts")), WorksheetGen.multiplyFacts(rng(v), v.get("count").asInt, t))
        }
        for (v in list("divide")) {
            val t = WorksheetGen.divideTypes.first { it.id == v.get("type").asString }
            assertEquals("divide ${t.id}", facts(v.getAsJsonArray("facts")), WorksheetGen.divideFacts(rng(v), v.get("count").asInt, t))
        }
        for (v in list("read")) {
            val r = rng(v)
            val want = ints(v.getAsJsonArray("nums"))
            assertEquals("read", want, want.map { WorksheetGen.readNumber(r, v.get("rods").asInt) })
        }
    }

    // ─── Bead simulator: upper bead = 5, four lower beads = 1 each ───
    private fun directAdd(d: Int, k: Int): Boolean { val up = d >= 5; val lo = d % 5; return if (k <= 4) lo + k <= 4 else if (k == 5) !up else !up && lo + (k - 5) <= 4 }
    private fun directSub(d: Int, k: Int): Boolean { val up = d >= 5; val lo = d % 5; return if (k <= 4) lo >= k else if (k == 5) up else up && lo >= k - 5 }
    private fun smallAdd(d: Int, k: Int) = k <= 4 && !directAdd(d, k) && d < 5 && d % 5 >= 5 - k
    private fun smallSub(d: Int, k: Int) = k <= 4 && !directSub(d, k) && d >= 5 && d % 5 + (5 - k) <= 4

    private fun beadMove(d: Int, k: Int, add: Boolean): String? = if (add) {
        when {
            d + k <= 9 -> if (directAdd(d, k)) "direct" else if (smallAdd(d, k)) "sf+$k" else null
            directSub(d, 10 - k) -> "bf+$k"
            smallSub(d, 10 - k) -> "fa+$k"
            else -> null
        }
    } else {
        when {
            d - k >= 0 -> if (directSub(d, k)) "direct" else if (smallSub(d, k)) "sf-$k" else null
            directAdd(d, 10 - k) -> "bf-$k"
            smallAdd(d, 10 - k) -> "fa-$k"
            else -> null
        }
    }

    /** Plays a sum on a 7-rod frame, ones rod first, carries ripple. Every formula used, or null if a move is impossible. */
    private fun playSum(rows: List<Int>): List<String>? {
        val first = rows.first()
        if (first < 0) return null
        var p = 1
        val rod = IntArray(7) { val v = (first / p) % 10; p *= 10; v }
        val used = mutableListOf<String>()
        fun apply(i: Int, k: Int, add: Boolean): Boolean {
            if (i >= rod.size) return false
            val m = beadMove(rod[i], k, add) ?: return false
            if (m != "direct") used += m
            val crosses = if (add) rod[i] + k >= 10 else rod[i] - k < 0
            rod[i] = (rod[i] + (if (add) k else -k) + 10) % 10
            return if (crosses) apply(i + 1, 1, add) else true
        }
        for (v in rows.drop(1)) {
            var a = abs(v)
            var i = 0
            while (a > 0) {
                val k = a % 10
                if (k > 0 && !apply(i, k, v > 0)) return null
                a /= 10; i++
            }
        }
        return used
    }

    @Test
    fun sumsUseOnlyTheChosenFormulas() {
        val all = WorksheetGen.chipKeys.sf + WorksheetGen.chipKeys.bf + WorksheetGen.chipKeys.fa
        val cases = mutableListOf<Triple<String, Set<String>, Int>>()
        all.forEach { cases += Triple("$it alone", setOf(it), 1); cases += Triple("$it alone 2d", setOf(it), 2) }
        cases += Triple("sf+4 bf+4", setOf("sf+4", "bf+4"), 1)
        cases += Triple("sf all", WorksheetGen.chipKeys.sf.toSet(), 1)
        cases += Triple("bf all 2d", WorksheetGen.chipKeys.bf.toSet(), 2)
        cases += Triple("fa all 3d", WorksheetGen.chipKeys.fa.toSet(), 3)
        cases += Triple("all 3d", all.toSet(), 3)
        cases += Triple("sf-2 fa-7 bf+9", setOf("sf-2", "fa-7", "bf+9"), 2)
        for (d in 1..3) cases += Triple("direct only ${d}d", emptySet(), d)
        for ((name, chips, digits) in cases) {
            val r = WorksheetRng(77)
            val usage = mutableMapOf<String, Int>()
            repeat(120) { i ->
                val s = WorksheetGen.chipSum(r, 3 + i % 5, digits, chips, usage)
                val used = playSum(s.rows)
                assertNotNull("$name #$i impossible move ${s.rows}", used)
                assertTrue("$name #$i unchosen formula in ${s.rows}: $used", used!!.all { it in chips })
                assertTrue("$name #$i chosen formula use in ${s.rows}", if (chips.isEmpty()) used.isEmpty() else used.isNotEmpty())
                assertEquals("$name #$i answer", s.rows.sum(), s.answer)
                assertEquals("$name #$i rows", 3 + i % 5, s.rows.size)
            }
        }
    }

    @Test
    fun multiplicationAndDivisionAreExact() {
        val r = WorksheetRng(31)
        for (t in WorksheetGen.multiplyTypes) for (f in WorksheetGen.multiplyFacts(r, 60, t)) {
            assertTrue("$t $f", f.answer == f.a * f.b && f.a.toString().length == t.a && f.b.toString().length == t.b && f.b != 1)
        }
        for (t in WorksheetGen.divideTypes) {
            val fs = WorksheetGen.divideFacts(r, 60, t)
            assertEquals("$t count", 60, fs.size)
            for (f in fs) assertTrue("$t $f", f.a == f.b * f.answer && f.answer >= 2 && f.a.toString().length == t.a && f.b.toString().length == t.b)
        }
    }
}
