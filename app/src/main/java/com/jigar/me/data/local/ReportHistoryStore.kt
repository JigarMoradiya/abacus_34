package com.jigar.me.data.local

import android.content.Context
import android.util.Log
import androidx.annotation.Keep
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.jigar.me.data.model.data.AllExamData
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The logged-in student's result history (Exam, Exercise, Custom Challenge, Abacus Practice), kept on the phone so the
 * History screen does not download it again on every visit. The server is asked only for results newer than the last sync
 * (its `next_since` cursor), and only when the copy is older than [REFRESH_AFTER_MS] or this phone just submitted a result
 * ([markDirty]). Filters and pages are then read from the copy. One file per phone, for one student: another login starts
 * over, logout clears it. Results never change on the server, so new ones are all there is to fetch. Level 3 / Level 4
 * rounds come too (with_levels); a copy saved before them starts over once.
 */
@Singleton
class ReportHistoryStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    /** One answer of GET adhoc-question-result?since=: results after the cursor (oldest first), the next cursor, more to come. */
    data class Page(val items: List<AllExamData>, val nextSince: String, val hasMore: Boolean)

    @Keep
    private data class Saved(
        val student: String = "",
        val since: String = "",
        val syncedAt: Long = 0L,
        val items: List<AllExamData> = emptyList(),
        // fetched with Level 3 / Level 4 rounds (with_levels): a copy from before has none, so it starts over once
        val levels: Boolean = false,
    )

    private val mutex = Mutex()
    private val gson = Gson()
    private val file get() = File(context.filesDir, FILE_NAME)
    private var saved: Saved? = null
    @Volatile private var dirty = false
    // the same "fetch again" kept in a file, so a result sent just before the app was closed still shows on the next visit
    private val staleMark get() = StaleMark(File(context.filesDir, STALE_FILE_NAME))

    /** This phone sent a new result: the next visit fetches the new ones (even after the app was closed). */
    fun markDirty() {
        dirty = true
        staleMark.set()
    }

    /** Logout: forget this student's copy. */
    suspend fun clear() = mutex.withLock {
        saved = Saved()
        dirty = false
        withContext(Dispatchers.IO) { staleMark.clear() }
        withContext(Dispatchers.IO) { runCatching { file.delete() } }
    }

    /**
     * The student's results, newest first. Fetches what is new first when due; if that fails, the copy is used (a phone
     * offline still shows its history) and the error is thrown only when there is no copy at all.
     */
    suspend fun results(student: String, fetch: suspend (since: String?, sinceDate: String?) -> Page): List<AllExamData> =
        mutex.withLock {
            val loaded = load().takeIf { it.student == student }
            // a copy from before Level 3 / Level 4 rounds starts over, but stays the offline fallback until the new one is fetched
            val before = loaded?.takeIf { !it.levels }?.items.orEmpty()
            var copy = loaded?.takeIf { it.levels } ?: Saved(student = student, levels = true)
            val mark = withContext(Dispatchers.IO) { staleMark.read() }
            val due = dirty || mark != null || copy.since.isEmpty() || System.currentTimeMillis() - copy.syncedAt >= REFRESH_AFTER_MS
            if (due) {
                try {
                    copy = syncNew(copy, fetch)
                    dirty = false
                    save(copy)
                    withContext(Dispatchers.IO) { staleMark.settle(mark) }
                } catch (e: Exception) {
                    Log.e(TAG, "history sync failed", e)
                    if (copy.items.isEmpty() && before.isNotEmpty()) return@withLock before
                    if (copy.items.isEmpty()) throw e
                }
            }
            copy.items
        }

    // every result after the cursor, a page at a time (the first sync starts [FIRST_SYNC_DAYS] back)
    private suspend fun syncNew(copy: Saved, fetch: suspend (String?, String?) -> Page): Saved {
        var since = copy.since
        val added = mutableListOf<AllExamData>()
        var pages = 0
        do {
            val page = if (since.isEmpty()) fetch(null, firstSyncDate()) else fetch(since, null)
            added += page.items
            since = page.nextSince
            pages++
        } while (page.hasMore && pages < MAX_PAGES_PER_SYNC)
        val known = copy.items.mapNotNull { it.id }.toHashSet()
        val items = (added.reversed().filter { it.id == null || it.id !in known } + copy.items).take(MAX_ITEMS)
        return copy.copy(since = since, syncedAt = System.currentTimeMillis(), items = items)
    }

    private fun firstSyncDate(): String {
        val c = Calendar.getInstance()
        c.add(Calendar.DAY_OF_YEAR, -FIRST_SYNC_DAYS)
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(c.time)
    }

    private suspend fun load(): Saved = saved ?: withContext(Dispatchers.IO) {
        try {
            if (file.exists()) gson.fromJson<Saved>(file.readText(), object : TypeToken<Saved>() {}.type) ?: Saved() else Saved()
        } catch (e: Exception) {
            Saved()
        }
    }.also { saved = it }

    private suspend fun save(copy: Saved) {
        saved = copy
        withContext(Dispatchers.IO) { runCatching { file.writeText(gson.toJson(copy)) } }
    }

    private companion object {
        const val TAG = "ReportHistoryStore"
        const val FILE_NAME = "report_history.json"
        const val STALE_FILE_NAME = "report_history.stale"
        const val REFRESH_AFTER_MS = 30 * 60 * 1000L
        const val FIRST_SYNC_DAYS = 365
        const val MAX_PAGES_PER_SYNC = 10
        const val MAX_ITEMS = 2000
    }
}
