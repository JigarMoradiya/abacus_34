package com.jigar.me.ui.view.home.screens.grade_test

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.google.gson.JsonElement
import com.jigar.me.R
import com.jigar.me.data.pref.PreferencesHelper
import com.jigar.me.utils.LanguageManager
import com.jigar.me.utils.progress.ProgressSyncManager
import com.jigar.me.utils.progress.RoundQuestion

/**
 * What the Grade Test keeps on this phone (spec section 3): the passes ([GTProgress], JSON in the preferences) and the child's
 * first name for the certificate (`grade_child_name`, never sent to the server). Both are the child's data: a log out clears
 * them with the rest; the passes come back at the next login (GET student/progress `grades`), the name is asked again.
 */
object GradeTestStore {
    const val KEY_PROGRESS = "grade_test_progress"
    const val KEY_NAME = "grade_child_name"

    fun load(prefs: PreferencesHelper): GTProgress = GTProgress.decode(prefs.getCustomParam(KEY_PROGRESS, ""))

    private fun save(prefs: PreferencesHelper, p: GTProgress) = prefs.setCustomParam(KEY_PROGRESS, GTProgress.encode(p))

    fun childName(prefs: PreferencesHelper): String = GTName.clean(prefs.getCustomParam(KEY_NAME, ""))

    fun setChildName(prefs: PreferencesHelper, name: String) = prefs.setCustomParam(KEY_NAME, GTName.clean(name))

    /** The passes the server kept (`data.grades`), merged into the phone's: the better pass is kept. Nothing readable = no change. */
    fun mergeRestored(prefs: PreferencesHelper, grades: JsonElement) {
        val restored = GTProgress.parseRestored(grades)
        if (restored.isEmpty()) return
        save(prefs, GTProgress.mergeRestored(load(prefs), restored))
    }

    /** This child's passes still waiting to be sent (made offline before a log out), merged like the server's. */
    fun mergeQueued(prefs: PreferencesHelper, student: String) {
        val rounds = com.jigar.me.utils.progress.RoundQueue.decode(prefs.getCustomParam(com.jigar.me.utils.progress.RoundQueue.KEY, ""))
        val queued = GTProgress.queuedPasses(rounds, student)
        if (queued.isEmpty()) return
        save(prefs, GTProgress.mergeRestored(load(prefs), queued))
    }

    /**
     * A finished real test (pass or fail; never practice, never a quit try): kept on the phone (a pass) and queued for the
     * server like a Level 3 round: type "grade", level "1".."10", label "pass" / "fail", every question with its part.
     * [answers] = what the child typed for each question of each part ("" = not answered in time).
     */
    fun recordAttempt(
        prefs: PreferencesHelper, grade: Int, parts: List<GTPart>, answers: List<List<String>>, seconds: Int,
        now: Long = System.currentTimeMillis(),
    ): GTProgress {
        val scores = scores(parts, answers)
        val right = scores.sumOf { it.right }
        val total = scores.sumOf { it.total }
        val passed = GradeTestContent.isPass(scores)
        val updated = GTProgress.afterAttempt(load(prefs), grade, right, total, passed, now)
        save(prefs, updated)
        ProgressSyncManager.addRound(
            type = "grade", label = if (passed) "pass" else "fail", level = "$grade",
            questions = roundQuestions(parts, answers), total = total, right = right, seconds = seconds,
        )
        return updated
    }

    fun scores(parts: List<GTPart>, answers: List<List<String>>): List<GTScore> = parts.mapIndexed { i, part ->
        GTScore(part.questions.indices.count { q -> isRight(part.questions[q], answers.getOrNull(i)?.getOrNull(q)) }, part.questions.size)
    }

    fun isRight(q: GTQuestion, typed: String?): Boolean = typed?.trim()?.toIntOrNull() == q.answer

    /** The questions as the server keeps them: "4+3-2+1" / "47×6" / "84÷7", the typed answer, right or not, 1-based index, part. */
    fun roundQuestions(parts: List<GTPart>, answers: List<List<String>>): List<RoundQuestion> {
        val out = mutableListOf<RoundQuestion>()
        parts.forEachIndexed { p, part ->
            part.questions.forEachIndexed { q, question ->
                val typed = answers.getOrNull(p)?.getOrNull(q).orEmpty()
                out += RoundQuestion(question.serverText, typed, isRight(question, typed), out.size + 1, part.spec.kind.id)
            }
        }
        return out
    }
}

/** "Grade 3" in the app language (ja / zh / ko count down: "8級"). */
@Composable
fun gradeLabel(grade: Int): String =
    GradeTestContent.label(grade, LanguageManager.currentTag(), stringResource(R.string.grade_test_grade_n))

/** History / parent report text of a grade round: "Grade 3", with "✓" for a pass ([label] "pass" / "fail"). */
@Composable
fun gradeRoundText(level: String?, label: String?): String {
    val n = level?.trim()?.toIntOrNull() ?: return level.orEmpty()
    val name = gradeLabel(n)
    return when (label?.lowercase()) {
        "pass" -> "$name · ✓"
        "fail" -> "$name · ✗"
        else -> name
    }
}
