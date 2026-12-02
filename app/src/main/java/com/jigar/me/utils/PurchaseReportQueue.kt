package com.jigar.me.utils

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.jigar.me.data.model.data.PurchasedPlanCheckRequest
import com.jigar.me.data.pref.AppPreferencesHelper
import com.jigar.me.data.api.StudentApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Tells our server about a purchase (POST handle-existing-plan), outside any screen: the onboarding paywall closes right
 * after a purchase, and its view model's scope used to cancel the request. A report that fails (offline) is kept and sent
 * again when Home opens, for a week. Same as iOS PurchasedDataManager.
 */
@Singleton
class PurchaseReportQueue @Inject constructor(
    private val prefs: AppPreferencesHelper,
    private val api: StudentApi,
) {
    private data class Pending(val at: Long, val request: PurchasedPlanCheckRequest)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()

    fun report(request: PurchasedPlanCheckRequest) {
        scope.launch {
            mutex.withLock {
                if (!send(request)) save(load() + Pending(System.currentTimeMillis(), request))
            }
        }
    }

    /** Home opened: send the reports that failed before (kept again when they fail). */
    fun retryPending() {
        scope.launch {
            mutex.withLock {
                val now = System.currentTimeMillis()
                val list = load().filter { now - it.at < KEEP_FOR_MS }
                if (list.isEmpty()) { save(emptyList()); return@withLock }
                save(list.filterNot { send(it.request) })
            }
        }
    }

    private suspend fun send(request: PurchasedPlanCheckRequest): Boolean =
        runCatching { api.handleExistingPurchase(request).status == AppConstants.APIStatus.SUCCESS }.getOrDefault(false)

    private fun load(): List<Pending> = runCatching {
        Gson().fromJson<List<Pending>>(prefs.getCustomParam(KEY, ""), object : TypeToken<List<Pending>>() {}.type)
    }.getOrNull() ?: emptyList()

    private fun save(list: List<Pending>) = prefs.setCustomParam(KEY, if (list.isEmpty()) "" else Gson().toJson(list))

    private companion object {
        const val KEY = "pending_purchase_reports"
        const val KEEP_FOR_MS = 7 * 24 * 60 * 60 * 1000L
    }
}
