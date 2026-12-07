package com.jigar.me.ui.view.home.screens.reports.report

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import kotlin.math.roundToInt

/*
 * The parent's report as the server sends it (GET application/v2/student/report). Same model as the iPhone's
 * ParentReport.swift. Read by hand from Gson trees (no reflection), so a release build's shrinking cannot rename anything.
 * Every part is optional on the wire: a missing or odd part becomes empty, never an error, so a child with nothing yet
 * still gets a report.
 */

data class ReportSummary(
    val sessions: Int = 0,
    val questions: Int = 0,
    val rightAnswers: Int = 0,
    val seconds: Int = 0,
    val activeDays: Int = 0,
    val lastAt: String? = null,
)

data class ReportDailyRow(val day: String, val type: String, val questions: Int, val rightAnswers: Int)

data class ReportTypeRow(val type: String, val sessions: Int, val questions: Int, val rightAnswers: Int, val seconds: Int)

/**
 * One "needs practice" topic: [name] = exam level / exercise topic / practice page; [mode] = Level 3 / 4 mode ("guided",
 * "fill_blank"); [level] = the Level 4 table ("Table 7", "Mix 2,3,4").
 */
data class ReportTopicRow(
    val type: String,
    val name: String? = null,
    val mode: String? = null,
    val level: String? = null,
    val questions: Int,
    val rightAnswers: Int,
)

/** Abacus Practice: sets finished in one practice level ("Level 3"). */
data class ReportPracticeLevel(val name: String, val sets: Int, val done: Int)

/** What the app sent in its progress call, kept as plain JSON objects (their shape belongs to the apps and may grow). */
data class ReportProgress(
    val learningPath: JsonObject? = null,
    val streak: JsonObject? = null,
    val games: JsonObject? = null,
    val usage: JsonObject? = null,
    val freeMode: JsonObject? = null,
    val worksheets: JsonObject? = null,
)

data class ParentReport(
    val timeZone: String? = null,
    val summary: ReportSummary = ReportSummary(),
    val daily: List<ReportDailyRow> = emptyList(),
    val byType: List<ReportTypeRow> = emptyList(),
    val needsPractice: List<ReportTopicRow> = emptyList(),
    val progress: ReportProgress? = null,
    val practice: List<ReportPracticeLevel> = emptyList(),
    /** the dates had enough answers to judge (newer servers only): an empty Needs practice list then means no weak spots */
    val needsPracticeEnough: Boolean = false,
)

object ParentReportParser {
    fun parse(data: JsonObject?): ParentReport {
        if (data == null) return ParentReport()
        val summary = data.obj("summary")?.let {
            ReportSummary(
                sessions = it.int("sessions"), questions = it.int("questions"), rightAnswers = it.int("right_answers"),
                seconds = it.int("seconds"), activeDays = it.int("active_days"), lastAt = it.str("last_at"),
            )
        } ?: ReportSummary()
        val daily = data.rows("daily") { row ->
            val day = row.str("day") ?: return@rows null
            ReportDailyRow(day, row.str("type").orEmpty(), row.int("questions"), row.int("right_answers"))
        }
        val byType = data.rows("by_type") { row ->
            ReportTypeRow(row.str("type").orEmpty(), row.int("sessions"), row.int("questions"), row.int("right_answers"), row.int("seconds"))
        }
        val needsPractice = data.rows("needs_practice") { row ->
            ReportTopicRow(row.str("type").orEmpty(), row.str("name"), row.str("mode"), row.str("level"), row.int("questions"), row.int("right_answers"))
        }
        val progress = data.obj("progress")?.let {
            ReportProgress(
                learningPath = it.obj("learning_path"), streak = it.obj("streak"), games = it.obj("games"),
                usage = it.obj("usage"), freeMode = it.obj("free_mode"), worksheets = it.obj("worksheets"),
            )
        }
        val practice = data.rows("practice") { row -> ReportPracticeLevel(row.str("name").orEmpty(), row.int("sets"), row.int("done")) }
        val enough = data.get("needs_practice_enough")?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isBoolean }?.asBoolean == true
        return ParentReport(data.str("time_zone"), summary, daily, byType, needsPractice, progress, practice, enough)
    }

    /** The items of a list that are objects and that [read] accepts (one odd row never hides the rest). */
    private fun <T> JsonObject.rows(key: String, read: (JsonObject) -> T?): List<T> {
        val list = get(key) as? JsonArray ?: return emptyList()
        return list.mapNotNull { item -> (item as? JsonObject)?.let { runCatching { read(it) }.getOrNull() } }
    }
}

// --- reading Gson trees leniently (also used by ReportMath)

internal fun JsonObject.obj(key: String): JsonObject? = get(key) as? JsonObject

internal fun JsonObject.str(key: String): String? =
    get(key)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }?.asString

/** A whole number that may come as a number or as text ("12"); anything else is 0. */
internal fun JsonObject.int(key: String): Int = get(key).intOrNull() ?: 0

internal fun JsonElement?.intOrNull(): Int? {
    if (this == null || !isJsonPrimitive) return null
    val p = asJsonPrimitive
    return when {
        p.isNumber -> p.asDouble.takeIf { it.isFinite() }?.roundToInt()
        p.isString -> p.asString.trim().toIntOrNull()
        else -> null
    }
}
