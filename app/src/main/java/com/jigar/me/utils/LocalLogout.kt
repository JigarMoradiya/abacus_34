package com.jigar.me.utils

import android.content.Context
import com.jigar.me.data.local.ReportHistoryStore
import com.jigar.me.data.pref.AppPreferencesHelper
import com.jigar.me.data.repositories.DBRepository
import com.jigar.me.ui.view.home.screens.math_game_zone.sudoku.play.generator.SudokuStorage
import com.jigar.me.utils.fcm.FcmTokenManager
import com.jigar.me.utils.progress.AppUsageTracker
import com.jigar.me.utils.progress.ProgressSyncManager
import dagger.hilt.android.qualifiers.ApplicationContext
import com.revenuecat.purchases.Purchases
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Everything a log out clears on this phone, in one place (the child's data: the preferences but the phone's settings,
 * the streak too, set progress, History copy, Sudoku in progress): the Log out button (My Account) and an expired login (the
 * server answered 401, see RemoteDataSource) do the same. Before, a 401 only cleared the preferences: RevenueCat still
 * knew the old student (a later purchase went to them), and the old student's set progress and History copy stayed.
 * Same as iOS AuthCore.logOutLocally.
 */
@Singleton
class LocalLogout @Inject constructor(
    private val pref: AppPreferencesHelper,
    private val dbRepository: DBRepository,
    private val fcmTokenManager: FcmTokenManager,
    private val historyStore: ReportHistoryStore,
    // Lazy: the install report uses the API, whose 401 handling uses this class
    private val installSourceManager: dagger.Lazy<com.jigar.me.utils.install.InstallSourceManager>,
    @ApplicationContext private val context: Context,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** The Log out button: the server still knows this login, so it is told to stop sending pushes to this phone. */
    fun logOut() {
        // Must run before clearPref: captures the access token so the server can drop this device's push token
        fcmTokenManager.clearOnLogout()
        pref.clearPref()
        clearStudentData()
    }

    /** The login was refused by the server (401): the preferences are already cleared, the rest is cleared here. */
    fun finishExpiredLogin() {
        clearStudentData()
    }

    private fun clearStudentData() {
        // the progress sync's waits in memory; the next child's time on screen starts now (the old child's was sent or cleared)
        ProgressSyncManager.resetAfterLogout()
        AppUsageTracker.restartStretch()
        // the child's Sudoku in progress (kept apart from the preferences)
        try { SudokuStorage.clear(context) } catch (_: Throwable) { }
        scope.launch { dbRepository.deleteSetProgress() }
        // the History copy belongs to this student
        scope.launch { historyStore.clear() }
        try { Purchases.sharedInstance.logOut() } catch (_: Throwable) { }   // not configured yet / already anonymous
        // the new (anonymous) RevenueCat customer gets this install's id and answer, so a purchase before the next
        // start still counts for its install (sent after the usual short wait, when RevenueCat has the new id)
        try { installSourceManager.get().requestSync() } catch (_: Throwable) { }
    }

    companion object {
        /** Set by RemoteDataSource on a 401; Home finishes the log out and tells the user once. */
        const val KEY_SESSION_EXPIRED = "session_expired_pending"
    }
}
