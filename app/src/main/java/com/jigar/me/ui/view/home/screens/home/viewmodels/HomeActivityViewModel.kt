package com.jigar.me.ui.view.home.screens.home.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jigar.me.data.model.dbtable.abacus_all_data.Set
import com.google.gson.Gson
import com.jigar.me.data.model.data.LoginData
import com.jigar.me.data.pref.AppPreferencesHelper
import com.jigar.me.ui.jetpack.core.repository.abacus_data.AbacusDataRepository
import com.jigar.me.ui.view.home.screens.home.interator.BackgroundMusicController
import com.jigar.me.ui.view.login.data.PostLoginHandler
import com.jigar.me.utils.AppConstants
import com.jigar.me.utils.CommonUtils
import com.jigar.me.utils.PurchaseRestore
import com.jigar.me.utils.RevenueCatHelper
import com.revenuecat.purchases.CacheFetchPolicy
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.awaitCustomerInfo
import com.revenuecat.purchases.awaitLogIn
import com.revenuecat.purchases.awaitSyncPurchases
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HomeActivityViewModel @Inject constructor(
    repository: AbacusDataRepository,
    @ApplicationContext private val context: Context,
    private val prefs: AppPreferencesHelper,
    private val postLoginHandler: PostLoginHandler,
    purchaseReports: com.jigar.me.utils.PurchaseReportQueue,
) : ViewModel() {

    private val _isPurchasedFlow = MutableStateFlow(CommonUtils.checkPurchaseForExerciseExamCCM(prefs))
    val isPurchasedFlow: StateFlow<Boolean> = _isPurchasedFlow.asStateFlow()

    init {
        purchaseReports.retryPending()   // purchase reports the server did not get yet (offline at purchase time)
        // React to ANY RC customer info update — covers app init, login, restore, and RC listener
        viewModelScope.launch {
            RevenueCatHelper.customerInfoFlow.collect { info ->
                if (info != null) {
                    _isPurchasedFlow.value = CommonUtils.checkPurchaseForExerciseExamCCM(prefs)
                }
            }
        }
        viewModelScope.launch {
            if (prefs.isUserLoggedIn()) {
                // Re-identify user in RC on every launch so purchases are correctly attributed
                val loginData = Gson().fromJson(prefs.getLoginData(), LoginData::class.java)
                loginData?.id?.let { userId ->
                    try { Purchases.sharedInstance.awaitLogIn(userId) } catch (_: Exception) {}
                }
                try { Purchases.sharedInstance.awaitSyncPurchases() } catch (_: Exception) {}
            }
            // Restore once per RevenueCat customer on this install (not at every launch): finds purchases tied to the Google account on this
            // device. Done only after it finished; a failed one is tried again at the next launch (see PurchaseRestore).
            PurchaseRestore.runAtLaunch(prefs)
            // Always ask RevenueCat's server at app start. The default policy hands back the copy kept on the phone, and this SDK counts the app
            // as "in background" while it starts, so that copy stays good for up to 25 hours: a plan granted (or taken back) in the RevenueCat
            // dashboard would not show until then. Offline, the kept copy is used.
            try { RevenueCatHelper.update(Purchases.sharedInstance.awaitCustomerInfo(CacheFetchPolicy.FETCH_CURRENT)) }
            catch (_: Exception) { try { RevenueCatHelper.update(Purchases.sharedInstance.awaitCustomerInfo()) } catch (_: Exception) {} }
        }
    }

    fun isPurchasedSelectedLevel(name: String) = CommonUtils.checkLevelIsPurchase(name, prefs)
    // Worked out again every time it is asked (Exercise / Exam / Custom Challenge read it when they open): the value kept from
    // app start does not know about a plan that was assigned by the admin after a credentials login.
    fun isPurchasedForModule(): Boolean { refreshPurchaseState(); return _isPurchasedFlow.value }
    fun refreshPurchaseState() { _isPurchasedFlow.value = CommonUtils.checkPurchaseForExerciseExamCCM(prefs) }
    fun isUserLoggedIn(): Boolean = prefs.isUserLoggedIn()

    val allSets: StateFlow<List<Set>> =
        repository.getAllSets()
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(5_000),
                emptyList()
            )

    private val bgController = BackgroundMusicController(context, prefs)

    // Home asks for these each time it is shown (also on every return from another screen): the admin plans once per app
    // start (a credentials login fetches them itself), the abacus data only while no such fetch is running
    private var reviewsFetched = false
    private var abacusFetch: kotlinx.coroutines.Job? = null

    fun fetchReviewsIfCredentialLogin() {
        if (reviewsFetched) return
        if (prefs.getCustomParamBoolean(AppConstants.IS_CREDENTIAL_LOGIN, false)) {
            reviewsFetched = true
            viewModelScope.launch {
                postLoginHandler.fetchAdminAssignPlan()
                // the plan is saved now: unlock the modules that read the premium state
                refreshPurchaseState()
            }
        }
    }

    fun fetchAbacusDataIfNeeded() {
        if (abacusFetch?.isActive == true) return
        abacusFetch = viewModelScope.launch { postLoginHandler.fetchAbacusDataSilently() }
    }

    fun updateMusicVolume(volume: Int) = bgController.updateVolume(volume)
    fun onResume() = bgController.playIfNeeded()
    fun onPause() = bgController.pause()

    override fun onCleared() {
        bgController.release()
    }
}
