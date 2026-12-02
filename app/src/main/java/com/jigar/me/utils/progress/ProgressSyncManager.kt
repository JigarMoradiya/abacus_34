package com.jigar.me.utils.progress

import android.util.Log
import com.google.gson.Gson
import com.jigar.me.BuildConfig
import com.jigar.me.data.model.data.LoginData
import com.jigar.me.data.model.data.ProgressRequest
import com.jigar.me.data.pref.AppPreferencesHelper
import com.jigar.me.data.repositories.StudentApiRepository
import com.jigar.me.utils.AppConstants
import com.jigar.me.utils.Resource
import com.jigar.me.utils.WeeklySummaryManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Sends the logged-in student's progress summary (learning path, streak, Game Zone, minutes per day) to our server for the
 * admin's student report, only when it changed:
 * - asks come after practice (every answer, quiz and game round passes WeeklySummaryManager.record), when the app comes to
 *   the front, when it goes to the back and after login. Opening a screen never asks.
 * - asks within [SYNC_DELAY_MS] join into one check; the check sends only the parts whose content differs from the last
 *   successful send for this student (a marker per part), so most checks send nothing.
 * - minutes per day change all the time, so they go at most every [USAGE_EVERY_MS] (or on a new day).
 * Guests are skipped. Fire-and-forget: it never throws and never shows anything.
 */
@Singleton
class ProgressSyncManager @Inject constructor(
    private val apiRepository: StudentApiRepository,
    private val prefs: AppPreferencesHelper,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()
    private var pending: Job? = null

    /** Once from MyApplication: practice anywhere in the app asks for a check. */
    fun start() {
        WeeklySummaryManager.onPracticeRecorded = { requestSync() }
    }

    /** Asks for a check in [SYNC_DELAY_MS] (or at once when the app goes to the back); asks meanwhile join it. */
    fun requestSync(now: Boolean = false) {
        synchronized(this) {
            pending?.cancel()
            pending = scope.launch {
                if (!now) delay(SYNC_DELAY_MS)
                syncNow()
            }
        }
    }

    private suspend fun syncNow() = mutex.withLock {
        if (!isLoggedIn()) return@withLock
        val student = studentId().ifEmpty { return@withLock }
        val gson = Gson()

        val learningPath = ProgressSummary.learningPath(prefs)
        val streak = ProgressSummary.streak(prefs)
        val games = ProgressSummary.games(prefs)
        val usage = AppUsageTracker.minutes(prefs)

        // a part goes when its content differs from what this student's last successful send had
        fun changed(part: String, value: Any): String? {
            val mark = "$student|${gson.toJson(value).hashCode()}"
            return if (prefs.getCustomParam(KEY_SENT + part, "") == mark) null else mark
        }
        val learningMark = changed("learning_path", learningPath)
        val streakMark = changed("streak", streak)
        val gamesMark = if (games.isEmpty()) null else changed("games", games)
        val usageMark = if (usage.isEmpty()) null else changed("usage", usage)?.takeIf { usageDue(student) }

        if (learningMark == null && streakMark == null && gamesMark == null && usageMark == null) return@withLock
        val request = ProgressRequest(
            learning_path = learningPath.takeIf { learningMark != null },
            streak = streak.takeIf { streakMark != null },
            games = games.takeIf { gamesMark != null },
            usage = usage.takeIf { usageMark != null },
            app_version = BuildConfig.VERSION_NAME,
        )
        if (!send(request)) return@withLock
        learningMark?.let { prefs.setCustomParam(KEY_SENT + "learning_path", it) }
        streakMark?.let { prefs.setCustomParam(KEY_SENT + "streak", it) }
        gamesMark?.let { prefs.setCustomParam(KEY_SENT + "games", it) }
        usageMark?.let {
            prefs.setCustomParam(KEY_SENT + "usage", it)
            prefs.setCustomParam(KEY_USAGE_AT, "$student|${System.currentTimeMillis()}|${com.jigar.me.utils.StreakManager.today()}")
        }
    }

    // minutes go at most every few hours, or on a new day (so yesterday's total is complete), or for a new student
    private fun usageDue(student: String): Boolean {
        val parts = prefs.getCustomParam(KEY_USAGE_AT, "").split("|")
        if (parts.size < 3 || parts[0] != student) return true
        val at = parts[1].toLongOrNull() ?: return true
        return parts[2] != com.jigar.me.utils.StreakManager.today() || System.currentTimeMillis() - at >= USAGE_EVERY_MS
    }

    private suspend fun send(request: ProgressRequest): Boolean = try {
        val response = apiRepository.saveProgress(request)
        response is Resource.Success && response.value.status == AppConstants.APIStatus.SUCCESS
    } catch (e: Exception) {
        Log.e(TAG, "progress send failed", e)
        false
    }

    private fun isLoggedIn() = prefs.isUserLoggedIn() && !prefs.getAccessToken().isNullOrEmpty()

    private fun studentId(): String = try {
        Gson().fromJson(prefs.getLoginData(), LoginData::class.java)?.id.orEmpty()
    } catch (e: Exception) {
        ""
    }

    private companion object {
        const val TAG = "ProgressSync"
        const val SYNC_DELAY_MS = 10_000L
        const val USAGE_EVERY_MS = 3 * 60 * 60 * 1000L
        const val KEY_SENT = "progress_sent_"
        const val KEY_USAGE_AT = "progress_usage_sent_at"
    }
}
