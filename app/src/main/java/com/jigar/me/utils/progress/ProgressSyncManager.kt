package com.jigar.me.utils.progress

import android.util.Log
import com.google.gson.Gson
import com.jigar.me.BuildConfig
import com.jigar.me.data.local.ReportHistoryStore
import com.jigar.me.data.model.data.LoginData
import com.jigar.me.data.model.data.ProgressRequest
import com.jigar.me.data.pref.AppPreferencesHelper
import com.jigar.me.data.repositories.StudentApiRepository
import com.jigar.me.utils.AppConstants
import com.jigar.me.utils.Resource
import com.jigar.me.ui.view.home.screens.math_game_zone.common.ZoneBuddy
import com.jigar.me.utils.StreakManager
import com.jigar.me.utils.WeeklySummaryManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Sends the logged-in student's progress summary (learning path, streak, Game Zone, minutes per day, Free Mode minutes,
 * worksheets made) and the finished Level 3 / Level 4 rounds to our server for the admin's student report. Same rules as
 * the iPhone's ProgressSync:
 * - asks come after practice (every answer, quiz and game round passes WeeklySummaryManager.record), when a round or the
 *   Free Mode screen ends, when the app comes to the front, when it goes to the back and after login.
 * - at most one send every 5 minutes (ProgressThrottle): an ask waits 10 s, or until 5 minutes after the last send; asks
 *   made meanwhile join it. Going to the back sends at once. A send that started is never cancelled.
 * - a check sends only the parts whose content differs from the last confirmed send for this student (a marker per part),
 *   plus the rounds still waiting (at most 100), so most checks send nothing.
 * - a part's marker is saved only when the server confirms that part (`accepted`; an older server confirms the parts it
 *   always saved), and a round leaves the phone only when the server lists it in `rounds_done`: nothing is lost. An older
 *   server does not save the new parts (rounds, Free Mode minutes, worksheets): after its reply they wait 6 hours (kept on
 *   the phone, not sent again and again).
 * - minutes per day (app and Free Mode) go at most every [MINUTES_EVERY_MS] (or on a new day).
 * - login: the student's progress saved on the server comes back to the phone first (ChildRestore, once per login and once
 *   after the app update); until it is back nothing is sent for them, so a phone cleared at logout never sends its empty
 *   streak over the saved one.
 * - Log out button: [sendAllBeforeLogout] sends everything still waiting at once and says whether the server has it all.
 * Guests are skipped. Fire-and-forget: it never throws and never shows anything.
 */
@Singleton
class ProgressSyncManager @Inject constructor(
    private val apiRepository: StudentApiRepository,
    private val prefs: AppPreferencesHelper,
    private val historyStore: ReportHistoryStore,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()
    // one restore at a time (login and the first send may both ask)
    private val restoreLock = Mutex()
    private val restoreMark = RestoreMark(PrefsChildStore(prefs))
    // only the wait before a send (cancelled when the app goes to the back, which sends at once)
    private var pending: Job? = null
    @Volatile private var lastSentAt: Long? = null
    // when a server without the new parts answered (it does not save them), see ProgressAck.newPartsPaused; kept across
    // launches so a restart does not send them again
    private var oldServerAt: Long?
        get() = prefs.getCustomParam(KEY_OLD_SERVER_AT, "").toLongOrNull()
        set(value) = prefs.setCustomParam(KEY_OLD_SERVER_AT, value?.toString() ?: "")

    /** Once from MyApplication: practice anywhere in the app asks for a check; screens ask through [ask] / [addRound]. */
    fun start() {
        shared = this
        WeeklySummaryManager.onPracticeRecorded = { requestSync() }
    }

    /**
     * Asks for a check: at once when the app goes to the back ([now]), otherwise 10 s from now but at most one send every
     * 5 minutes. An ask while one is waiting joins it (the wait does not start again).
     */
    fun requestSync(now: Boolean = false) {
        synchronized(this) {
            if (now) {
                pending?.cancel()
                pending = null
                scope.launch { syncNow() }
                return
            }
            if (pending?.isActive == true) return
            val at = System.currentTimeMillis()
            val wait = (ProgressThrottle.nextSendAt(lastSentAt, at, urgent = false) - at).coerceAtLeast(0L)
            pending = scope.launch {
                delay(wait)
                // only this wait: a newer one made meanwhile (after a "send now") keeps its place
                val self = coroutineContext[Job]
                synchronized(this@ProgressSyncManager) { if (pending === self) pending = null }
                // its own job: a later "send now" cancels only waits, never a send already under way
                scope.launch { syncNow() }
            }
        }
    }

    private fun addRoundNow(
        type: String, label: String, level: String?, questions: List<RoundQuestion>?, total: Int?, right: Int, seconds: Int,
    ) {
        if (!isLoggedIn()) return
        val student = studentId().ifEmpty { return }
        // saved at once (not later on another thread), so a send made as the app goes to the back includes it
        RoundQueue.add(prefs, LevelRound.make(student, type, label, level, questions, total, right, seconds))
        requestSync()
    }

    /**
     * The parent report is opening: send what is waiting now (minutes too, even inside their 3-hour wait) and wait for it,
     * at most [timeoutMs], so the report shows what the child just did. A send under way finishes first (the lock). Nothing
     * waiting = no call. It never throws; a send that takes longer keeps going on its own (it runs in [scope]).
     */
    suspend fun syncAndWait(timeoutMs: Long = 4_000) {
        synchronized(this) {
            pending?.cancel()
            pending = null
        }
        val send = scope.launch { syncNow(forceMinutes = true) }
        withTimeoutOrNull(timeoutMs) { send.join() }
    }

    private suspend fun syncNow(forceMinutes: Boolean = false): SyncOutcome {
        if (!isLoggedIn() || studentId().isEmpty()) return SyncOutcome.NOTHING
        // the saved progress first (an empty phone must not replace it); no internet: tried again at the next send, 5 minutes
        // on (counted as a send, so a phone offline does not ask every 10 s)
        if (!restoreIfNeeded()) {
            lastSentAt = System.currentTimeMillis()
            return SyncOutcome.FAILED
        }
        return mutex.withLock { sendWaiting(forceMinutes) }
    }

    private suspend fun sendWaiting(forceMinutes: Boolean): SyncOutcome {
        if (!isLoggedIn()) return SyncOutcome.NOTHING
        val student = studentId().ifEmpty { return SyncOutcome.NOTHING }
        val gson = Gson()

        val learningPath = ProgressSummary.learningPath(prefs)
        val streak = ProgressSummary.streak(prefs)
        val games = ProgressSummary.games(prefs)
        val usage = AppUsageTracker.minutes(prefs)
        val freeMode = FreeModeTimer.minutes(prefs)
        val worksheets = WorksheetCounts.read(prefs.getCustomParam(WorksheetCounts.KEY, ""))

        // a part goes when its content differs from what this student's last confirmed send had
        val marks = linkedMapOf<String, String>()
        fun check(part: String, value: Map<String, Any>, due: Boolean = true) {
            val mark = "$student|${gson.toJson(value).hashCode()}"
            if (due && prefs.getCustomParam(KEY_SENT + part, "") != mark) marks[part] = mark
        }
        check("learning_path", learningPath)
        check("streak", streak)
        if (games.isNotEmpty()) check("games", games)
        if (usage.isNotEmpty()) check("usage", usage, minutesDue(KEY_USAGE_AT, student, forceMinutes))
        // an older server does not save the new parts: leave them out for a while (they stay on the phone)
        val paused = ProgressAck.newPartsPaused(oldServerAt, System.currentTimeMillis())
        if (!paused && freeMode.isNotEmpty()) check("free_mode", freeMode, minutesDue(KEY_FREE_MODE_AT, student, forceMinutes))
        if (!paused && worksheets.isNotEmpty()) check("worksheets", worksheets)
        val rounds = if (paused) emptyList() else RoundQueue.batch(RoundQueue.load(prefs), student)

        if (marks.isEmpty() && rounds.isEmpty()) return SyncOutcome.NOTHING
        val request = ProgressRequest(
            learning_path = learningPath.takeIf { "learning_path" in marks },
            streak = streak.takeIf { "streak" in marks },
            games = games.takeIf { "games" in marks },
            usage = usage.takeIf { "usage" in marks },
            free_mode = freeMode.takeIf { "free_mode" in marks },
            worksheets = worksheets.takeIf { "worksheets" in marks },
            rounds = rounds.map { it.body() }.takeIf { it.isNotEmpty() },
            app_version = BuildConfig.VERSION_NAME,
            // ask the server to say which parts and rounds it saved
            ack = true,
        )
        lastSentAt = System.currentTimeMillis()
        val reply = send(request) ?: return SyncOutcome.FAILED
        oldServerAt = if (reply.accepted == null) System.currentTimeMillis() else null
        // saved rounds leave the phone (whoever is logged in now: they are on the server); History fetches them next time
        RoundQueue.forget(prefs, reply.roundsDone)
        if (reply.roundsDone.isNotEmpty()) historyStore.markDirty()
        // still this student (no log out meanwhile): remember what the server has
        if (studentId() != student) return SyncOutcome.SENT
        val stamp = "$student|${System.currentTimeMillis()}|${StreakManager.today()}"
        ProgressAck.confirmed(marks.keys.toList(), reply.accepted).forEach { part ->
            prefs.setCustomParam(KEY_SENT + part, marks.getValue(part))
            if (part == "usage") prefs.setCustomParam(KEY_USAGE_AT, stamp)
            if (part == "free_mode") prefs.setCustomParam(KEY_FREE_MODE_AT, stamp)
        }
        return SyncOutcome.SENT
    }

    /**
     * The Log out button: sends everything still waiting at once (every changed part, minutes too, all Level 3 / 4 rounds,
     * 100 per call). True when the server has it all (or nothing was waiting); false when a send failed (no internet, server
     * error) or it all took longer than 20 s (LogoutSend.WAIT_MS): the screen asks the parent then. It runs on its own, so
     * leaving the screen (or the 20 s) does not cut a send in half.
     */
    suspend fun sendAllBeforeLogout(): Boolean {
        val sending = scope.async {
            synchronized(this@ProgressSyncManager) {
                pending?.cancel()
                pending = null
            }
            AppUsageTracker.saveStretch(prefs)   // the minutes up to now go too
            // a send under way finishes first (at most 20 s)
            withTimeoutOrNull(BUSY_WAIT_MS) { mutex.withLock { } } ?: return@async false
            LogoutSend.run { syncNow(forceMinutes = true) }
        }
        // the parent waits at most 20 s in all (2026-12-07; on bad Wi-Fi one call may take 2 minutes)
        return LogoutSend.within { sending.await() }
    }

    /**
     * Login (and the first check after the app update): brings this student's progress saved on the server back to the
     * phone, once (ChildRestore). True when it is back, or the server has nothing / does not have the address yet (asked
     * again at the next launch, see [RestoreMark]); false when it could not be asked (no internet, server error): it is tried
     * again before the next send.
     */
    suspend fun restoreIfNeeded(): Boolean {
        // the access token, not the logged-in flag: the same check as the iPhone
        if (prefs.getAccessToken().isNullOrEmpty()) return false
        val student = studentId().ifEmpty { return false }
        if (restoreMark.settled(student)) return true
        return restoreLock.withLock {
            // brought back meanwhile by the other ask
            if (restoreMark.settled(student)) return@withLock true
            val saved = fetchSaved()
            // still this student (no log out meanwhile)
            if (prefs.getAccessToken().isNullOrEmpty() || studentId() != student) return@withLock false
            when (saved) {
                SavedProgress.Failed -> return@withLock false
                SavedProgress.Unavailable -> Unit
                is SavedProgress.Saved -> {
                    saved.progress?.let {
                        ChildRestore.apply(it, PrefsChildStore(prefs), StreakManager.today(), AppConstants.Streak.milestones,
                            ProgressSummary.playedNames(), ZoneBuddy.all.map { buddy -> buddy.emoji })
                    }
                    // Grade Test passes (best pass per grade): merged, the better one kept
                    saved.grades?.let { com.jigar.me.ui.view.home.screens.grade_test.GradeTestStore.mergeRestored(prefs, it) }
                }
            }
            // Grade Test passes made offline and not sent before a log out: still in the queue, so they come back from there
            com.jigar.me.ui.view.home.screens.grade_test.GradeTestStore.mergeQueued(prefs, student)
            // what this child had not sent when their login expired comes back too (kept for another child: deleted)
            val store = PrefsChildStore(prefs)
            WaitingProgress.take(store, student)?.let { kept ->
                ChildRestore.apply(kept.progress, store, StreakManager.today(), AppConstants.Streak.milestones,
                    ProgressSummary.playedNames(), ZoneBuddy.all.map { buddy -> buddy.emoji })
                WaitingProgress.putBack(store, kept.minutes)
            }
            restoreMark.settle(student, saved)
            restoredFlow.value = restoredFlow.value + 1
            true
        }
    }

    /** Login: the saved progress comes back now, while Home opens (it shows it when it is back, see [restored]). */
    fun restoreNow() {
        scope.launch { restoreIfNeeded() }
    }

    /**
     * The server stopped taking the login (401): what this child has not sent yet is kept aside for their next login
     * ([WaitingProgress]), before the preferences are cleared. Same as the iPhone.
     */
    fun keepForNextLogin() {
        val student = studentId().ifEmpty { return }
        AppUsageTracker.saveStretch(prefs)   // the time so far is in the minutes kept
        val progress = Gson().toJsonTree(mapOf(
            "learning_path" to ProgressSummary.learningPath(prefs),
            "streak" to ProgressSummary.streak(prefs),
            "games" to ProgressSummary.games(prefs),
            "worksheets" to WorksheetCounts.read(prefs.getCustomParam(WorksheetCounts.KEY, "")),
        )).asJsonObject
        WaitingProgress.save(PrefsChildStore(prefs), student, progress)
    }

    /** Log out (the button or an expired login): the waits and times kept in memory go; the preferences are cleared apart. */
    fun reset() {
        synchronized(this) {
            pending?.cancel()
            pending = null
        }
        lastSentAt = null
        restoreMark.forget()
    }

    // GET student/progress, at most 20 s
    private suspend fun fetchSaved(): SavedProgress = try {
        withTimeoutOrNull(RESTORE_TIMEOUT_MS) { SavedProgress.from(apiRepository.getProgress()) } ?: SavedProgress.Failed
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "saved progress failed", e)
        SavedProgress.Failed
    }

    // minutes go at most every few hours, or on a new day, or for a new student, or now (the parent report): see MinuteRule
    private fun minutesDue(key: String, student: String, force: Boolean): Boolean =
        MinuteRule.due(prefs.getCustomParam(key, ""), student, System.currentTimeMillis(), StreakManager.today(), force)

    // the server's reply when it saved the send, null when it did not (then everything goes again next time)
    private suspend fun send(request: ProgressRequest): ProgressAck.Reply? = try {
        val response = apiRepository.saveProgress(request)
        if (response is Resource.Success && response.value.status == AppConstants.APIStatus.SUCCESS) {
            ProgressAck.parse(response.value.data)
        } else {
            null
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "progress send failed", e)
        null
    }

    private fun isLoggedIn() = prefs.isUserLoggedIn() && !prefs.getAccessToken().isNullOrEmpty()

    private fun studentId(): String = try {
        Gson().fromJson(prefs.getLoginData(), LoginData::class.java)?.id.orEmpty()
    } catch (e: Exception) {
        ""
    }

    companion object {
        private const val TAG = "ProgressSync"
        private const val KEY_SENT = "progress_sent_"
        private const val KEY_USAGE_AT = "progress_usage_sent_at"
        private const val KEY_FREE_MODE_AT = "progress_free_mode_sent_at"
        private const val KEY_OLD_SERVER_AT = "progress_old_server_at"
        // the student whose saved progress is back on this phone (cleared at log out with the rest of the preferences)
        private const val RESTORE_TIMEOUT_MS = 20_000L
        private const val BUSY_WAIT_MS = 20_000L

        @Volatile private var shared: ProgressSyncManager? = null

        private val restoredFlow = MutableStateFlow(0)
        /** Goes up each time a student's saved progress came back: Home reads the streak again. */
        val restored: StateFlow<Int> get() = restoredFlow

        /** The Log out button (My Account): see [sendAllBeforeLogout]. */
        suspend fun sendAllBeforeLogout(): Boolean = shared?.sendAllBeforeLogout() ?: true

        /** Log out: see [reset]. */
        fun resetAfterLogout() {
            shared?.reset()
        }

        /** An expired login (401, RemoteDataSource): keeps what this child has not sent yet for their next login. Never throws. */
        fun keepForNextLogin() {
            try { shared?.keepForNextLogin() } catch (e: Exception) { Log.e(TAG, "keep for next login failed", e) }
        }

        /** Level 3 / Level 4 rounds of [student] still waiting on this phone (the Results screen sends them first). */
        fun hasWaitingRounds(student: String): Boolean =
            shared?.let { RoundQueue.batch(RoundQueue.load(it.prefs), student).isNotEmpty() } ?: false

        /** From a screen: asks for a (throttled) check. */
        fun ask() {
            shared?.requestSync()
        }

        /** The parent report is opening: send what is waiting and wait for it (at most 4 s). See [syncAndWait]. */
        suspend fun sendWaiting() {
            shared?.syncAndWait()
        }

        /**
         * A finished Level 3 / Level 4 round of the logged-in student (guests: nothing): kept on the phone and sent with the
         * next check. [total] defaults to the number of [questions].
         */
        fun addRound(
            type: String, label: String, level: String?, questions: List<RoundQuestion>?,
            total: Int? = null, right: Int, seconds: Int,
        ) {
            shared?.addRoundNow(type, label, level, questions, total, right, seconds)
        }
    }
}
