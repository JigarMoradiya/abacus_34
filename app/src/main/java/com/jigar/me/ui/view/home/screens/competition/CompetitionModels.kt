package com.jigar.me.ui.view.home.screens.competition

import com.google.gson.annotations.SerializedName
import com.jigar.me.R
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/*
 * The Vedaavi Abacus Championship (2026-12-28): what the server sends (backend use-cases/v2/competition) and the plain rules
 * the screens need. Same as iOS Common/Competition/CompetitionModels.swift. Checked by CompetitionRulesTest.
 */

data class CPAgeGroup(
    @SerializedName("id") val id: String = "",
    @SerializedName("min") val min: Int = 0,
    @SerializedName("max") val max: Int = 0,
    @SerializedName("min_paper") val minPaper: String = "A",
)

/** The child's own entry. Score, rank and award come only once the results are out. */
data class CPEntry(
    @SerializedName("child_name") val childName: String = "",
    @SerializedName("age") val age: Int = 0,
    @SerializedName("age_group") val ageGroup: String = "",
    @SerializedName("paper") val paper: String = "A",
    @SerializedName("parts_done") val partsDone: Int = 0,
    @SerializedName("finished") val finished: Boolean = false,
    @SerializedName("right") val right: Int? = null,
    @SerializedName("total") val total: Int? = null,
    @SerializedName("time_ms") val timeMs: Int? = null,
    @SerializedName("rank") val rank: Int? = null,
    @SerializedName("award") val award: String? = null,
    /** The result name by share right (owner 2026-12-30), also for the podium ("Champion · Excellent"); null from an older server. */
    @SerializedName("grade") val grade: String? = null,
)

data class CPEvent(
    @SerializedName("id") val id: String = "",
    @SerializedName("name") val name: String = "",
    /** soon | register | contest | closed | results */
    @SerializedName("stage") val stage: String? = null,
    @SerializedName("is_trial") val isTrial: Boolean = false,
    /** How children answer in this event, chosen in the admin panel: keypad | abacus | both. */
    @SerializedName("answer_mode") val answerMode: String = "both",
    /** Sums as a column ("vertical") or one row at the top with a smaller abacus and keypad ("horizontal"). */
    @SerializedName("question_layout") val questionLayout: String = "vertical",
    @SerializedName("papers") val papers: List<String> = emptyList(),
    @SerializedName("registration_opens_at") val registrationOpensAt: String = "",
    @SerializedName("contest_starts_at") val contestStartsAt: String = "",
    @SerializedName("contest_ends_at") val contestEndsAt: String = "",
    @SerializedName("results_at") val resultsAt: String = "",
    @SerializedName("age_groups") val ageGroups: List<CPAgeGroup> = emptyList(),
    @SerializedName("my_entry") val myEntry: CPEntry? = null,
    /** Free or paid (owner 2027-01-01; missing from an older server = free). Paid: the fee's store product, and this login's way
     *  in: "member" (yearly / lifetime: no fee), "paid" (fee paid), "pay" (must pay). As iOS. */
    @SerializedName("entry_type") val entryType: String? = null,
    @SerializedName("entry_product") val entryProduct: String? = null,
    @SerializedName("entry_access") val entryAccess: String? = null,
) {
    val isPaid: Boolean get() = entryType == "paid"
    /** Joining needs the store payment first. */
    val needsPayment: Boolean get() = isPaid && (entryAccess ?: "pay") == "pay"
}

data class CPPaymentResult(@SerializedName("paid") val paid: Boolean = false)

data class CPEventList(
    @SerializedName("server_time") val serverTime: String = "",
    /** A test login (owner 2026-12-31): the event page shows "Preview paper". */
    @SerializedName("can_preview") val canPreview: Boolean = false,
    @SerializedName("events") val events: List<CPEvent> = emptyList(),
)

/** A whole paper for a test login to play as a preview (owner 2026-12-31): its parts, no answers. */
data class CPPaperPreview(
    @SerializedName("paper") val paper: String = "",
    @SerializedName("parts") val parts: List<CPPart> = emptyList(),
)

data class CPJoinResult(@SerializedName("event") val event: CPEvent = CPEvent())

/**
 * One question as the app gets it (never its answer). `type`: sum | times | divide | flash | listen | read | set. A missing number
 * is null in [numbers] ([hide] its row, [hideMinus] a minus row) and then [result] is given. [beads]: the row drawn as an abacus,
 * or the string "result" (kept raw: a number or a string).
 */
data class CPQuestion(
    @SerializedName("type") val type: String = "sum",
    @SerializedName("numbers") val numbers: List<Int?> = emptyList(),
    @SerializedName("hide") val hide: Int? = null,
    @SerializedName("hide_minus") val hideMinus: Boolean? = null,
    @SerializedName("result") val result: Int? = null,
    @SerializedName("beads") val beads: Any? = null,
    @SerializedName("ms") val ms: Int? = null,
    @SerializedName("flash_beads") val flashBeads: Boolean? = null,
    // how this question is answered (keypad / abacus / both) and shown (vertical / horizontal): the admin's choice per
    // question, else Auto (owner 2026-12-31). Null from an older server: the event's settings.
    @SerializedName("answer_mode") val answerMode: String? = null,
    @SerializedName("layout") val layout: String? = null,
) {
    /** The row drawn as an abacus (null = none, -1 = the result). */
    val beadsRow: Int?
        get() = when (val b = beads) {
            null -> null
            is Number -> b.toInt()
            "result" -> -1
            else -> null
        }

    val isMixed: Boolean get() = hide != null || beadsRow != null || flashBeads == true || type == "read" || type == "set"

    /** The small label above a different kind of question; null for a plain one. */
    val kindLabel: Int?
        get() = when {
            type == "read" -> R.string.competition_kind_read
            type == "set" -> R.string.competition_kind_set
            hide != null -> R.string.competition_kind_missing
            beadsRow != null -> R.string.competition_kind_beads
            flashBeads == true -> R.string.competition_kind_flash_beads
            else -> null
        }

    val values: List<Int> get() = numbers.map { it ?: 0 }
}

/** A started part: its questions and its clock (server times). */
data class CPPart(
    @SerializedName("part") val part: Int = 1,
    @SerializedName("parts_count") val partsCount: Int = 1,
    @SerializedName("started_at") val startedAt: String = "",
    @SerializedName("ends_at") val endsAt: String = "",
    @SerializedName("server_time") val serverTime: String = "",
    /** visual | mental | muldiv | flash | listen */
    @SerializedName("kind") val kind: String = "visual",
    /** shown | hidden | none | head */
    @SerializedName("mode") val mode: String = "none",
    @SerializedName("seconds") val seconds: Int = 180,
    @SerializedName("questions") val questions: List<CPQuestion> = emptyList(),
)

data class CPSubmitResult(
    @SerializedName("saved") val saved: Boolean = false,
    @SerializedName("finished") val finished: Boolean = false,
    @SerializedName("next_part") val nextPart: Int? = null,
)

data class CPResultEvent(
    @SerializedName("id") val id: String = "",
    @SerializedName("name") val name: String = "",
    @SerializedName("is_trial") val isTrial: Boolean = false,
    @SerializedName("contest_ends_at") val contestEndsAt: String = "",
)

data class CPPartScore(
    @SerializedName("right") val right: Int = 0,
    @SerializedName("time_ms") val timeMs: Int = 0,
    @SerializedName("late") val late: Boolean = false,
)

data class CPResult(
    @SerializedName("event") val event: CPResultEvent = CPResultEvent(),
    @SerializedName("child_name") val childName: String = "",
    @SerializedName("paper") val paper: String = "A",
    @SerializedName("age_group") val ageGroup: String = "",
    @SerializedName("right") val right: Int = 0,
    @SerializedName("total") val total: Int = 0,
    @SerializedName("time_ms") val timeMs: Int = 0,
    @SerializedName("rank") val rank: Int? = null,
    @SerializedName("award") val award: String? = null,
    /** The result name by share right (owner 2026-12-30), also for the podium ("Champion · Excellent"); null from an older server. */
    @SerializedName("grade") val grade: String? = null,
    @SerializedName("group_size") val groupSize: Int = 0,
    @SerializedName("parts") val parts: List<CPPartScore?> = emptyList(),
    /** The answer review (owner 2026-12-29): every part of the paper; empty from an older server. */
    @SerializedName("review") val review: List<CPReviewPart> = emptyList(),
)

/** My championships (owner 2026-12-29): the child's past championships with a result, newest first. */
data class CPMineList(@SerializedName("events") val events: List<CPPastEvent> = emptyList())

data class CPPastEvent(
    @SerializedName("id") val id: String = "",
    @SerializedName("name") val name: String = "",
    @SerializedName("is_trial") val isTrial: Boolean = false,
    @SerializedName("contest_ends_at") val contestEndsAt: String = "",
    @SerializedName("results_at") val resultsAt: String = "",
    @SerializedName("child_name") val childName: String = "",
    @SerializedName("paper") val paper: String = "A",
    @SerializedName("age_group") val ageGroup: String = "",
    @SerializedName("right") val right: Int = 0,
    @SerializedName("total") val total: Int = 0,
    @SerializedName("time_ms") val timeMs: Int = 0,
    @SerializedName("rank") val rank: Int? = null,
    @SerializedName("award") val award: String? = null,
    /** The result name by share right (owner 2026-12-30), also for the podium ("Champion · Excellent"); null from an older server. */
    @SerializedName("grade") val grade: String? = null,
)

/** One part in the answer review: its kind, sent / late, its score and every question with both answers. */
data class CPReviewPart(
    @SerializedName("kind") val kind: String = "visual",
    @SerializedName("mode") val mode: String = "none",
    @SerializedName("started") val started: Boolean = false,
    @SerializedName("sent") val sent: Boolean = false,
    @SerializedName("late") val late: Boolean = false,
    @SerializedName("right") val right: Int = 0,
    @SerializedName("time_ms") val timeMs: Int? = null,
    @SerializedName("questions") val questions: List<CPReviewQuestion> = emptyList(),
)

/** A question in the review: the question as the player got it, the right answer, the child's answer ([given], null = none). */
data class CPReviewQuestion(
    @SerializedName("type") val type: String = "sum",
    @SerializedName("numbers") val numbers: List<Int?> = emptyList(),
    @SerializedName("hide") val hide: Int? = null,
    @SerializedName("hide_minus") val hideMinus: Boolean? = null,
    @SerializedName("result") val result: Int? = null,
    @SerializedName("beads") val beads: Any? = null,
    @SerializedName("ms") val ms: Int? = null,
    @SerializedName("flash_beads") val flashBeads: Boolean? = null,
    @SerializedName("answer") val answer: Int = 0,
    @SerializedName("given") val given: String? = null,
    @SerializedName("right") val right: Boolean = false,
) {
    val question: CPQuestion get() = CPQuestion(type, numbers, hide, hideMinus, result, beads, ms, flashBeads)
}

/** The championship rules (the same as the server's rules.js and the iOS CompetitionRules). */
object CompetitionRules {
    /** The answer showing now: the beads' number when the answer is on the abacus, else the typed one; null = nothing. Kept by ✓
     *  and ALSO when the clock runs out before ✓ (owner 2026-12-30: a typed answer counts). */
    fun shownAnswer(onAbacus: Boolean, abacusValue: String, typed: String): String? =
        if (onAbacus) (abacusValue.toIntOrNull() ?: 0).takeIf { it > 0 }?.toString() else typed.takeIf { it.isNotEmpty() }

    val PAPERS = listOf("A", "B", "C", "D", "E")
    val AGES = (4..14).toList()

    /** The category name the apps show for a paper ("Starter" … "Master"); A–E is only used in the admin panel. */
    fun categoryName(paper: String): Int = when (paper) {
        "A" -> R.string.competition_cat_starter
        "B" -> R.string.competition_cat_explorer
        "C" -> R.string.competition_cat_achiever
        "D" -> R.string.competition_cat_expert
        else -> R.string.competition_cat_master
    }

    fun categoryInfo(paper: String): Int = when (paper) {
        "A" -> R.string.competition_cat_starter_info
        "B" -> R.string.competition_cat_explorer_info
        "C" -> R.string.competition_cat_achiever_info
        "D" -> R.string.competition_cat_expert_info
        else -> R.string.competition_cat_master_info
    }

    fun award(award: String?): Int = when (award) {
        "champion" -> R.string.competition_award_champion
        "runner_up_1" -> R.string.competition_award_runner_up_1
        "runner_up_2" -> R.string.competition_award_runner_up_2
        "perfect" -> R.string.competition_award_perfect
        "superstar" -> R.string.competition_award_superstar
        "outstanding" -> R.string.competition_award_outstanding
        "excellent" -> R.string.competition_award_excellent
        "very_good" -> R.string.competition_award_very_good
        "good_effort" -> R.string.competition_award_good_effort
        // results published before 2026-12-30
        "merit" -> R.string.competition_award_merit
        else -> R.string.competition_award_participation
    }

    /** Champion or a runner-up (top 3 with 75%+ right); the others' award is their result name. */
    fun isPodium(award: String?): Boolean = award == "champion" || award == "runner_up_1" || award == "runner_up_2"

    fun ageGroup(age: Int, groups: List<CPAgeGroup>): CPAgeGroup? = groups.firstOrNull { age in it.min..it.max }

    fun lowestPaper(age: Int, groups: List<CPAgeGroup>): String? = ageGroup(age, groups)?.minPaper

    fun allowed(age: Int, paper: String, groups: List<CPAgeGroup>, eventPapers: List<String>): Boolean {
        val lowest = lowestPaper(age, groups) ?: return false
        if (paper !in eventPapers) return false
        return PAPERS.indexOf(paper) >= PAPERS.indexOf(lowest)
    }

    /**
     * How the child answers a question: the question's own mode (owner 2026-12-31, chosen in the admin panel, else Auto);
     * without one, the event's mode, but a Mental part is keypad only (owner 2026-12-29).
     */
    fun answerMode(eventMode: String, partKind: String?, questionMode: String? = null): String = when {
        questionMode in listOf("keypad", "abacus", "both") -> questionMode!!
        partKind == "mental" -> "keypad"
        else -> eventMode
    }

    /** The sum in one row on top: the question's own layout (owner 2026-12-31), else the event's. */
    fun horizontal(eventLayout: String, questionLayout: String?): Boolean =
        (if (questionLayout == "vertical" || questionLayout == "horizontal") questionLayout else eventLayout) == "horizontal"

    fun partsCount(paper: String): Int = when (paper) { "A" -> 3; "E" -> 5; else -> 4 }

    /** "9–10" for a group id "9-10". */
    fun ageGroupNumbers(id: String): String = id.replace("-", "–")

    /** Seconds left on a part's clock, read on the server's clock (the phone's own clock may be off). */
    fun secondsLeft(endsAtMs: Long, serverTimeMs: Long, receivedAtMs: Long, nowMs: Long): Int {
        val serverNow = serverTimeMs + (nowMs - receivedAtMs)
        return maxOf(0, kotlin.math.ceil((endsAtMs - serverNow) / 1000.0).toInt())
    }

    /** The rods the part's abacus needs: the most digits of any number or result in it (2 to 7). */
    fun columns(questions: List<CPQuestion>): Int {
        val digits = questions.flatMap { q -> q.numbers.filterNotNull() + listOfNotNull(q.result) }.map { kotlin.math.abs(it).toString().length }
        return (digits.maxOrNull() ?: 2).coerceIn(2, 7)
    }

    /** The most digits a typed answer may have in this part. */
    fun maxTyped(questions: List<CPQuestion>): Int {
        val biggest = questions.flatMap { q -> q.numbers.filterNotNull() + listOfNotNull(q.result) }.maxOfOrNull { kotlin.math.abs(it).toString().length } ?: 4
        return (biggest + 2).coerceIn(4, 9)
    }

    /** Milliseconds of an ISO time from the server ("2027-01-20T10:00:00.000Z" or without milliseconds); 0 if unreadable. */
    fun isoMs(text: String): Long {
        for (pattern in listOf("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", "yyyy-MM-dd'T'HH:mm:ss'Z'")) {
            val f = SimpleDateFormat(pattern, Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
            runCatching { f.parse(text) }.getOrNull()?.let { return it.time }
        }
        return 0L
    }
}
