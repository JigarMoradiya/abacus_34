package com.jigar.me.ui.view.home.screens.grade_test

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.jigar.me.ui.view.home.screens.worksheets.WSDigitType
import com.jigar.me.ui.view.home.screens.worksheets.WorksheetGen
import com.jigar.me.ui.view.home.screens.worksheets.WorksheetRng
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

/*
 * Abacus Grade Test: the plain rules (no screens, no Android), checked by GradeTestContentTest. Same rules as the iPhone's
 * GradeTestContent.swift (spec grade_test/SPEC.md, owner-approved 2026-12-09):
 * - the 10 grades: parts (kind, digits, rows, abacus mode), world colours, icon
 * - questions are made on the phone by the Worksheet question maker (WorksheetGen: chipSum, mixedSum, multiplyFacts,
 *   divideFacts), which is only CALLED here, never changed; every question is checked once more and made again if a check fails
 * - pass = at least 8 of 10 right in EVERY part; stars 3 / 2 / 1 (all right / at least 90% / passed)
 * - the grade label (ja / zh / ko count down: Grade 1 = 10級), the order of grades, "Learn it" links
 * - what the phone keeps (best pass per grade, highest grade passed) and the passes brought back after login
 */

/** What a part asks. The ids are sent to the server with each question (`part`). */
enum class GTKind(val id: String) { VISUAL("visual"), MENTAL("mental"), MULDIV("muldiv"), FLASH("flash"), LISTEN("listen") }

/** The abacus in a part: on screen with its number shown / hidden, none, or in the head (mental, flash, listen). */
enum class GTAbacus { SHOWN, HIDDEN, NONE, HEAD }

/** The little picture of a grade's world. */
enum class GTIcon { SUN, FLOWER, TREE, SHIP, CACTUS, SNOW, FLAME, CLOUD, PLANET, CROWN }

/** [count] facts a-digit × b-digit ([divide]: a-digit ÷ b-digit). */
data class GTFactBlock(val divide: Boolean, val a: Int, val b: Int, val count: Int)

data class GTPartSpec(
    val kind: GTKind,
    val abacus: GTAbacus,
    /** Digits of every number of a sum (visual, mental, flash, listen). */
    val digits: Int = 1,
    /** Numbers in one sum (rows of the column, or numbers flashed / spoken). */
    val rows: Int = 0,
    /** Formula chips for chipSum: empty = direct moves only; null = any moves (mixedSum). */
    val chips: Set<String>? = null,
    /** Only plus rows (Grade 1). */
    val addOnly: Boolean = false,
    /** × and ÷ blocks, in order (muldiv). */
    val facts: List<GTFactBlock> = emptyList(),
    /** How long each flashed number stays on screen. */
    val flashMs: Int = 0,
) {
    val count: Int get() = GradeTestContent.QUESTIONS_PER_PART
    val seconds: Int get() = GradeTestContent.SECONDS_PER_PART
}

data class GTGrade(
    val n: Int,
    val color: Long,
    /** The darker shade of [color] (ribbon and seal back pieces on the certificate). */
    val colorDark: Long,
    val skyTop: Long,
    val skyBottom: Long,
    val farHill: Long,
    val nearHill: Long,
    val icon: GTIcon,
    val parts: List<GTPartSpec>,
) {
    val minutes: Int get() = parts.size * GradeTestContent.SECONDS_PER_PART / 60
}

/** One question: a sum ([numbers] signed, op '+'), or a fact ([numbers] = a, b; op '×' / '÷'). */
data class GTQuestion(val kind: GTKind, val numbers: List<Int>, val op: Char, val answer: Int) {
    val isFact: Boolean get() = op == '×' || op == '÷'

    /** As the server keeps it: "4+3-2+1", "47×6", "84÷7" (a minus is sent as "-", like Level 3). */
    val serverText: String
        get() = if (isFact) "${numbers[0]}$op${numbers[1]}"
        else numbers.mapIndexed { i, v -> if (i == 0) "$v" else if (v < 0) "-${-v}" else "+$v" }.joinToString("")
}

data class GTPart(val spec: GTPartSpec, val questions: List<GTQuestion>)

/** Right answers of a part. */
data class GTScore(val right: Int, val total: Int)

enum class GTStatus { PASSED, NEXT, LOCKED }

/** Where "Learn it" goes: a Level 2 lesson range, or the Level 4 times tables. */
sealed class GTLearn {
    data class Level2(val firstLesson: Int, val lastLesson: Int) : GTLearn()
    object TimesTables : GTLearn()
}

object GradeTestContent {
    const val QUESTIONS_PER_PART = 10
    const val SECONDS_PER_PART = 180
    const val GRADES = 10
    /** The last grade free forever (also after the free week). */
    const val LAST_FREE_GRADE = 2

    private fun visual(digits: Int, rows: Int, abacus: GTAbacus, chips: Set<String>? = null, addOnly: Boolean = false) =
        GTPartSpec(GTKind.VISUAL, abacus, digits, rows, chips, addOnly)

    private fun mental(digits: Int, rows: Int) = GTPartSpec(GTKind.MENTAL, GTAbacus.HEAD, digits, rows)
    private fun flash(digits: Int, rows: Int, ms: Int) = GTPartSpec(GTKind.FLASH, GTAbacus.HEAD, digits, rows, flashMs = ms)
    private fun listen(digits: Int, rows: Int) = GTPartSpec(GTKind.LISTEN, GTAbacus.HEAD, digits, rows)
    private fun muldiv(vararg blocks: GTFactBlock) = GTPartSpec(GTKind.MULDIV, GTAbacus.NONE, facts = blocks.toList())
    private fun mul(a: Int, b: Int, count: Int) = GTFactBlock(false, a, b, count)
    private fun div(a: Int, b: Int, count: Int) = GTFactBlock(true, a, b, count)

    private val smallFriends = WorksheetGen.chipKeys.sf.toSet()
    private val bigFriendsAndFamily = (WorksheetGen.chipKeys.bf + WorksheetGen.chipKeys.fa).toSet()

    /** The 10 grades (spec table). Colours: the mockup's world palette (home.html `G`). */
    val grades: List<GTGrade> = listOf(
        GTGrade(1, 0xFFF57C00, 0xFFC25E00, 0xFFCFEFFF, 0xFFFFF6D6, 0xFFA8DE8A, 0xFF6CC24A, GTIcon.SUN,
            listOf(visual(1, 3, GTAbacus.SHOWN, chips = emptySet(), addOnly = true))),
        GTGrade(2, 0xFFF5538A, 0xFFBE3D6A, 0xFFFFE3EE, 0xFFFFF7FA, 0xFFB9E59A, 0xFF7ACB62, GTIcon.FLOWER,
            listOf(visual(1, 5, GTAbacus.SHOWN, chips = emptySet()))),
        GTGrade(3, 0xFF2FA86B, 0xFF1E7D4D, 0xFFD3F4E1, 0xFFF1FFF6, 0xFF5CC48A, 0xFF2E9E62, GTIcon.TREE,
            listOf(visual(1, 5, GTAbacus.SHOWN, chips = smallFriends))),
        GTGrade(4, 0xFF0097A7, 0xFF00707C, 0xFFC9ECFF, 0xFFEAF8FF, 0xFF6EC6F0, 0xFF2F9BD8, GTIcon.SHIP,
            listOf(visual(1, 7, GTAbacus.HIDDEN, chips = bigFriendsAndFamily), mental(1, 3))),
        GTGrade(5, 0xFFE08000, 0xFFA85F00, 0xFFFFE9C4, 0xFFFFF7E6, 0xFFF6CF85, 0xFFE9AE52, GTIcon.CACTUS,
            listOf(visual(2, 5, GTAbacus.HIDDEN), mental(1, 5))),
        GTGrade(6, 0xFF42A5F5, 0xFF2F7CB8, 0xFFDDEFFF, 0xFFF7FBFF, 0xFFFFFFFF, 0xFFCFE6FA, GTIcon.SNOW,
            listOf(visual(2, 7, GTAbacus.HIDDEN), mental(2, 3), muldiv(mul(2, 1, 10)))),
        GTGrade(7, 0xFFFF5C5C, 0xFFC04444, 0xFFFFD9CC, 0xFFFFF0EA, 0xFFD98A70, 0xFFA85A45, GTIcon.FLAME,
            listOf(visual(3, 5, GTAbacus.NONE), mental(2, 5), muldiv(mul(3, 1, 5), div(2, 1, 5)), flash(1, 5, 900))),
        GTGrade(8, 0xFF7E5CF0, 0xFF5E45B4, 0xFFE6DDFF, 0xFFF8F4FF, 0xFFFFFFFF, 0xFFD8CCFF, GTIcon.CLOUD,
            listOf(visual(3, 7, GTAbacus.NONE), mental(2, 7), muldiv(mul(3, 2, 5), div(3, 1, 5)), flash(2, 5, 800))),
        GTGrade(9, 0xFF303F9F, 0xFF242F77, 0xFFD3D9FF, 0xFFF2F4FF, 0xFFAEB8F2, 0xFF8794E2, GTIcon.PLANET,
            listOf(visual(4, 7, GTAbacus.NONE), mental(3, 5), muldiv(mul(4, 2, 5), div(4, 2, 5)), flash(2, 7, 700), listen(2, 5))),
        GTGrade(10, 0xFFE0A800, 0xFFA87C00, 0xFFFFF1C4, 0xFFFFFBEA, 0xFFFFD966, 0xFFF2B92C, GTIcon.CROWN,
            listOf(visual(5, 10, GTAbacus.NONE), mental(3, 7), muldiv(mul(5, 2, 5), div(5, 2, 5)), flash(2, 10, 600), listen(2, 7))),
    )

    fun grade(n: Int): GTGrade = grades[(n - 1).coerceIn(0, grades.lastIndex)]

    fun isFree(grade: Int): Boolean = grade <= LAST_FREE_GRADE

    // ─── Questions ───

    /** A new random seed for a try (every try has new questions). */
    fun newSeed(): Int = (System.nanoTime() xor (Math.random() * Int.MAX_VALUE).toLong()).toInt()

    /** The questions of every part of [grade] for [seed] (same seed = same questions). */
    fun generate(grade: Int, seed: Int): List<GTPart> =
        grade(grade).parts.mapIndexed { i, spec -> GTPart(spec, questions(spec, WorksheetRng(partSeed(seed, i)))) }

    /** A practice round of part [partIndex] of [grade]: the same rules as the test part, new questions. */
    fun practice(grade: Int, partIndex: Int, seed: Int): GTPart {
        val spec = grade(grade).parts[partIndex.coerceIn(0, grade(grade).parts.lastIndex)]
        return GTPart(spec, questions(spec, WorksheetRng(partSeed(seed, 100 + partIndex))))
    }

    private fun partSeed(seed: Int, part: Int): Int = seed * 31 + part * 7919

    /** [spec.count] checked questions for one part; a question that fails a check (or repeats one) is made again. */
    fun questions(spec: GTPartSpec, rng: WorksheetRng): List<GTQuestion> {
        val out = mutableListOf<GTQuestion>()
        if (spec.kind == GTKind.MULDIV) {
            for (block in spec.facts) {
                val type = WSDigitType(if (block.divide) "${block.a}/${block.b}" else "${block.a}x${block.b}", block.a, block.b)
                var made = 0
                var tries = 0
                while (made < block.count) {
                    tries++
                    val f = (if (block.divide) WorksheetGen.divideFacts(rng, 1, type) else WorksheetGen.multiplyFacts(rng, 1, type))
                        .firstOrNull() ?: continue
                    val q = GTQuestion(GTKind.MULDIV, listOf(f.a, f.b), if (block.divide) '÷' else '×', f.answer)
                    if (!isValidFact(q, block)) continue
                    if (tries < 400 && out.any { it.numbers == q.numbers && it.op == q.op }) continue
                    out += q; made++
                }
            }
            return out
        }
        val usage = mutableMapOf<String, Int>()
        var tries = 0
        while (out.size < spec.count) {
            tries++
            val s = if (spec.chips != null) WorksheetGen.chipSum(rng, spec.rows, spec.digits, spec.chips, usage)
            else WorksheetGen.mixedSum(rng, spec.rows, spec.digits, allowMinus = true)
            val q = GTQuestion(spec.kind, s.rows, '+', s.answer)
            if (!isValidSum(q, spec)) continue
            if (tries < 20000 && out.any { it.numbers == q.numbers }) continue
            // one answer at most 3 times a part (owner check 2026-12-10: Grade 1 sums cluster at 9, so a child could guess it;
            // Grade 1 can only make 3, 4, 7, 8, 9)
            if (tries < 20000 && out.count { it.answer == q.answer } >= 3) continue
            out += q
        }
        return out
    }

    private fun digitCount(n: Int): Int = abs(n).toString().length

    /** Right digit count on every number, the first number positive, no running total below 0, the answer right. */
    fun isValidSum(q: GTQuestion, spec: GTPartSpec): Boolean {
        if (q.numbers.size != spec.rows || q.numbers.isEmpty()) return false
        if (q.numbers.first() <= 0) return false
        if (q.numbers.any { it == 0 || digitCount(it) != spec.digits }) return false
        if (spec.addOnly && q.numbers.any { it < 0 }) return false
        var total = 0
        for (v in q.numbers) { total += v; if (total < 0) return false }
        return total == q.answer
    }

    /** Right digit counts, no × 1 / ÷ 1, division exact (no remainder, whole answer at least 2), the answer right. */
    fun isValidFact(q: GTQuestion, block: GTFactBlock): Boolean {
        if (q.numbers.size != 2) return false
        val (a, b) = q.numbers
        if (a <= 0 || b <= 1) return false
        if (digitCount(a) != block.a || digitCount(b) != block.b) return false
        return if (block.divide) a % b == 0 && a / b == q.answer && q.answer >= 2 else a.toLong() * b == q.answer.toLong()
    }

    /** The highest running total of a part's sums, for the abacus rods it needs. */
    fun largestTotal(part: GTPart): Int = part.questions.maxOfOrNull { q ->
        var t = 0; var m = 0
        q.numbers.forEach { t += it; m = maxOf(m, t) }
        m
    } ?: 0

    /** Rods of the on-screen abacus for a visual part: the digits of its largest number or total, at least 2. */
    fun abacusRods(part: GTPart): Int =
        maxOf(2, part.spec.digits, largestTotal(part).toString().length).coerceAtMost(13)

    /**
     * The most digits the keypad takes in [part] (owner 2026-12-11: it took a third digit on a two-rod abacus, beads 34 and
     * answer 345): as many as the abacus has rods in an abacus sums part, else the longest answer of the part.
     */
    fun maxTypedDigits(part: GTPart): Int =
        if (part.spec.kind == GTKind.VISUAL) abacusRods(part)
        else part.questions.maxOf { kotlin.math.abs(it.answer).toString().length }

    // ─── Score ───

    /** Passed = at least 80% (8 of 10) right in EVERY part. */
    fun isPass(scores: List<GTScore>): Boolean =
        scores.isNotEmpty() && scores.all { it.total > 0 && it.right * 5 >= it.total * 4 }

    /** A part's own pass (the result's green / red row). */
    fun partPassed(score: GTScore): Boolean = isPass(listOf(score))

    /** Stars of a pass, by the right answers over all parts: all = 3, at least 90% = 2, else 1; 0 when not passed. */
    fun stars(right: Int, total: Int, passed: Boolean): Int = when {
        !passed || total <= 0 -> 0
        right >= total -> 3
        right * 10 >= total * 9 -> 2
        else -> 1
    }

    // ─── Labels and order ───

    private val countDown = setOf("ja", "zh", "ko")

    /** The number the "Grade %d" text shows: ja / zh / ko count down (Grade 1 = 10級, Grade 10 = 1級), every other language up. */
    fun labelNumber(grade: Int, languageCode: String): Int =
        if (languageCode.lowercase(Locale.ROOT).substringBefore('-').substringBefore('_') in countDown) GRADES + 1 - grade else grade

    /** The grade label from the app's format string (`grade_test_grade_n`: "Grade %d", ja "%d級"). */
    fun label(grade: Int, languageCode: String, format: String): String = String.format(Locale.US, format, labelNumber(grade, languageCode))

    /** The message sent with the certificate picture: [withName] ("%1${'$'}s passed %2${'$'}s …") or, with no name, [noName] ("I passed %1${'$'}s …"). */
    fun shareText(name: String, gradeLabel: String, withName: String, noName: String): String =
        if (name.isBlank()) String.format(Locale.US, noName, gradeLabel) else String.format(Locale.US, withName, name.trim(), gradeLabel)

    fun status(grade: Int, highestPassed: Int): GTStatus = when {
        grade <= highestPassed -> GTStatus.PASSED
        grade == highestPassed + 1 -> GTStatus.NEXT
        else -> GTStatus.LOCKED
    }

    /**
     * Listen part: the longest wait for the voice to say a number of [length] characters (normally it reports when it is
     * done). [rate] = the voice speed from Settings (1 = normal): a slower voice gets a longer wait, so the next number never
     * cuts the current one off. At most 30 s.
     */
    fun speechWaitMs(length: Int, rate: Float): Long =
        ((1500L + length * 120L) / rate.coerceIn(0.1f, 1f)).toLong().coerceAtMost(30_000L)

    /** The grade the map opens on: the next one, or the last grade once every grade is passed. */
    fun openingGrade(highestPassed: Int): Int = (highestPassed + 1).coerceIn(1, GRADES)

    /** "Learn it" only where a module truly teaches the skill (spec): Grades 1-4 abacus sums -> Level 2 lessons, × -> Level 4. */
    fun learnLink(grade: Int, kind: GTKind): GTLearn? = when {
        kind == GTKind.MULDIV -> GTLearn.TimesTables
        kind != GTKind.VISUAL -> null
        grade == 1 -> GTLearn.Level2(1, 2)
        grade == 2 -> GTLearn.Level2(3, 4)
        grade == 3 -> GTLearn.Level2(6, 7)
        grade == 4 -> GTLearn.Level2(8, 10)
        else -> null
    }
}

// ─── What the phone keeps ───

/** The best pass of a grade the child actually took (its certificate). [playedAt] = epoch ms of that pass. */
data class GTRecord(val grade: Int, val right: Int, val total: Int, val stars: Int, val playedAt: Long)

/**
 * The grade test on this phone: the highest grade passed (passing a higher grade passes every grade below it) and the best
 * pass of every grade actually taken (stars and certificates only for those).
 */
data class GTProgress(val highestPassed: Int = 0, val records: Map<Int, GTRecord> = emptyMap()) {
    fun passed(grade: Int): Boolean = grade <= highestPassed
    /** The certificates: grades actually passed, lowest first. */
    val certificates: List<GTRecord> get() = records.values.sortedBy { it.grade }

    companion object {
        /** The better of two passes: the higher share right, then the earlier one. */
        fun better(a: GTRecord?, b: GTRecord): GTRecord {
            if (a == null) return b
            val left = a.right.toLong() * b.total
            val right = b.right.toLong() * a.total
            return when {
                right > left -> b
                right < left -> a
                else -> if (b.playedAt < a.playedAt) b else a
            }
        }

        /** After a finished real test: a pass raises the highest grade and keeps the best pass; a fail changes nothing. */
        fun afterAttempt(p: GTProgress, grade: Int, right: Int, total: Int, passed: Boolean, at: Long): GTProgress {
            if (!passed) return p
            val rec = GTRecord(grade, right, total, GradeTestContent.stars(right, total, true), at)
            return GTProgress(maxOf(p.highestPassed, grade), p.records + (grade to better(p.records[grade], rec)))
        }

        /**
         * The passes saved on the server (GET student/progress `grades`, the best pass per grade), merged into the phone's: the
         * better pass is kept, the highest grade only goes up. Entries that are not a real pass are skipped.
         */
        fun mergeRestored(p: GTProgress, restored: List<GTRecord>): GTProgress {
            var out = p
            for (r in restored) {
                if (r.grade !in 1..GradeTestContent.GRADES || r.total <= 0 || r.right !in 0..r.total) continue
                val rec = r.copy(stars = GradeTestContent.stars(r.right, r.total, true).coerceAtLeast(1))
                out = GTProgress(maxOf(out.highestPassed, r.grade), out.records + (r.grade to better(out.records[r.grade], rec)))
            }
            return out
        }

        /**
         * This child's passes still waiting in the round queue (made offline). A log out clears the passes on the phone but
         * keeps the queue, and the restore at the next login runs before the queue is sent, so they are merged from here too.
         */
        fun queuedPasses(rounds: List<com.jigar.me.utils.progress.LevelRound>, student: String): List<GTRecord> = rounds.mapNotNull { r ->
            if (r.student != student || r.type != "grade" || !r.label.equals("pass", ignoreCase = true)) return@mapNotNull null
            val grade = r.level?.trim()?.toIntOrNull()?.takeIf { it in 1..GradeTestContent.GRADES } ?: return@mapNotNull null
            GTRecord(grade, r.no_of_right_answers, r.no_of_questions, 0, serverTime(r.played_at))
        }

        /** The server's `grades` list: [{ level, right, total, played_at "YYYY-MM-DD HH:MM:SS" (UTC) }]. Unreadable items are skipped. */
        fun parseRestored(element: JsonElement?): List<GTRecord> {
            val array = element?.takeIf { it.isJsonArray }?.asJsonArray ?: return emptyList()
            return array.mapNotNull { item ->
                val o = item.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
                val level = o.num("level") ?: return@mapNotNull null
                val right = o.num("right") ?: return@mapNotNull null
                val total = o.num("total") ?: return@mapNotNull null
                val at = o.get("played_at")?.takeIf { it.isJsonPrimitive }?.asString?.let { serverTime(it) } ?: 0L
                GTRecord(level, right, total, 0, at)
            }
        }

        /** "2026-12-09 10:00:00" (UTC), or the ISO form; 0 when unreadable. */
        fun serverTime(text: String): Long {
            val patterns = listOf("yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", "yyyy-MM-dd'T'HH:mm:ss'Z'", "yyyy-MM-dd")
            for (p in patterns) {
                val t = runCatching {
                    SimpleDateFormat(p, Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC"); isLenient = false }.parse(text.trim())?.time
                }.getOrNull()
                if (t != null) return t
            }
            return 0L
        }

        private fun JsonObject.num(key: String): Int? = get(key)?.takeIf { it.isJsonPrimitive }?.let {
            runCatching { it.asInt }.getOrNull() ?: it.asString.trim().toIntOrNull()
        }

        /** Written by hand (Gson trees), so a release build's shrinking renames nothing. */
        fun encode(p: GTProgress): String {
            val o = JsonObject()
            o.addProperty("highest", p.highestPassed)
            val list = JsonArray()
            p.certificates.forEach { r ->
                list.add(JsonObject().apply {
                    addProperty("grade", r.grade); addProperty("right", r.right); addProperty("total", r.total)
                    addProperty("stars", r.stars); addProperty("at", r.playedAt)
                })
            }
            o.add("records", list)
            return o.toString()
        }

        fun decode(text: String): GTProgress = try {
            val o = JsonParser.parseString(text.ifBlank { "{}" }).asJsonObject
            val records = o.get("records")?.takeIf { it.isJsonArray }?.asJsonArray?.mapNotNull { e ->
                val r = e.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
                GTRecord(
                    r.num("grade") ?: return@mapNotNull null, r.num("right") ?: 0, r.num("total") ?: 0, r.num("stars") ?: 1,
                    r.get("at")?.takeIf { it.isJsonPrimitive }?.asLong ?: 0L,
                )
            }.orEmpty().filter { it.grade in 1..GradeTestContent.GRADES }
            GTProgress((o.num("highest") ?: 0).coerceIn(0, GradeTestContent.GRADES), records.associateBy { it.grade })
        } catch (e: Exception) {
            GTProgress()
        }
    }
}

/** The child's first name for the certificate: trimmed, at most 20 characters; blank = no name. */
object GTName {
    const val MAX = 20
    fun clean(text: String): String = text.replace(Regex("\\s+"), " ").trim().take(MAX).trim()

    /** App languages not written in A-Z letters: the name popup opens with the phone's own keyboard there, because a child's
     *  name is usually written in that script. Everywhere else the app's small keyboard comes first (globe key = the phone's). */
    fun startsOnPhoneKeyboard(languageTag: String): Boolean = languageTag in setOf("ru", "ja", "th", "ar", "zh", "ko", "hi")

    /** One key typed at the end of the child's name: a capital at the start of each word (also after - and '), the rest small;
     *  no space or symbol first or twice in a row; [MAX] characters at most; delete takes the last one. Same rules as iOS. */
    fun type(text: String, key: GTNameKey): String {
        val last = text.lastOrNull()
        val wordStart = last == null || last == ' ' || last == '-' || last == '\''
        return when (key) {
            GTNameKey.Delete -> text.dropLast(1)
            GTNameKey.Globe -> text
            is GTNameKey.Letter -> if (text.length >= MAX) text else text + (if (wordStart) key.c.uppercaseChar() else key.c.lowercaseChar())
            GTNameKey.Space, GTNameKey.Hyphen, GTNameKey.Apostrophe ->
                if (text.length >= MAX || wordStart) text
                else text + when (key) { GTNameKey.Space -> ' '; GTNameKey.Hyphen -> '-'; else -> '\'' }
        }
    }
}

/** A key of the app's own small name keyboard (the Grade Test child's-name popup; owner 2026-12-11: the phone's keyboard took
 *  over 60% of a landscape screen). [Globe] hands over to the phone's keyboard and types nothing. */
sealed class GTNameKey {
    data class Letter(val c: Char) : GTNameKey()
    object Space : GTNameKey()
    object Hyphen : GTNameKey()
    object Apostrophe : GTNameKey()
    object Delete : GTNameKey()
    object Globe : GTNameKey()
}
