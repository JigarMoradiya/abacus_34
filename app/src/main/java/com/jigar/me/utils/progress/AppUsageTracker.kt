package com.jigar.me.utils.progress

import com.jigar.me.data.pref.AppPreferencesHelper
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Time the app is on screen, per day, for the admin's student report. MyApplication calls [start] when the app comes to the
 * front and [stop] when it goes to the back; the seconds in between are added to the day it went to the back. Days are kept
 * as `{ "yyyy-MM-dd": seconds }` under one key, the last [KEEP_DAYS] only. Nothing is shown in the app.
 */
object AppUsageTracker {
    private const val KEY = "app_usage_seconds"
    private const val KEEP_DAYS = 30
    // a single stretch longer than this is a phone left on with the app open, not use
    private const val MAX_STRETCH_SECONDS = 3 * 60 * 60L

    @Volatile private var startedAt = 0L

    private fun day(offset: Int = 0): String {
        val c = Calendar.getInstance()
        c.add(Calendar.DAY_OF_YEAR, -offset)
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(c.time)
    }

    fun start() {
        startedAt = System.currentTimeMillis()
    }

    fun stop(prefs: AppPreferencesHelper) {
        val from = startedAt
        startedAt = 0L
        if (from <= 0L) return
        val seconds = ((System.currentTimeMillis() - from) / 1000L).coerceIn(0L, MAX_STRETCH_SECONDS)
        if (seconds <= 0L) return
        val days = read(prefs)
        val today = day()
        days[today] = (days[today] ?: 0L) + seconds
        val oldest = day(KEEP_DAYS - 1)
        days.keys.filter { it < oldest }.forEach { days.remove(it) }
        prefs.setCustomParam(KEY, JSONObject(days as Map<*, *>).toString())
    }

    /** Log out: the seconds up to now are saved and the clock goes on (only while the app is on screen). */
    fun saveStretch(prefs: AppPreferencesHelper) {
        if (startedAt <= 0L) return
        stop(prefs)
        start()
    }

    /** After the log out cleared the preferences: the clock starts again from now, so the next child's time starts here. */
    fun restartStretch() {
        if (startedAt > 0L) startedAt = System.currentTimeMillis()
    }

    /** Minutes per day for the last [count] days (days with no use are left out). */
    fun minutes(prefs: AppPreferencesHelper, count: Int = 14): Map<String, Int> {
        val oldest = day(count - 1)
        return read(prefs).filter { it.key >= oldest && it.value >= 30L }
            .mapValues { ((it.value + 30L) / 60L).toInt().coerceAtMost(1440) }
            .toSortedMap()
    }

    private fun read(prefs: AppPreferencesHelper): MutableMap<String, Long> = try {
        val json = JSONObject(prefs.getCustomParam(KEY, "{}").ifBlank { "{}" })
        json.keys().asSequence().associateWith { json.optLong(it, 0L) }.toMutableMap()
    } catch (e: Exception) {
        mutableMapOf()
    }
}
