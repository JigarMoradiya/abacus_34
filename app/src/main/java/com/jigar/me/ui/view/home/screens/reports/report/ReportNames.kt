package com.jigar.me.ui.view.home.screens.reports.report

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTimeFilled
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.jigar.me.R
import com.jigar.me.ui.view.ab.AbColors
import com.jigar.me.ui.view.home.screens.abacus_practice.practiceText
import com.jigar.me.ui.view.home.screens.reports.components.examLevelName
import com.jigar.me.ui.view.home.screens.reports.components.exerciseCategoryText
import com.jigar.me.ui.view.home.screens.reports.components.levelRoundText
import com.jigar.me.utils.DateTimeUtils
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

/*
 * What the parent's report calls things, in the app language: activities (with their History card colour and icon), games,
 * lessons, practice levels and the "needs practice" topics, plus dates and durations. The server sends plain ids and English
 * values; only the text drawn here is translated. Same as the iPhone's ReportNames.swift.
 */

@get:StringRes
val ReportActivity.titleRes: Int
    get() = when (this) {
        ReportActivity.EXAM -> R.string.exam
        ReportActivity.EXERCISE -> R.string.menu_exercise_title
        ReportActivity.CCM -> R.string.menu_challenge_title
        ReportActivity.PRACTICE -> R.string.menu_practice_title
        ReportActivity.LEVEL3 -> R.string.level_name_speed_anzan
        ReportActivity.LEVEL4 -> R.string.level_name_times_tables
        ReportActivity.GRADE -> R.string.grade_test_title
    }

/** The History card tone of this kind of result (the same colour everywhere in the report). */
val ReportActivity.tone: Color
    get() = when (this) {
        // dark teal (one of the Free Mode rod colours), not red: red means "wrong" in the charts
        ReportActivity.EXAM -> Color(0xFF00796B)
        ReportActivity.EXERCISE -> AbColors.Light.accentGreen
        ReportActivity.CCM -> AbColors.Light.brandSecondary
        ReportActivity.PRACTICE -> AbColors.Light.accentPurple
        ReportActivity.LEVEL3 -> AbColors.Light.accentPink
        ReportActivity.LEVEL4 -> AbColors.Light.accentOrange
        ReportActivity.GRADE -> Color(0xFFE0A800)   // gold, the Grade Test tile
    }

/** The History card icon of this kind of result. */
val ReportActivity.icon: ImageVector
    get() = when (this) {
        ReportActivity.EXAM -> Icons.Rounded.AccessTimeFilled
        ReportActivity.EXERCISE -> Icons.Rounded.Bolt
        ReportActivity.CCM -> Icons.Rounded.Tune
        ReportActivity.PRACTICE -> Icons.Rounded.School
        ReportActivity.LEVEL3 -> Icons.Rounded.Psychology
        ReportActivity.LEVEL4 -> Icons.Rounded.Close
        ReportActivity.GRADE -> Icons.Rounded.EmojiEvents
    }

object ReportNames {
    /** Game Zone: the shared game id (as both apps send it) -> the game's title in the Game Zone. */
    private val games = mapOf(
        "speed_compare" to R.string.speed_compare, "balloon_pop" to R.string.balloon_pop, "true_false" to R.string.true_false,
        "math_bingo" to R.string.math_bingo, "missing_operator" to R.string.missing_operator,
        "equation_match" to R.string.equation_match, "cross_math" to R.string.cross_math,
        "target_number" to R.string.target_the_number, "number_path" to R.string.number_path,
        "math_pyramid" to R.string.math_pyramid, "magic_square" to R.string.magic_square, "merge_2048" to R.string.merge2048_game,
        "number_sequence_puzzle" to R.string.number_sequence_puzzle, "place_value" to R.string.place_value,
        "clock_master" to R.string.clock_master, "number_detective" to R.string.number_detective, "sudoku" to R.string.sudoku,
        "calcudoku" to R.string.calcudoku, "kakuro" to R.string.kakuro, "number_snake" to R.string.number_snake,
    )

    @Composable
    fun game(id: String): String = games[id]?.let { stringResource(it) } ?: id

    private val level1 = listOf(
        R.string.l1_lesson1_title, R.string.l1_lesson2_title, R.string.l1_lesson3_title, R.string.l1_lesson4_title, R.string.l1_lesson5_title,
    )
    private val level2 = listOf(
        R.string.l2_chapter1_title, R.string.l2_chapter2_title, R.string.l2_chapter3_title, R.string.l2_chapter4_title,
        R.string.l2_chapter5_title, R.string.l2_chapter6_title, R.string.l2_chapter7_title, R.string.l2_chapter8_title,
        R.string.l2_chapter9_title, R.string.l2_chapter10_title,
    )

    /** Lesson [number] of Level [level] (1 or 2) in the app language. */
    @Composable
    fun lesson(level: Int, number: Int): String =
        (if (level == 1) level1 else level2).getOrNull(number - 1)?.let { stringResource(it) } ?: ""

    private val LEVEL_NAME = Regex("""^level\s*(\d+)$""", RegexOption.IGNORE_CASE)

    /** A practice level as the server names it ("Level 3") -> "Level 3" in the app language. */
    @Composable
    fun practiceLevel(name: String): String {
        val n = LEVEL_NAME.find(name.trim())?.groupValues?.get(1)?.toIntOrNull()
        return if (n != null) stringResource(R.string.practice_level_label, n) else practiceText(name)
    }

    /** A "needs practice" topic: the exam level, the exercise topic, the practice page, or the Level 3 / 4 mode (and table). */
    @Composable
    fun topic(row: ReportTopicRow): String = when (ReportActivity.from(row.type)) {
        ReportActivity.EXAM -> examLevelName(row.name)
        ReportActivity.EXERCISE -> exerciseCategoryText(row.name)
        ReportActivity.PRACTICE -> practiceText(row.name.orEmpty())
        ReportActivity.LEVEL3, ReportActivity.LEVEL4 -> levelRoundText(row.mode, row.level)
        ReportActivity.GRADE -> com.jigar.me.ui.view.home.screens.grade_test.gradeRoundText(row.level ?: row.name, null)
        else -> row.name.orEmpty()
    }

    /** "2026-12-05" -> that day (midnight on this phone), for drawing in the app language. */
    fun day(text: String?): Date? {
        if (text == null || text.length < 10) return null
        return runCatching {
            SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }.parse(text.take(10))
        }.getOrNull()
    }

    /** The server's time of the last result ("2026-12-05T10:00:00.000Z"). */
    fun instant(text: String?): Date? {
        if (text.isNullOrBlank()) return null
        val patterns = listOf("yyyy-MM-dd'T'HH:mm:ss.SSSX", "yyyy-MM-dd'T'HH:mm:ssX")
        for (pattern in patterns) {
            val date = runCatching { SimpleDateFormat(pattern, Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }.parse(text) }.getOrNull()
            if (date != null) return date
        }
        return null
    }

    /** [date] with the usual pattern of the app language for [skeleton] ("dMMM" -> "5 Dec" / "Dec 5"), digits 0-9. */
    fun date(date: Date, skeleton: String): String {
        val locale = DateTimeUtils.displayLocale()
        val pattern = android.text.format.DateFormat.getBestDateTimePattern(locale, skeleton)
        return SimpleDateFormat(pattern, locale).format(date)
    }

    /** Seconds as "2 h 5 min" / "12 min" (anything under a minute that is not zero is "1 min"). */
    @Composable
    fun duration(seconds: Int): String =
        durationMinutes(if (seconds <= 0) 0 else maxOf(1, (seconds / 60.0).roundToInt()))

    /** Minutes as "2 h 5 min" / "12 min". */
    @Composable
    fun durationMinutes(minutes: Int): String =
        if (minutes >= 60) stringResource(R.string.report_hours_minutes, minutes / 60, minutes % 60)
        else stringResource(R.string.report_minutes, maxOf(minutes, 0))
}
