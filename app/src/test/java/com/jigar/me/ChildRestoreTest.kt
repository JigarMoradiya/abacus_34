package com.jigar.me

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.jigar.me.data.model.MainAPIResponse
import com.jigar.me.utils.ApiErrors
import com.jigar.me.utils.Resource
import com.jigar.me.utils.progress.ChildRestore
import com.jigar.me.utils.progress.ChildStore
import com.jigar.me.utils.progress.LogoutSend
import com.jigar.me.utils.progress.ProgressSummary
import com.jigar.me.utils.progress.RestoreMark
import com.jigar.me.utils.progress.SavedProgress
import com.jigar.me.utils.progress.StarMap
import com.jigar.me.utils.progress.StreakMerge
import com.jigar.me.utils.progress.SyncOutcome
import com.jigar.me.utils.progress.WaitingProgress
import com.jigar.me.utils.progress.ZoneDay
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Login brings the child's saved progress back; Log out sends everything first (same checks as the iPhone's ProgressCheck). */
class ChildRestoreTest {
    private class MapStore(val values: MutableMap<String, Any> = mutableMapOf()) : ChildStore {
        override fun int(key: String): Int = (values[key] as? Int) ?: 0
        override fun setInt(key: String, value: Int) { values[key] = value }
        override fun string(key: String): String = (values[key] as? String) ?: ""
        override fun setString(key: String, value: String) { values[key] = value }
        override fun setFlag(key: String) { values[key] = true }
    }

    private val today = "2026-12-05"
    private val milestones = intArrayOf(3, 7, 14, 21, 30, 50, 100)
    private fun json(text: String): JsonObject = JsonParser.parseString(text).asJsonObject
    private fun restore(store: MapStore, text: String) = ChildRestore.apply(json(text), store, today, milestones)

    // --- lesson stars and parts: the higher value wins

    @Test fun `saved stars come back and never lower the phone's`() {
        val store = MapStore(mutableMapOf("l1_quiz_stars_1" to 3))
        restore(store, """{"learning_path":{"level1":{"1":2,"2":3},"level2":{"4":1}}}""")
        assertEquals(3, store.int("l1_quiz_stars_1"))
        assertEquals(3, store.int("l1_quiz_stars_2"))
        assertEquals(1, store.int("l2_quiz_stars_4"))
    }

    @Test fun `learn practice and read parts come back`() {
        val store = MapStore()
        restore(store, """{"learning_path":{"parts":{"level1":{"2":{"learn":1,"practice":1}},"level2":{"5":{"read":1},"3":{"learn":1}}}}}""")
        assertEquals(1, store.int("l1_learn_done_2"))
        assertEquals(1, store.int("l1_practice_done_2"))
        assertEquals(1, store.int("l2_learn_done_3"))
        assertEquals(0, store.int("l2_practice_done_3"))
        assertEquals(1, store.int("l2_read_5"))
    }

    // --- streak

    @Test fun `a newer saved streak replaces the cleared phone's`() {
        val store = MapStore()
        restore(store, """{"streak":{"current":9,"longest":12,"last_day":"2026-12-04","active_days":20,"shields":1,"today_problems":0}}""")
        assertEquals(9, store.int("streak_current"))
        assertEquals("2026-12-04", store.string("streak_last_date"))
        assertEquals(1, store.int("streak_shields"))
        assertEquals(12, store.int("streak_longest"))
        assertEquals(20, store.int("streak_total_days"))
        // badges up to the longest streak are marked as earned, so their popups do not open again
        assertEquals("3,7", store.string("streak_claimed_rewards"))
    }

    @Test fun `an older saved streak does not replace the phone's newer one`() {
        val store = MapStore(mutableMapOf("streak_current" to 2, "streak_last_date" to "2026-12-05", "streak_longest" to 2,
            "streak_total_days" to 30))
        restore(store, """{"streak":{"current":5,"longest":5,"last_day":"2026-12-01","active_days":25,"shields":2}}""")
        assertEquals(2, store.int("streak_current"))
        assertEquals("2026-12-05", store.string("streak_last_date"))
        assertEquals(5, store.int("streak_longest"))
        assertEquals(30, store.int("streak_total_days"))
        assertEquals("3", store.string("streak_claimed_rewards"))
    }

    @Test fun `today's problems come back when the saved last day is today`() {
        val store = MapStore()
        restore(store, """{"streak":{"current":1,"longest":1,"last_day":"2026-12-05","active_days":1,"shields":0,"today_problems":7}}""")
        assertEquals(today, store.string("streak_today_date"))
        assertEquals(7, store.int("streak_today_problems"))
    }

    @Test fun `claimed badges already on the phone are kept`() {
        val store = MapStore(mutableMapOf("streak_claimed_rewards" to "14"))
        restore(store, """{"streak":{"current":0,"longest":3,"last_day":"2026-11-01","active_days":3,"shields":0}}""")
        assertEquals("3,14", store.string("streak_claimed_rewards"))
    }

    // --- the streak is combined the way the server combines it (backend mergeStreak, 2026-12-07)

    private fun sv(current: Int, last: String, shields: Int = 0) = StreakMerge.Value(current, last, shields)

    @Test fun `streak a guest day right after the saved streak carries it on`() =
        assertEquals(sv(13, "2026-12-05", 1), StreakMerge.merge(saved = sv(12, "2026-12-04", 1), mine = sv(1, "2026-12-05")))
    @Test fun `streak two guest days add up`() =
        assertEquals(sv(14, "2026-12-05"), StreakMerge.merge(saved = sv(12, "2026-12-03"), mine = sv(2, "2026-12-05")))
    @Test fun `streak a broken saved streak is not carried on`() =
        assertEquals(sv(1, "2026-12-05"), StreakMerge.merge(saved = sv(12, "2026-12-01"), mine = sv(1, "2026-12-05")))
    @Test fun `streak the phone already carries it on`() =
        assertEquals(sv(13, "2026-12-05"), StreakMerge.merge(saved = sv(12, "2026-12-04"), mine = sv(13, "2026-12-05")))
    @Test fun `streak an older phone takes the saved one`() =
        assertEquals(sv(13, "2026-12-05", 2), StreakMerge.merge(saved = sv(13, "2026-12-05", 2), mine = sv(2, "2026-12-01")))
    @Test fun `streak a cleared phone takes the saved one`() =
        assertEquals(sv(13, "2026-12-05"), StreakMerge.merge(saved = sv(13, "2026-12-05"), mine = sv(0, "")))
    @Test fun `streak the same day the higher`() =
        assertEquals(sv(13, "2026-12-05", 1), StreakMerge.merge(saved = sv(13, "2026-12-05", 1), mine = sv(1, "2026-12-05")))
    @Test fun `streak across a month end carries on`() =
        assertEquals(sv(4, "2026-12-01"), StreakMerge.merge(saved = sv(3, "2026-11-30"), mine = sv(1, "2026-12-01")))
    // days that touch or overlap are one unbroken run, like the server (review 2026-12-07)
    @Test fun `streak a guest who also played the saved last day joins into one run`() =
        assertEquals(sv(6, "2026-12-04"), StreakMerge.merge(saved = sv(5, "2026-12-03"), mine = sv(2, "2026-12-04")))
    @Test fun `streak the phone's run covering the saved one stays`() =
        assertEquals(sv(10, "2026-12-06"), StreakMerge.merge(saved = sv(3, "2026-12-05"), mine = sv(10, "2026-12-06")))
    @Test fun `streak a giant saved number is capped and never wraps`() =
        assertEquals(sv(100_000, "2026-12-07"), StreakMerge.merge(saved = sv(Int.MAX_VALUE, "2026-12-06"), mine = sv(1, "2026-12-07")))
    @Test fun `streak an impossible saved day counts as none`() {
        assertEquals(sv(1, "2026-12-07"), StreakMerge.merge(saved = sv(5, "2026-12-32"), mine = sv(1, "2026-12-07")))
        assertEquals(sv(1, "2026-03-01"), StreakMerge.merge(saved = sv(5, "2026-02-30"), mine = sv(1, "2026-03-01")))
    }

    // a day saved by a shield adds 1, not 2: a longer or equal phone streak keeps its own count and shields; a day after
    // tomorrow (a phone clock set ahead) counts as none (backend mergeStreak, review 2026-12-07)
    private fun merge(saved: StreakMerge.Value, mine: StreakMerge.Value, today: String = "2026-12-20") =
        StreakMerge.merge(saved, mine, today)

    @Test fun `streak a shield day is not counted twice and the spent shield stays spent`() {
        val first = merge(saved = sv(5, "2026-12-01", 1), mine = sv(6, "2026-12-03"))
        assertEquals(sv(6, "2026-12-03"), first)
        assertEquals(sv(7, "2026-12-04"), merge(saved = first, mine = sv(7, "2026-12-04")))
    }

    @Test fun `streak a guest day then the next day each add one`() {
        val first = merge(saved = sv(5, "2026-12-06"), mine = sv(1, "2026-12-07"))
        assertEquals(sv(6, "2026-12-07"), first)
        assertEquals(sv(7, "2026-12-08"), merge(saved = first, mine = sv(2, "2026-12-08")))
    }

    @Test fun `streak a longer phone run keeps its own count`() =
        assertEquals(sv(10, "2026-12-06"), merge(saved = sv(3, "2026-12-05"), mine = sv(10, "2026-12-06")))

    @Test fun `streak a phone day far ahead counts as none`() =
        assertEquals(sv(5, "2026-12-04"), merge(saved = sv(5, "2026-12-04"), mine = sv(9, "2027-06-01"), today = "2026-12-05"))

    @Test fun `streak a saved day far ahead counts as none`() =
        assertEquals(sv(6, "2026-12-05"), merge(saved = sv(9, "2027-06-01"), mine = sv(6, "2026-12-05"), today = "2026-12-05"))

    @Test fun `streak a day up to tomorrow is allowed, the day after is not`() {
        assertEquals(sv(6, "2026-12-06"), merge(saved = sv(5, "2026-12-05"), mine = sv(6, "2026-12-06"), today = "2026-12-05"))
        assertEquals(sv(5, "2026-12-05"), merge(saved = sv(5, "2026-12-05"), mine = sv(6, "2026-12-07"), today = "2026-12-05"))
    }

    @Test fun `login after a guest day the saved 12 carries on to 13`() {
        val store = MapStore(mutableMapOf("streak_current" to 1, "streak_last_date" to "2026-12-05", "streak_longest" to 1))
        restore(store, """{"streak":{"current":12,"longest":12,"last_day":"2026-12-04","active_days":30,"shields":1}}""")
        assertEquals(13, store.int("streak_current"))
        assertEquals("2026-12-05", store.string("streak_last_date"))
        assertEquals(13, store.int("streak_longest"))
        assertEquals(1, store.int("streak_shields"))
    }

    // --- the 50-level maps (Cross Math, Number Path, Kakuro) go level by level and come back (owner 2026-12-07)

    @Test fun `map only levels with stars are sent`() {
        assertEquals(mapOf("1" to 3, "3" to 2), StarMap.levels("3,0,2"))
        assertEquals(emptyMap<String, Int>(), StarMap.levels(""))
        assertEquals(emptyMap<String, Int>(), StarMap.levels("0,0"))
        assertEquals(mapOf("2" to 3), StarMap.levels("x,7"))
    }

    @Test fun `map each level keeps its higher stars`() =
        assertEquals("3,3,0,1", StarMap.merged("1,3,0", mapOf("1" to 3, "2" to 2, "4" to 1)))

    @Test fun `map stars capped at 3 bad levels skipped`() =
        assertEquals("0,3", StarMap.merged("", mapOf("2" to 5, "x" to 1, "0" to 3)))

    @Test fun `login a level map comes back and the phone's stars are kept where higher`() {
        val store = MapStore(mutableMapOf("crossMathStars_easy" to "1,3,0"))
        restore(store, """{"games":{"cross_math":{"levels":{"easy":{"1":3,"2":2,"4":1}}},
            "kakuro":{"levels":{"hard":{"1":2}},"stars":{"hard":2}}}}""")
        assertEquals("3,3,0,1", store.string("crossMathStars_easy"))
        assertEquals("2", store.string("kakuroStars_hard"))
        assertNull(store.values["numberPathStars_easy"])
    }

    // --- the Game Zone extras come back at login: daily challenge, buddy, games played (Trophy Room) (owner 2026-12-07)

    private val zoneNames = mapOf("target_number" to "TARGET_NUMBER", "kakuro" to "KAKURO", "sudoku" to "SUDOKU")
    private val buddyList = listOf("\uD83D\uDC3B", "\uD83D\uDC30", "\uD83E\uDD84")
    private fun restoreZone(store: MapStore, text: String) =
        ChildRestore.apply(json(text), store, "2026-12-07", milestones, zoneNames, buddyList)

    @Test fun `zone day number to date and back`() {
        assertEquals("2026-12-07", ZoneDay.date(20_794))
        assertEquals(20_794L, ZoneDay.index("2026-12-07"))
        assertNull(ZoneDay.index("x"))
    }

    @Test fun `login the daily challenge buddy and games played come back`() {
        val store = MapStore(mutableMapOf("gameZonePlayedGames" to "SUDOKU"))
        restoreZone(store, """{"streak":{"current":2,"last_day":"2026-12-06","daily_challenge":{"current":4,"last_day":"2026-12-06"},
            "buddy":"\uD83E\uDD84"},
            "games":{"target_number":{"played":1},"kakuro":{"opened":2},"math_bingo":{"played":1},"sudoku":{"opened":1}}}""")
        assertEquals("20793", store.string("dailyChallengeLastDay"))
        assertEquals(4, store.int("dailyChallengeStreak"))
        assertEquals("\uD83E\uDD84", store.string("zoneBuddy"))
        assertEquals("SUDOKU,KAKURO,TARGET_NUMBER", store.string("gameZonePlayedGames"))
    }

    @Test fun `login after a guest day the daily challenge carries on and the phone's buddy is kept`() {
        val store = MapStore(mutableMapOf("dailyChallengeLastDay" to "20794", "dailyChallengeStreak" to 1, "zoneBuddy" to "\uD83D\uDC30"))
        restoreZone(store, """{"streak":{"current":2,"last_day":"2026-12-06","daily_challenge":{"current":4,"last_day":"2026-12-06"},
            "buddy":"\uD83E\uDD84"}}""")
        assertEquals("20794", store.string("dailyChallengeLastDay"))
        assertEquals(5, store.int("dailyChallengeStreak"))
        assertEquals("\uD83D\uDC30", store.string("zoneBuddy"))
    }

    @Test fun `login a bad saved day or an unknown buddy is skipped`() {
        val store = MapStore()
        restoreZone(store, """{"streak":{"current":2,"last_day":"2026-12-06","daily_challenge":{"current":4,"last_day":"bad"},"buddy":"X"}}""")
        assertNull(store.values["dailyChallengeLastDay"])
        assertNull(store.values["zoneBuddy"])
    }

    // --- the "This Week" numbers (Parent screen) and the recently played games come back at login (owner 2026-12-07)

    @Test fun `login this week's numbers come back`() {
        val store = MapStore()
        restoreZone(store, """{"streak":{"weekly":{"week":"2026-12-13","problems":40,"days":["2026-12-07"]}}}""")
        assertEquals("2026-12-13", store.string("weekly_start_date"))
        assertEquals(40, store.int("weekly_problems"))
        assertEquals("2026-12-07", store.string("weekly_active_dates"))
    }

    @Test fun `login the same week keeps the higher problems and every active day`() {
        val store = MapStore(mutableMapOf("weekly_start_date" to "2026-12-13", "weekly_problems" to 10, "weekly_active_dates" to "2026-12-08"))
        restoreZone(store, """{"streak":{"weekly":{"week":"2026-12-13","problems":40,"days":["2026-12-07","2026-12-08"]}}}""")
        assertEquals(40, store.int("weekly_problems"))
        assertEquals("2026-12-08,2026-12-07", store.string("weekly_active_dates"))
    }

    @Test fun `login an older saved week or a bad one changes nothing`() {
        val store = MapStore(mutableMapOf("weekly_start_date" to "2026-12-13", "weekly_problems" to 5, "weekly_active_dates" to "2026-12-07"))
        restoreZone(store, """{"streak":{"weekly":{"week":"2026-12-06","problems":90,"days":["2026-12-01"]}}}""")
        restoreZone(store, """{"streak":{"weekly":{"week":"bad","problems":90,"days":[]}}}""")
        assertEquals("2026-12-13", store.string("weekly_start_date"))
        assertEquals(5, store.int("weekly_problems"))
        assertEquals("2026-12-07", store.string("weekly_active_dates"))
    }

    // a phone clock set ahead must not freeze the week or the daily challenge (like the server, review 2026-12-07)
    @Test fun `login a saved week more than 7 days ahead changes nothing`() {
        val store = MapStore(mutableMapOf("weekly_start_date" to "2026-12-13", "weekly_problems" to 5, "weekly_active_dates" to "2026-12-07"))
        restoreZone(store, """{"streak":{"weekly":{"week":"2026-12-20","problems":90,"days":["2026-12-07"]}}}""")
        assertEquals("2026-12-13", store.string("weekly_start_date"))
        assertEquals(5, store.int("weekly_problems"))
        // today + 7 is still taken
        restoreZone(store, """{"streak":{"weekly":{"week":"2026-12-14","problems":30,"days":["2026-12-07"]}}}""")
        assertEquals("2026-12-14", store.string("weekly_start_date"))
    }

    @Test fun `login saved active days after tomorrow are dropped`() {
        val store = MapStore()
        restoreZone(store, """{"streak":{"weekly":{"week":"2026-12-13","problems":40,"days":["2026-12-07","2026-12-08","2026-12-09"]}}}""")
        assertEquals("2026-12-07,2026-12-08", store.string("weekly_active_dates"))
    }

    @Test fun `login a saved daily challenge day far ahead is skipped`() {
        val store = MapStore(mutableMapOf("dailyChallengeLastDay" to "20794", "dailyChallengeStreak" to 1))
        restoreZone(store, """{"streak":{"daily_challenge":{"current":9,"last_day":"2027-06-01"}}}""")
        assertEquals("20794", store.string("dailyChallengeLastDay"))
        assertEquals(1, store.int("dailyChallengeStreak"))
        val cleared = MapStore()
        restoreZone(cleared, """{"streak":{"daily_challenge":{"current":9,"last_day":"2027-06-01"}}}""")
        assertNull(cleared.values["dailyChallengeLastDay"])
    }

    @Test fun `login the recently played games come back after the phone's own`() {
        val store = MapStore(mutableMapOf("gameZoneRecentGames" to "SUDOKU"))
        restoreZone(store, """{"streak":{"recent_games":["kakuro","math_bingo","sudoku","target_number"]}}""")
        assertEquals("SUDOKU,KAKURO,TARGET_NUMBER", store.string("gameZoneRecentGames"))
    }

    @Test fun `this week's numbers and the recent games are sent in the shared names`() {
        assertEquals(mapOf("week" to "2026-12-13", "problems" to 40, "days" to listOf("2026-12-07", "2026-12-08")),
            ProgressSummary.weekly("2026-12-13", 40, "2026-12-07,,2026-12-08"))
        assertNull(ProgressSummary.weekly("", 0, ""))
        assertEquals(listOf("place_value", "balloon_pop"), ProgressSummary.recentGames("PLACE_VALUE,,BALLOON_POP"))
    }

    // --- Game Zone and worksheets

    @Test fun `best scores go up best times go down solved counts use this app's tier names`() {
        val store = MapStore(mutableMapOf("speedCompareBest_easy" to 40, "calcudokuBestTime_easy" to 90))
        restore(store, """{"games":{
            "speed_compare":{"best":{"easy":30,"hard":12}},
            "calcudoku":{"best_time":{"easy":70,"hard":0}},
            "sudoku":{"solved":{"9x9":4,"4x4":2}},
            "target_number":{"solved":{"medium":3}}
        }}""")
        assertEquals(40, store.int("speedCompareBest_easy"))
        assertEquals(12, store.int("speedCompareBest_hard"))
        assertEquals(70, store.int("calcudokuBestTime_easy"))
        assertEquals(0, store.int("calcudokuBestTime_hard"))
        assertEquals(4, store.int("sudokuSolved_NINE"))
        assertEquals(2, store.int("sudokuSolved_FOUR"))
        assertEquals(3, store.int("targetNumberSolved_medium"))
    }

    @Test fun `opened counts and worksheet counts merge with the phone's`() {
        val store = MapStore(mutableMapOf("gameZoneOpenStats" to """{"kakuro":{"n":5,"d":"2026-12-05"}}"""))
        restore(store, """{"games":{"kakuro":{"opened":3,"last_opened":"2026-12-01"},"math_bingo":{"opened":2,"last_opened":"2026-11-30"}},
            "worksheets":{"addSub":{"n":4,"d":"2026-12-02"}}}""")
        val opened = json(store.string("gameZoneOpenStats"))
        assertEquals(5, opened.getAsJsonObject("kakuro").get("n").asInt)
        assertEquals("2026-12-05", opened.getAsJsonObject("kakuro").get("d").asString)
        assertEquals(2, opened.getAsJsonObject("math_bingo").get("n").asInt)
        val sheets = json(store.string("worksheet_downloads"))
        assertEquals(4, sheets.getAsJsonObject("addSub").get("n").asInt)
    }

    // --- the level-complete cards of levels already done do not open again

    @Test fun `card marks are set only for levels that are complete`() {
        val store = MapStore()
        restore(store, """{"learning_path":{"level1":{"1":1,"2":2,"3":3,"4":1,"5":1},"level2":{"1":1,"2":1,"3":2}}}""")
        assertEquals(true, store.values["l1_complete_card_shown"])
        assertEquals(true, store.values["l2_free_card_shown"])
        assertNull(store.values["l2_done_card_shown"])
    }

    @Test fun `nothing saved changes nothing`() {
        val store = MapStore(mutableMapOf("l1_quiz_stars_1" to 2))
        restore(store, "{}")
        assertEquals(mapOf<String, Any>("l1_quiz_stars_1" to 2), store.values)
    }

    // --- the server's answer to GET student/progress

    private fun ok(data: String?, status: String = "SUCCESS") =
        Resource.Success(MainAPIResponse(status = status, data = data?.let { json(it) }))

    @Test fun `saved progress is read from data progress`() {
        val saved = SavedProgress.from(ok("""{"progress":{"streak":{"current":2}}}"""))
        assertTrue(saved is SavedProgress.Saved)
        assertEquals(2, (saved as SavedProgress.Saved).progress!!.getAsJsonObject("streak").get("current").asInt)
    }

    @Test fun `a student with nothing saved yet is fine`() {
        val saved = SavedProgress.from(ok("""{"progress":null}"""))
        assertTrue(saved is SavedProgress.Saved)
        assertNull((saved as SavedProgress.Saved).progress)
    }

    @Test fun `a server from before the address (plain 404 page) is skipped`() =
        assertEquals(SavedProgress.Unavailable, SavedProgress.from(Resource.Failure(false, 404, "x", null)))

    // what the app's network layer really makes of the old server's "Cannot GET" page (seen on the Xiaomi, 2026-12-07): not
    // our JSON, so it builds its own answer (CLIENT_SERVER) and keeps the page's 404
    @Test fun `the old server's page as the network layer reports it is skipped`() =
        assertEquals(SavedProgress.Unavailable, SavedProgress.from(Resource.Failure(false, 404, "x", ApiErrors.CODE_SERVER)))

    @Test fun `a server error page as the network layer reports it is tried again later`() =
        assertEquals(SavedProgress.Failed, SavedProgress.from(Resource.Failure(false, 500, "x", ApiErrors.CODE_SERVER)))

    @Test fun `no internet a server error or a refused answer is tried again later`() {
        assertEquals(SavedProgress.Failed, SavedProgress.from(Resource.Failure(true, null, "x", ApiErrors.CODE_NETWORK)))
        assertEquals(SavedProgress.Failed, SavedProgress.from(Resource.Failure(false, 500, "x", null)))
        assertEquals(SavedProgress.Failed, SavedProgress.from(Resource.Failure(false, 404, "x", "NOT_FOUND")))
        assertEquals(SavedProgress.Failed, SavedProgress.from(ok(null, status = "ERROR")))
    }

    // --- which student's saved progress is settled on this phone (asked once per login, see ProgressSyncManager.restoreIfNeeded)

    @Test fun `a server answer settles the student for good`() {
        val store = MapStore()
        RestoreMark(store).settle("7", SavedProgress.Saved(null))
        val nextLaunch = RestoreMark(store)
        assertTrue(nextLaunch.settled("7"))
        assertFalse(nextLaunch.settled("8"))
    }

    // the server may get the address later (or a wrong page came from a deploy): the next launch asks again
    @Test fun `an old server's answer settles the student only until the app closes`() {
        val store = MapStore()
        val mark = RestoreMark(store)
        mark.settle("7", SavedProgress.Unavailable)
        assertTrue(mark.settled("7"))
        assertFalse(mark.settled("8"))
        assertFalse(RestoreMark(store).settled("7"))
    }

    @Test fun `log out forgets the old server's answer`() {
        val mark = RestoreMark(MapStore())
        mark.settle("7", SavedProgress.Unavailable)
        mark.forget()
        assertFalse(mark.settled("7"))
    }

    @Test fun `a failed answer settles nothing`() {
        val store = MapStore()
        val mark = RestoreMark(store)
        mark.settle("7", SavedProgress.Failed)
        assertFalse(mark.settled("7"))
        assertFalse(RestoreMark(store).settled("7"))
    }

    // --- Log out: send until nothing waits

    private fun logout(vararg outcomes: SyncOutcome): Pair<Boolean, Int> = runBlocking {
        var calls = 0
        val saved = LogoutSend.run { outcomes.getOrElse(calls++) { SyncOutcome.SENT } }
        saved to calls
    }

    @Test fun `nothing waiting logs out at once`() = assertEquals(true to 1, logout(SyncOutcome.NOTHING))
    @Test fun `sends until nothing waits`() = assertEquals(true to 3, logout(SyncOutcome.SENT, SyncOutcome.SENT, SyncOutcome.NOTHING))
    @Test fun `a failed send asks the parent`() = assertEquals(false to 2, logout(SyncOutcome.SENT, SyncOutcome.FAILED))
    @Test fun `it stops after 8 sends`() {
        val (saved, calls) = logout()
        assertFalse(saved)
        assertEquals(8, calls)
    }

    // the whole log-out send waits at most 20 s (on bad Wi-Fi one call may take 2 minutes): not done by then = not saved, the
    // parent is asked (review 2026-12-07)
    @Test fun `log out send gives up after its time limit`() = runBlocking {
        assertEquals(20_000L, LogoutSend.WAIT_MS)
        val started = System.currentTimeMillis()
        assertFalse(LogoutSend.within(100) { delay(5_000); true })
        assertTrue(System.currentTimeMillis() - started < 2_000)
        assertTrue(LogoutSend.within(1_000) { true })
        assertFalse(LogoutSend.within(1_000) { false })
    }

    // --- an expired login (401): what the child had not sent waits for THEIR next login; another child's login deletes it

    private fun secondsLog(store: MapStore, key: String): Map<String, Long> =
        json(store.string(key).ifEmpty { "{}" }).entrySet().associate { it.key to it.value.asLong }

    @Test fun `expired login keeps the child's progress for their own next login`() {
        val store = MapStore(mutableMapOf(
            "app_usage_seconds" to """{"2026-12-06":600,"2026-12-07":300}""",
            "free_mode_seconds" to """{"2026-12-07":120}""",
        ))
        WaitingProgress.save(store, "s1", json("""{"learning_path":{"level1":{"1":3,"2":2}},
            "streak":{"current":6,"longest":9,"last_day":"2026-12-07","active_days":20,"shields":1}}"""))
        // the log out clears the phone as before (clearPref keeps this one key); a guest's time after it
        val kept = store.string(WaitingProgress.KEY)
        store.values.clear()
        store.setString(WaitingProgress.KEY, kept)
        store.setString("app_usage_seconds", """{"2026-12-07":60,"2026-12-08":30}""")

        val back = WaitingProgress.take(store, "s1")
        assertTrue(back != null)
        ChildRestore.apply(back!!.progress, store, "2026-12-08", milestones)
        WaitingProgress.putBack(store, back.minutes)
        assertEquals(3, store.int("l1_quiz_stars_1"))
        assertEquals(2, store.int("l1_quiz_stars_2"))
        assertEquals(6, store.int("streak_current"))
        assertEquals(1, store.int("streak_shields"))
        assertEquals(mapOf("2026-12-06" to 600L, "2026-12-07" to 300L, "2026-12-08" to 30L), secondsLog(store, "app_usage_seconds"))
        assertEquals(mapOf("2026-12-07" to 120L), secondsLog(store, "free_mode_seconds"))
        // only once
        assertEquals(null, WaitingProgress.take(store, "s1"))
    }

    @Test fun `expired login keeps nothing for a different child`() {
        val store = MapStore()
        WaitingProgress.save(store, "s1", json("""{"learning_path":{"level1":{"1":3}}}"""))
        assertEquals(null, WaitingProgress.take(store, "s2"))
        assertEquals("", store.string(WaitingProgress.KEY))
        assertEquals(null, WaitingProgress.take(store, "s1"))
    }

    @Test fun `odd minute logs count as none`() {
        assertTrue(WaitingProgress.days("not json").isEmpty())
        assertTrue(WaitingProgress.days("""{"2026-12-07":"x","2026-12-08":-5}""").isEmpty())
        val store = MapStore(mutableMapOf(WaitingProgress.KEY to "not json"))
        assertEquals(null, WaitingProgress.take(store, "s1"))
    }
}
