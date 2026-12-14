package com.jigar.me

import com.google.gson.JsonParser
import com.jigar.me.ui.view.home.screens.grade_test.GTKind
import com.jigar.me.ui.view.home.screens.grade_test.GTLearn
import com.jigar.me.ui.view.home.screens.grade_test.GTName
import com.jigar.me.ui.view.home.screens.grade_test.GTProgress
import com.jigar.me.ui.view.home.screens.grade_test.GTQuestion
import com.jigar.me.ui.view.home.screens.grade_test.GTRecord
import com.jigar.me.ui.view.home.screens.grade_test.GTScore
import com.jigar.me.ui.view.home.screens.grade_test.GTStatus
import com.jigar.me.ui.view.home.screens.grade_test.GradeTestContent
import com.jigar.me.ui.view.home.screens.grade_test.GradeTestStore
import com.jigar.me.utils.progress.LevelRound
import com.jigar.me.utils.progress.RoundQuestion
import com.jigar.me.utils.progress.RoundQueue
import com.jigar.me.ui.view.home.screens.worksheets.WorksheetGen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs

/**
 * Grade Test rules (spec grade_test/SPEC.md, mirror of the iPhone's GradeTestContent tests).
 * 1. Every grade, 200+ seeds: the right parts, 10 questions each, digit counts, no running total below 0, exact divisions,
 *    right answers.
 * 2. Formula rules: Grade 1-2 direct moves only (Grade 1 plus only), Grade 3 small friends, Grade 4 big friends and family,
 *    played on a bead simulator written from the bead rules (same as WorksheetGeneratorTest).
 * 3. Pass = 8 of 10 in every part (79% fails, 80% passes), stars, the grade label in en / ja / zh / ko / hi.
 */
class GradeTestContentTest {

    private val seeds = (1..220).map { it * 7919 + 13 }

    @Test
    fun everyGradeMakesValidQuestions() {
        for (g in GradeTestContent.grades) {
            for (seed in seeds) {
                val parts = GradeTestContent.generate(g.n, seed)
                assertEquals("grade ${g.n} parts", g.parts.size, parts.size)
                parts.forEachIndexed { i, part ->
                    assertEquals("grade ${g.n} part $i kind", g.parts[i].kind, part.spec.kind)
                    assertEquals("grade ${g.n} part $i count", 10, part.questions.size)
                    for (q in part.questions) checkQuestion("grade ${g.n} seed $seed part ${part.spec.kind}", q, part.spec.digits, part.spec.rows)
                    if (part.spec.kind == GTKind.MULDIV) {
                        // the × block, then the ÷ block, in the spec's counts
                        val want = part.spec.facts.flatMap { b -> List(b.count) { b } }
                        part.questions.zip(want).forEach { (q, b) ->
                            assertEquals("$g order", if (b.divide) '÷' else '×', q.op)
                            assertEquals("digits a $q", b.a, abs(q.numbers[0]).toString().length)
                            assertEquals("digits b $q", b.b, abs(q.numbers[1]).toString().length)
                        }
                    }
                }
            }
        }
    }

    private fun checkQuestion(where: String, q: GTQuestion, digits: Int, rows: Int) {
        if (q.isFact) {
            val (a, b) = q.numbers
            assertTrue("$where $q b > 1", b > 1)
            if (q.op == '÷') {
                assertEquals("$where $q exact", 0, a % b)
                assertEquals("$where $q answer", a / b, q.answer)
                assertTrue("$where $q answer >= 2", q.answer >= 2)
            } else {
                assertEquals("$where $q answer", a.toLong() * b, q.answer.toLong())
            }
            return
        }
        assertEquals("$where $q rows", rows, q.numbers.size)
        assertTrue("$where $q first > 0", q.numbers.first() > 0)
        var total = 0
        for (v in q.numbers) {
            assertEquals("$where $q digits of $v", digits, abs(v).toString().length)
            total += v
            assertTrue("$where $q running total < 0", total >= 0)
        }
        assertEquals("$where $q answer", total, q.answer)
    }

    // owner check 2026-12-10: Grade 1 answers were almost all 9 (a child could guess); in a sum part one answer at most 3 times (Grade 1 can only make 3, 4, 7, 8, 9)
    @Test
    fun sumPartsUseAnAnswerAtMostThreeTimes() {
        for (g in GradeTestContent.grades) for (seed in seeds) {
            for (part in GradeTestContent.generate(g.n, seed)) {
                if (part.spec.kind == GTKind.MULDIV) continue
                val most = part.questions.groupingBy { it.answer }.eachCount().values.maxOrNull() ?: 0
                assertTrue("grade ${g.n} seed $seed ${part.spec.kind} answers ${part.questions.map { it.answer }}", most <= 3)
            }
            val practice = GradeTestContent.practice(g.n, 0, seed)
            if (practice.spec.kind != GTKind.MULDIV) {
                val most = practice.questions.groupingBy { it.answer }.eachCount().values.maxOrNull() ?: 0
                assertTrue("grade ${g.n} practice seed $seed answers ${practice.questions.map { it.answer }}", most <= 3)
            }
        }
    }

    @Test
    fun sameSeedSameQuestionsNewSeedNewQuestions() {
        assertEquals(GradeTestContent.generate(7, 42), GradeTestContent.generate(7, 42))
        assertTrue(GradeTestContent.generate(7, 42) != GradeTestContent.generate(7, 43))
        // practice: one part, 10 questions, the same rules
        for (g in GradeTestContent.grades) g.parts.indices.forEach { i ->
            val p = GradeTestContent.practice(g.n, i, 5)
            assertEquals(g.parts[i], p.spec)
            assertEquals(10, p.questions.size)
            p.questions.forEach { checkQuestion("practice ${g.n}", it, p.spec.digits, p.spec.rows) }
        }
    }

    // ─── Bead simulator: upper bead = 5, four lower beads = 1 each (copy of WorksheetGeneratorTest) ───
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
    fun formulaRulesOfGrades1To4() {
        val sf = WorksheetGen.chipKeys.sf.toSet()
        val bigAndFamily = (WorksheetGen.chipKeys.bf + WorksheetGen.chipKeys.fa).toSet()
        for (seed in seeds) {
            val g1 = GradeTestContent.generate(1, seed).single()
            for (q in g1.questions) {
                assertTrue("G1 plus only $q", q.numbers.all { it > 0 })
                assertEquals("G1 direct only $q", emptyList<String>(), playSum(q.numbers))
                assertTrue("G1 total <= 9 $q", q.answer <= 9)
            }
            val g2 = GradeTestContent.generate(2, seed).single()
            for (q in g2.questions) assertEquals("G2 direct only $q", emptyList<String>(), playSum(q.numbers))
            val g3 = GradeTestContent.generate(3, seed).single()
            for (q in g3.questions) {
                val used = playSum(q.numbers)
                assertNotNull("G3 impossible $q", used)
                assertTrue("G3 small friends only $q $used", used!!.all { it in sf })
                assertTrue("G3 uses a small friend $q", used.isNotEmpty())
            }
            val g4 = GradeTestContent.generate(4, seed).first()
            for (q in g4.questions) {
                val used = playSum(q.numbers)
                assertNotNull("G4 impossible $q", used)
                assertTrue("G4 big friend / family only $q $used", used!!.all { it in bigAndFamily })
                assertTrue("G4 uses a big friend or family move $q", used.isNotEmpty())
            }
        }
    }

    @Test
    fun theGradeTable() {
        val partCounts = listOf(1, 1, 1, 2, 2, 3, 4, 4, 5, 5)
        GradeTestContent.grades.forEachIndexed { i, g ->
            assertEquals(i + 1, g.n)
            assertEquals("grade ${g.n}", partCounts[i], g.parts.size)
            assertEquals(GTKind.VISUAL, g.parts.first().kind)
            assertEquals(g.parts.size * 3, g.minutes)
        }
        assertEquals(listOf(900, 800, 700, 600), (7..10).map { n -> GradeTestContent.grade(n).parts.first { it.kind == GTKind.FLASH }.flashMs })
        assertTrue(GradeTestContent.isFree(1) && GradeTestContent.isFree(2) && !GradeTestContent.isFree(3))
        assertEquals("4+3-2+1", GTQuestion(GTKind.VISUAL, listOf(4, 3, -2, 1), '+', 6).serverText)
        assertEquals("47×6", GTQuestion(GTKind.MULDIV, listOf(47, 6), '×', 282).serverText)
        assertEquals("84÷7", GTQuestion(GTKind.MULDIV, listOf(84, 7), '÷', 12).serverText)
    }

    @Test
    fun passNeedsEightOfTenInEveryPart() {
        assertTrue(GradeTestContent.isPass(listOf(GTScore(8, 10))))
        assertFalse(GradeTestContent.isPass(listOf(GTScore(7, 10))))
        assertFalse(GradeTestContent.isPass(listOf(GTScore(10, 10), GTScore(7, 10))))
        assertTrue(GradeTestContent.isPass(listOf(GTScore(10, 10), GTScore(8, 10), GTScore(9, 10))))
        // 79% fails, 80% passes
        assertFalse(GradeTestContent.isPass(listOf(GTScore(79, 100))))
        assertTrue(GradeTestContent.isPass(listOf(GTScore(80, 100))))
        assertFalse(GradeTestContent.isPass(emptyList()))
        assertFalse(GradeTestContent.isPass(listOf(GTScore(0, 0))))
    }

    @Test
    fun stars() {
        assertEquals(3, GradeTestContent.stars(40, 40, true))
        assertEquals(2, GradeTestContent.stars(36, 40, true))
        assertEquals(1, GradeTestContent.stars(35, 40, true))
        assertEquals(2, GradeTestContent.stars(9, 10, true))
        assertEquals(1, GradeTestContent.stars(8, 10, true))
        assertEquals(0, GradeTestContent.stars(40, 40, false))
    }

    @Test
    fun statusOrderAndLearnLinks() {
        assertEquals(GTStatus.PASSED, GradeTestContent.status(2, 3))
        assertEquals(GTStatus.PASSED, GradeTestContent.status(3, 3))
        assertEquals(GTStatus.NEXT, GradeTestContent.status(4, 3))
        assertEquals(GTStatus.LOCKED, GradeTestContent.status(5, 3))
        assertEquals(1, GradeTestContent.openingGrade(0))
        assertEquals(10, GradeTestContent.openingGrade(10))
        assertEquals(GTLearn.Level2(1, 2), GradeTestContent.learnLink(1, GTKind.VISUAL))
        assertEquals(GTLearn.Level2(6, 7), GradeTestContent.learnLink(3, GTKind.VISUAL))
        assertEquals(GTLearn.Level2(8, 10), GradeTestContent.learnLink(4, GTKind.VISUAL))
        assertNull(GradeTestContent.learnLink(4, GTKind.MENTAL))
        assertNull(GradeTestContent.learnLink(5, GTKind.VISUAL))
        assertEquals(GTLearn.TimesTables, GradeTestContent.learnLink(8, GTKind.MULDIV))
        assertNull(GradeTestContent.learnLink(9, GTKind.LISTEN))
    }

    @Test
    fun progressKeepsTheBestPassAndPassesLowerGrades() {
        var p = GTProgress()
        p = GTProgress.afterAttempt(p, 3, 7, 10, passed = false, at = 1)
        assertEquals(0, p.highestPassed)
        p = GTProgress.afterAttempt(p, 3, 8, 10, passed = true, at = 2)
        p = GTProgress.afterAttempt(p, 3, 10, 10, passed = true, at = 3)
        p = GTProgress.afterAttempt(p, 3, 9, 10, passed = true, at = 4)
        assertEquals(3, p.highestPassed)
        assertEquals(GTRecord(3, 10, 10, 3, 3), p.records[3])
        assertTrue(p.passed(1) && p.passed(2))
        assertEquals(listOf(3), p.certificates.map { it.grade })   // certificates only for grades actually taken
        assertEquals(p, GTProgress.decode(GTProgress.encode(p)))
        assertEquals(GTProgress(), GTProgress.decode("not json"))
    }

    @Test
    fun restoredPassesMerge() {
        val json = JsonParser.parseString(
            """[{"level":5,"right":17,"total":20,"played_at":"2026-12-09 10:00:00"},{"level":"2","right":"10","total":"10"},{"level":11,"right":1,"total":1},{"bad":1}]"""
        )
        val restored = GTProgress.parseRestored(json)
        assertEquals(3, restored.size)
        val local = GTProgress(2, mapOf(2 to GTRecord(2, 9, 10, 2, 5)))
        val merged = GTProgress.mergeRestored(local, restored)
        assertEquals(5, merged.highestPassed)
        assertEquals(GTRecord(2, 10, 10, 3, 0), merged.records[2])   // the better pass is kept
        assertEquals(1, merged.records[5]!!.stars)
        assertEquals(1796810400000L, merged.records[5]!!.playedAt)  // UTC
        assertEquals(emptyList<GTRecord>(), GTProgress.parseRestored(null))
        assertEquals(local, GTProgress.mergeRestored(local, emptyList()))
    }

    @Test
    fun childName() {
        assertEquals("Aarav", GTName.clean("  Aarav  "))
        assertEquals("Mia Rose", GTName.clean("Mia   Rose"))
        assertEquals(20, GTName.clean("A".repeat(40)).length)
        assertEquals("", GTName.clean("   "))
    }

    // ─── Labels: "Grade %d" from each language's strings.xml ───

    private fun gradeFormat(folder: String): String {
        val file = listOf("src/main/res", "app/src/main/res").map { File(it, "$folder/strings.xml") }.first { it.exists() }
        val m = Regex("""<string name="grade_test_grade_n">([^<]*)</string>""").find(file.readText())
        return m!!.groupValues[1]
    }

    @Test
    fun gradeLabels() {
        assertEquals("Grade 3", GradeTestContent.label(3, "en", gradeFormat("values")))
        assertEquals("8級", GradeTestContent.label(3, "ja", gradeFormat("values-ja")))
        assertEquals("1級", GradeTestContent.label(10, "ja", gradeFormat("values-ja")))
        assertEquals("10级", GradeTestContent.label(1, "zh", gradeFormat("values-zh")))
        assertEquals("8급", GradeTestContent.label(3, "ko", gradeFormat("values-ko")))
        assertEquals("ग्रेड 3", GradeTestContent.label(3, "hi", gradeFormat("values-hi")))
        assertEquals(8, GradeTestContent.labelNumber(3, "zh-CN"))
        assertEquals(3, GradeTestContent.labelNumber(3, "de"))
        // every language has the placeholder
        File(listOf("src/main/res", "app/src/main/res").first { File(it).exists() }).listFiles()!!
            .filter { it.name.startsWith("values") && File(it, "strings.xml").exists() && File(it, "strings.xml").readText().contains("grade_test_grade_n") }
            .forEach { assertTrue(it.name, gradeFormat(it.name).contains("%d")) }
    }

    @Test
    fun roundQuestionsCarryThePartOnlyForGrades() {
        // a Level 3 question keeps its old JSON (no "part"); a grade question gets it, and the phone queue keeps it
        val old = RoundQuestion("3+4", "7", true, 1)
        val grade = RoundQuestion("47×6", "282", true, 1, "muldiv")
        fun round(q: RoundQuestion) = LevelRound("ID", "s1", "grade", "pass", "3", listOf(q), 1, 1, 9, "2026-12-09T10:00:00.000Z")
        @Suppress("UNCHECKED_CAST")
        fun first(r: LevelRound) = (r.body()["questions"] as List<Map<String, Any>>).first()
        assertEquals(setOf("que", "user_answer", "is_correct", "index"), first(round(old)).keys)
        assertEquals("muldiv", first(round(grade))["part"])
        val back = RoundQueue.decode(RoundQueue.encode(listOf(round(grade), round(old))))
        assertEquals("muldiv", back[0].questions!!.first().part)
        assertNull(back[1].questions!!.first().part)
        assertFalse(RoundQueue.encode(listOf(round(old))).contains("part"))
    }

    @Test
    fun gradeRoundQuestionsFromAnAttempt() {
        val parts = GradeTestContent.generate(4, 11)
        val answers = parts.map { p -> p.questions.mapIndexed { i, q -> if (i == 0) "" else "${q.answer}" } }
        val qs = GradeTestStore.roundQuestions(parts, answers)
        assertEquals(parts.sumOf { it.questions.size }, qs.size)
        assertEquals(parts.map { it.spec.kind.id }.toSet(), qs.mapNotNull { it.part }.toSet())
        // not answered in time = wrong, the rest right; indexes count through the whole test from 1
        assertEquals(parts.size, qs.count { !it.is_correct })
        assertEquals((1..qs.size).toList(), qs.map { it.index })
        val scores = GradeTestStore.scores(parts, answers)
        assertTrue(scores.all { it.right == it.total - 1 })
        assertTrue(GradeTestContent.isPass(scores))
    }

    @Test
    fun keypadTakesNoMoreDigitsThanTheAbacusRods() {
        // owner 2026-12-11: the keypad took a third digit while the abacus had two rods (beads 34, answer 345)
        for (g in 1..GradeTestContent.GRADES) for (seed in 1..20) for (p in GradeTestContent.generate(g, seed)) {
            val limit = GradeTestContent.maxTypedDigits(p)
            assertTrue("G$g ${p.spec.kind}: every answer fits", p.questions.all { abs(it.answer).toString().length <= limit })
            if (p.spec.kind == GTKind.VISUAL) assertEquals("G$g: as many digits as rods", GradeTestContent.abacusRods(p), limit)
        }
        assertEquals(2, GradeTestContent.maxTypedDigits(GradeTestContent.generate(3, 5)[0]))
    }

    @Test
    fun `share message names the child, or says I passed without a name`() {
        val withName = "%1${'$'}s passed %2${'$'}s in the Abacus Grade Test!"
        val noName = "I passed %1${'$'}s in the Abacus Grade Test!"
        assertEquals("Aarvi passed Grade 1 in the Abacus Grade Test!", GradeTestContent.shareText("Aarvi", "Grade 1", withName, noName))
        assertEquals("Aarvi passed Grade 1 in the Abacus Grade Test!", GradeTestContent.shareText("  Aarvi ", "Grade 1", withName, noName))
        assertEquals("I passed Grade 1 in the Abacus Grade Test!", GradeTestContent.shareText("", "Grade 1", withName, noName))
        assertEquals("I passed 10級 in the Abacus Grade Test!", GradeTestContent.shareText("   ", "10級", withName, noName))
    }
}
