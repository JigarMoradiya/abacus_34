package com.jigar.me.ui.view.home.screens.my_account.viewmodels

import androidx.lifecycle.viewModelScope
import com.google.gson.Gson
import com.jigar.me.data.model.data.Statistics
import com.jigar.me.data.pref.AppPreferencesHelper
import com.jigar.me.utils.WeeklySummaryManager
import com.jigar.me.data.repositories.DBRepository
import com.jigar.me.ui.jetpack.api.GetStatisticsUseCase
import com.jigar.me.ui.jetpack.core.StatefulViewModel
import com.jigar.me.utils.AppConstants
import com.jigar.me.utils.fcm.FcmTokenManager
import com.jigar.me.utils.progress.ProgressSyncManager
import com.jigar.me.data.local.ReportHistoryStore
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.awaitRestore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class MyAccountViewModel @Inject constructor(
    private val getStatistics: GetStatisticsUseCase,
    private val pref: AppPreferencesHelper,
    private val dbRepository: DBRepository,
    private val fcmTokenManager: FcmTokenManager,
    private val historyStore: ReportHistoryStore,
    private val localLogout: com.jigar.me.utils.LocalLogout,
) : StatefulViewModel<MyAccountUiState>() {

    override val TAG = "MyAccountViewModel"

    override fun getInitialState() = MyAccountUiState()

    init {
        val isLoggedIn = pref.isUserLoggedIn()
        val statisticsData = pref.getCustomParam(AppConstants.STATISTICS_DATA, "")
        if (isLoggedIn && statisticsData.isNotEmpty()) {
            val statistics = Gson().fromJson(statisticsData, Statistics::class.java)
            updateState_ {
                copy(
                    isLoggedIn = true,
                    statistics = statistics,
                    privacyPolicyUrl = pref.getCustomParam(AppConstants.RemoteConfig.privacyPolicyUrl, "")
                )
            }
        } else {
            updateState_ {
                copy(
                    isLoggedIn = isLoggedIn,
                    privacyPolicyUrl = pref.getCustomParam(AppConstants.RemoteConfig.privacyPolicyUrl, "")
                )
            }
        }
        updateState_ { copy(weeklyStats = WeeklySummaryManager.readStats(pref)) }
        if (isLoggedIn) getStatistics()
    }
    fun onLoginSuccess() {
        updateState_ { copy(isLoggedIn = true) }
        getStatistics()
        viewModelScope.launch { try { Purchases.sharedInstance.awaitRestore() } catch (_: Exception) {} }
    }

    fun logoutOpenClose(isShow : Boolean) {
        updateState_ {
            copy(isShowLogoutPopup = isShow)
        }
    }
    /**
     * The Log out button (after "Yes, I'm sure"): the child's progress still waiting is sent first, then the phone logs out
     * and clears the child's data. Not sent (no internet, server error): the parent chooses (Try again / Log out anyway).
     */
    fun logOutAfterSaving() {
        if (state().isSavingBeforeLogout) return   // a second tap
        updateState_ { copy(isShowLogoutPopup = false, isShowNotSavedPopup = false, isSavingBeforeLogout = true) }
        viewModelScope.launch {
            val saved = ProgressSyncManager.sendAllBeforeLogout()
            updateState_ { copy(isSavingBeforeLogout = false, isShowNotSavedPopup = !saved) }
            if (saved) logOutNow()
        }
    }

    /** "Progress not saved yet" closed: the parent stays logged in. */
    fun stayLoggedIn() {
        updateState_ { copy(isShowNotSavedPopup = false) }
    }

    /** Log out at once ("Log out anyway", or after a delete request). */
    fun logOutNow() {
        updateState_ { copy(isShowLogoutPopup = false, isShowNotSavedPopup = false) }
        // the same clean-up as an expired login (push token, preferences, set progress, History copy, RevenueCat)
        localLogout.logOut()
        updateState_ { copy(isLoggedOut = true) }
    }
    private fun getStatistics() = viewModelScope.launch {
        getStatistics(
            params = Unit,
            onStart = {  },
            onEachEmit = { statistics ->
                pref.setCustomParam(AppConstants.STATISTICS_DATA, Gson().toJson(statistics))
                updateState_ {
                    copy(statistics = statistics)
                }
            },
            onError = {
                onFailure(it)
            }
        ).catch {}.collect()
    }

    override fun onFailure(throwable: Throwable) {
        updateState_ {
            copy(error = localizeCommonFailure(throwable))
        }
    }
}