package com.jigar.me.utils.progress

import com.jigar.me.data.pref.AppPreferencesHelper
import com.jigar.me.ui.view.home.screens.math_game_zone.GameCategoryType
import com.jigar.me.ui.view.home.screens.math_game_zone.common.ZoneBuddy
import com.jigar.me.ui.view.home.screens.math_game_zone.common.ZoneDailyChallenge
import com.jigar.me.utils.AppConstants
import com.jigar.me.utils.StreakManager
import org.json.JSONObject

/**
 * Reads what the app keeps on the phone into the small summary the admin's student report shows. Read-only: it uses the
 * same keys the screens write. The shapes are the same on iOS (game and tier names are shared, not the platform's own):
 *
 * - learning_path: `{ "level1": { "1": stars, ... "5": stars }, "level2": { "1": stars, ... "10": stars } }`
 *   (best quiz stars 0..3, 0 = not finished; Level 2 chapter 5 has no quiz), plus `parts` (LessonParts) once a lesson's
 *   Learn or Practice part was finished or chapter 5 was read. Level 3 / Level 4 rounds go as rounds (LevelRound).
 * - streak: `{ current, longest, last_day, active_days, shields, today_problems }`, plus the Game Zone daily_challenge
 *   `{ current, last_day }`, buddy (an emoji), this week's numbers `weekly { week, problems, days }` and the recently played
 *   games `recent_games` (shared ids, newest first) when there are any
 * - games: `{ "<game>": { best: {tier: n}, best_time: {tier: s}, stars: {tier: n}, levels_done: {tier: n},
 *   levels: {tier: {level: stars}} (the 50-level maps), played: 1 (Trophy Room), solved: {tier: n}, opened, last_opened } }`, only the numbers a game has (tiers: easy, medium, hard, veryHard; 4x4/6x6/9x9; grid3..grid5).
 */
object ProgressSummary {
    private val LEVEL1_LESSONS = 1..5
    private val LEVEL2_QUIZ_CHAPTERS = (1..10).filter { it != 5 }
    internal val DIFFICULTIES = listOf("easy", "medium", "hard", "veryHard")
    private const val PLAYED_KEY = "gameZonePlayedGames"
    private const val RECENT_GAMES = "gameZoneRecentGames"

    /** shared game id -> this app's name in the games-played list (ChildRestore puts the played games back) */
    fun playedNames(): Map<String, String> = GameCategoryType.entries.associate { it.name.lowercase() to it.name }

    // shared game id -> best-score key prefix (one Int per difficulty)
    internal val BEST = mapOf(
        "speed_compare" to "speedCompareBest",
        "balloon_pop" to "balloonMakeTenBest",
        "true_false" to "trueFalseBest",
        "math_bingo" to "mathBingoBest",
        "missing_operator" to "missingOperatorBest",
        "equation_match" to "equationMatchBest",
        "magic_square" to "magicSquareBest",
        "merge_2048" to "merge2048Best",
        "place_value" to "placeValueBest",
        "clock_master" to "clockMasterBest",
        "number_detective" to "numberDetectiveBest",
        "calcudoku" to "calcudokuBest",
        "number_snake" to "numberSnakeBest",
    )
    // best time in seconds per difficulty (lower is better)
    internal val BEST_TIME = mapOf(
        "calcudoku" to "calcudokuBestTime",
        "number_snake" to "numberSnakeBestTime",
    )
    // 50-level roadmaps: a CSV of stars (0..3) per difficulty
    internal val STARS = mapOf(
        "cross_math" to "crossMathStars",
        "number_path" to "numberPathStars",
        "kakuro" to "kakuroStars",
    )
    // solved-puzzle counters: shared tier name -> this app's tier key
    internal val SOLVED = mapOf(
        "target_number" to ("targetNumberSolved" to DIFFICULTIES.associateWith { it }),
        "math_pyramid" to ("mathPyramidSolved" to DIFFICULTIES.associateWith { it }),
        "sudoku" to ("sudokuSolved" to mapOf("4x4" to "FOUR", "6x6" to "SIX", "9x9" to "NINE")),
        "number_sequence_puzzle" to ("numberSequenceSolved" to mapOf("grid3" to "grid3", "grid4" to "grid4", "grid5" to "grid5")),
    )

    fun learningPath(prefs: AppPreferencesHelper): Map<String, Any> {
        val out = linkedMapOf<String, Any>(
            "level1" to LEVEL1_LESSONS.associate { it.toString() to int(prefs, "l1_quiz_stars_$it") },
            "level2" to LEVEL2_QUIZ_CHAPTERS.associate { it.toString() to int(prefs, "l2_quiz_stars_$it") },
        )
        // the Learn / Practice parts done (and chapter 5 read), only when there are any: else sent exactly as before
        LessonParts.read { int(prefs, it) }.takeIf { it.isNotEmpty() }?.let { out["parts"] = it }
        return out
    }

    fun streak(prefs: AppPreferencesHelper): Map<String, Any> {
        val data = StreakManager.read(prefs)
        val out = linkedMapOf<String, Any>(
            "current" to StreakManager.displayStreak(prefs),
            "longest" to data.longestStreak,
            "last_day" to data.lastActivityDate,
            "active_days" to data.totalActiveDays,
            "shields" to data.shields,
            "today_problems" to StreakManager.todayProblems(prefs),
        )
        // the Game Zone daily challenge and buddy ride along, so they come back after a new login (2026-12-07)
        val dailyStreak = int(prefs, ZoneDailyChallenge.KEY_STREAK)
        val dailyDay = prefs.getCustomParam(ZoneDailyChallenge.KEY_DAY, "").toLongOrNull()
        if (dailyDay != null && dailyStreak > 0) out["daily_challenge"] = mapOf("current" to dailyStreak, "last_day" to ZoneDay.date(dailyDay))
        prefs.getCustomParam(ZoneBuddy.KEY, "").takeIf { it.isNotBlank() }?.let { out["buddy"] = it }
        // the "This Week" numbers (Parent screen) and the Game Zone's recently played row too (2026-12-07)
        weekly(prefs.getCustomParam(AppConstants.WeeklySummary.weekStartDate, ""), int(prefs, AppConstants.WeeklySummary.weeklyProblems),
            prefs.getCustomParam(AppConstants.WeeklySummary.weeklyActiveDates, ""))?.let { out["weekly"] = it }
        recentGames(prefs.getCustomParam(RECENT_GAMES, "")).takeIf { it.isNotEmpty() }?.let { out["recent_games"] = it }
        return out
    }

    /** this week's numbers as sent: { week (the Sunday that ends it), problems, days }; null before the first week */
    fun weekly(week: String, problems: Int, days: String): Map<String, Any>? =
        if (week.isBlank()) null else mapOf("week" to week, "problems" to problems, "days" to days.split(",").filter { it.isNotBlank() })

    /** the recently played games as sent: the shared game ids, newest first */
    fun recentGames(csv: String): List<String> = csv.split(",").filter { it.isNotBlank() }.map { it.lowercase() }

    fun games(prefs: AppPreferencesHelper): Map<String, Any> {
        val games = sortedMapOf<String, MutableMap<String, Any>>()
        fun game(id: String) = games.getOrPut(id) { mutableMapOf() }
        fun tiers(map: Map<String, Int>) = map.filterValues { it > 0 }

        BEST.forEach { (id, prefix) ->
            tiers(DIFFICULTIES.associateWith { int(prefs, "${prefix}_$it") }).takeIf { it.isNotEmpty() }?.let { game(id)["best"] = it }
        }
        BEST_TIME.forEach { (id, prefix) ->
            tiers(DIFFICULTIES.associateWith { int(prefs, "${prefix}_$it") }).takeIf { it.isNotEmpty() }?.let { game(id)["best_time"] = it }
        }
        STARS.forEach { (id, prefix) ->
            val levels = DIFFICULTIES.associateWith { tier ->
                prefs.getCustomParam("${prefix}_$tier", "").split(",").mapNotNull { it.trim().toIntOrNull() }
            }
            tiers(levels.mapValues { (_, stars) -> stars.sum() }).takeIf { it.isNotEmpty() }?.let { game(id)["stars"] = it }
            tiers(levels.mapValues { (_, stars) -> stars.count { it > 0 } }).takeIf { it.isNotEmpty() }?.let { game(id)["levels_done"] = it }
            // each level's stars, so a new login brings the map back (StarMap)
            val maps = DIFFICULTIES.associateWith { tier -> StarMap.levels(prefs.getCustomParam("${prefix}_$tier", "")) }.filterValues { it.isNotEmpty() }
            if (maps.isNotEmpty()) game(id)["levels"] = maps
        }
        SOLVED.forEach { (id, keyAndTiers) ->
            val (prefix, tierKeys) = keyAndTiers
            tiers(tierKeys.mapValues { (_, own) -> int(prefs, "${prefix}_$own") }).takeIf { it.isNotEmpty() }?.let { game(id)["solved"] = it }
        }
        // games ever played (the Trophy Room counts them), so they come back after a new login (shared lower-case ids)
        prefs.getCustomParam(PLAYED_KEY, "").split(",").filter { it.isNotBlank() }.forEach { game(it.trim().lowercase())["played"] = 1 }
        GameOpenStats.read(prefs).forEach { (id, stat) ->
            game(id)["opened"] = stat.first
            if (stat.second.isNotEmpty()) game(id)["last_opened"] = stat.second
        }
        return games
    }

    // an Int pref that may be missing or (from an older build) of another type
    private fun int(prefs: AppPreferencesHelper, key: String): Int = try {
        prefs.getCustomParamInt(key, 0)
    } catch (e: ClassCastException) {
        prefs.getCustomParam(key, "0").toIntOrNull() ?: 0
    }
}

/**
 * How often each Game Zone game was opened and the last day, under one key: `{ "<game>": { "n": count, "d": "yyyy-MM-dd" } }`.
 * Written when a game card is tapped (MathGameZoneViewModel.recordPlay). Game ids are the shared lower-case names.
 */
object GameOpenStats {
    private const val KEY = "gameZoneOpenStats"

    fun noteOpened(prefs: AppPreferencesHelper, game: String, day: String) {
        val json = try { JSONObject(prefs.getCustomParam(KEY, "{}").ifBlank { "{}" }) } catch (e: Exception) { JSONObject() }
        val entry = json.optJSONObject(game) ?: JSONObject()
        entry.put("n", entry.optInt("n", 0) + 1)
        entry.put("d", day)
        json.put(game, entry)
        prefs.setCustomParam(KEY, json.toString())
    }

    fun read(prefs: AppPreferencesHelper): Map<String, Pair<Int, String>> = try {
        val json = JSONObject(prefs.getCustomParam(KEY, "{}").ifBlank { "{}" })
        json.keys().asSequence().associateWith { id ->
            val entry = json.optJSONObject(id)
            (entry?.optInt("n", 0) ?: 0) to (entry?.optString("d", "") ?: "")
        }
    } catch (e: Exception) {
        emptyMap()
    }
}
