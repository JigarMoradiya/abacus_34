package com.jigar.me.utils.install

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.core.content.edit
import com.android.installreferrer.api.InstallReferrerClient
import com.android.installreferrer.api.InstallReferrerStateListener
import com.google.gson.Gson
import com.jigar.me.BuildConfig
import com.jigar.me.data.model.data.InstallRequest
import com.jigar.me.data.model.data.LoginData
import com.jigar.me.data.pref.AppPreferencesHelper
import com.jigar.me.data.repositories.StudentApiRepository
import com.jigar.me.utils.AppConstants
import com.jigar.me.utils.CommonUtils
import com.jigar.me.utils.DeviceCountry
import com.jigar.me.utils.LanguageManager
import com.jigar.me.utils.Resource
import com.jigar.me.utils.RevenueCatHelper
import com.jigar.me.utils.StreakManager
import com.jigar.me.utils.fcm.FcmToken
import com.revenuecat.purchases.Purchases
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Where this install came from, for the admin's Ads table (2026-12-15). On the first open the app makes a random install id
 * and reads the Play Store link's tag once (Play Install Referrer: no ad id, allowed for kids' apps). It sends them to the
 * server as a guest (login is optional) and again after a login (links the student), and puts them on the RevenueCat
 * customer so a purchase is counted per ad even without a login. A new install without an ad tag also gets the parent's
 * answer to "How did you find us?" (Home asks it once).
 *
 * Kept in its own settings file: a log out clears the app's settings, and must not make this phone a "new install".
 * Every call is fire-and-forget and never throws. Same as the iPhone's InstallSource.
 */
@Singleton
class InstallSourceManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val apiRepository: StudentApiRepository,
    private val prefs: AppPreferencesHelper,
) {
    private val store: SharedPreferences = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()
    private var pending: Job? = null

    /** Once from MyApplication (after RevenueCat is configured). */
    fun start() {
        try {
            if (store.getString(KEY_ID, null).isNullOrEmpty()) {
                store.edit {
                    putString(KEY_ID, UUID.randomUUID().toString())
                    // a phone that already had the app (an update) is not a new install: it is never asked
                    putBoolean(KEY_FRESH, isFirstVersionInstalled())
                }
            }
            if (!store.getBoolean(KEY_REFERRER_DONE, false)) readReferrer() else requestSync()
            // paid status is in the report (guests' push filter): send again when free / paid really flips
            scope.launch {
                RevenueCatHelper.customerInfoFlow
                    .map { CommonUtils.checkPurchaseForExerciseExamCCM(prefs) }
                    .distinctUntilChanged()
                    .collect { requestSync() }
            }
        } catch (e: Throwable) {
            // e.g. a phone that does not let the app reach the Play Store's service: what is known is still sent
            Log.e(TAG, "start failed", e)
            requestSync()
        }
    }

    /**
     * Asks for a send in [SYNC_DELAY_MS] (app start, Home in front, the tag read, a login, the parent's answer, a new push token,
     * paid status flips); asks meanwhile join it.
     */
    fun requestSync() {
        synchronized(this) {
            pending?.cancel()
            pending = scope.launch {
                delay(SYNC_DELAY_MS)
                syncNow()
            }
        }
    }

    /** Home opened (once per Home screen made): "How did you find us?" waits for a later open than the very first one. */
    fun noteHomeOpen() = store.edit { putInt(KEY_HOME_OPENS, store.getInt(KEY_HOME_OPENS, 0) + 1) }

    /** Ask now? Once, on a new install whose link had no ad tag, from the second Home open on. */
    fun shouldAskFoundVia(): Boolean {
        if (store.getBoolean(KEY_ASK_DONE, false) || !store.getBoolean(KEY_FRESH, false)) return false
        val opens = store.getInt(KEY_HOME_OPENS, 0)
        // the Play Store's answer is normally there at once; if it never comes, ask anyway from the 4th open
        if (!store.getBoolean(KEY_REFERRER_DONE, false) && opens < 4) return false
        return opens >= 2 && InstallTag.asksFoundVia(freshInstall = true, tag = InstallTag.parse(store.getString(KEY_REFERRER, null)))
    }

    /** Home took the question (stamped at once: closing the app mid-question never asks again). */
    fun onFoundViaShown() = store.edit { putBoolean(KEY_ASK_DONE, true) }

    /** The parent's answer (one of [FOUND_VIA]); Skip sends nothing. */
    fun answerFoundVia(answer: String) {
        if (answer !in FOUND_VIA) return
        store.edit { putString(KEY_FOUND_VIA, answer) }
        requestSync()
    }

    private fun readReferrer() {
        val client = InstallReferrerClient.newBuilder(context).build()
        client.startConnection(object : InstallReferrerStateListener {
            override fun onInstallReferrerSetupFinished(code: Int) {
                when (code) {
                    InstallReferrerClient.InstallReferrerResponse.OK -> {
                        val raw = try { client.installReferrer?.installReferrer } catch (e: Throwable) { null }
                        store.edit { putString(KEY_REFERRER, raw?.take(1000)); putBoolean(KEY_REFERRER_DONE, true) }
                    }
                    // not from the Play Store / an old Play app: there is no tag to wait for
                    InstallReferrerClient.InstallReferrerResponse.FEATURE_NOT_SUPPORTED,
                    InstallReferrerClient.InstallReferrerResponse.DEVELOPER_ERROR,
                    InstallReferrerClient.InstallReferrerResponse.PERMISSION_ERROR ->
                        store.edit { putBoolean(KEY_REFERRER_DONE, true) }
                    // the Play Store is busy: read again at the next start (the install is sent meanwhile; the server keeps a later tag)
                    else -> Unit
                }
                try { client.endConnection() } catch (_: Throwable) { }
                requestSync()
            }

            // the Play Store dropped the connection: read again at the next start; what is known is sent now
            override fun onInstallReferrerServiceDisconnected() {
                try { client.endConnection() } catch (_: Throwable) { }
                requestSync()
            }
        })
    }

    private suspend fun syncNow() {
        val installId = store.getString(KEY_ID, null) ?: return
        val loggedIn = prefs.isUserLoggedIn() && !prefs.getAccessToken().isNullOrEmpty()
        val referrer = store.getString(KEY_REFERRER, null)?.takeIf { it.isNotBlank() }
        val foundVia = store.getString(KEY_FOUND_VIA, null)
        val rcUserId = try { Purchases.sharedInstance.appUserID } catch (_: Throwable) { null }
        val fcmToken = FcmToken.current()
        val premium = CommonUtils.checkPurchaseForExerciseExamCCM(prefs)
        val request = InstallRequest(
            install_id = installId,
            referrer = referrer,
            found_via = foundVia,
            rc_user_id = rcUserId,
            app_version = BuildConfig.VERSION_NAME,
            country = DeviceCountry.code(context),
            language = LanguageManager.currentTag(),
            installed_at = firstInstallTime()?.let { InstallTag.isoUtc(it) },
            fcm_token = fcmToken,
            is_premium = premium,
        )
        // sent again only when something changed (a login, another RevenueCat id, the answer, an update, the push token, paid
        // status) and once a day (the server's "last opened" for guests)
        val key = InstallSync.key(
            day = StreakManager.today(), loggedIn = loggedIn, studentId = studentId(), referrer = referrer, foundVia = foundVia,
            rcUserId = rcUserId, appVersion = request.app_version, country = request.country, language = request.language,
            fcmToken = fcmToken, premium = premium,
        )
        mutex.withLock {
            if (store.getString(KEY_LAST_SENT, "") == key) return@withLock
            tagRevenueCat(installId, InstallTag.parse(referrer), foundVia)
            if (send(request, loggedIn)) store.edit { putString(KEY_LAST_SENT, key) }
        }
    }

    // RevenueCat sends these with every purchase to our server's webhook: the purchase finds its install (and its ad) by them
    private fun tagRevenueCat(installId: String, tag: InstallTag, foundVia: String?) {
        try {
            val purchases = Purchases.sharedInstance
            purchases.setAttributes(mapOf("install_id" to installId, "found_via" to foundVia))
            if (tag.isAd) {
                purchases.setMediaSource(tag.source)
                purchases.setCampaign(tag.campaign)
            }
        } catch (e: Throwable) {
            Log.e(TAG, "RevenueCat attributes failed", e)
        }
    }

    private suspend fun send(request: InstallRequest, loggedIn: Boolean): Boolean = try {
        val response = apiRepository.saveInstall(request, loggedIn)
        response is Resource.Success && response.value.status == AppConstants.APIStatus.SUCCESS
    } catch (e: Exception) {
        Log.e(TAG, "install send failed", e)
        false
    }

    private fun packageInfo() = try { context.packageManager.getPackageInfo(context.packageName, 0) } catch (_: Throwable) { null }

    private fun firstInstallTime(): Long? = packageInfo()?.firstInstallTime?.takeIf { it > 0 }

    // never updated since it was installed = this version was the first on the phone
    private fun isFirstVersionInstalled(): Boolean = packageInfo()?.let { it.firstInstallTime == it.lastUpdateTime } ?: false

    private fun studentId(): String = try {
        Gson().fromJson(prefs.getLoginData(), LoginData::class.java)?.id.orEmpty()
    } catch (_: Exception) {
        ""
    }

    companion object {
        /** The answers to "How did you find us?" (the same ids on the iPhone and the server). */
        val FOUND_VIA = listOf("youtube", "instagram", "facebook", "google", "friend", "school", "other")

        private const val TAG = "InstallSource"
        private const val FILE = "install_source"
        private const val KEY_ID = "install_id"
        private const val KEY_FRESH = "fresh_install"
        private const val KEY_REFERRER = "referrer"
        private const val KEY_REFERRER_DONE = "referrer_done"
        private const val KEY_FOUND_VIA = "found_via"
        private const val KEY_ASK_DONE = "found_via_asked"
        private const val KEY_HOME_OPENS = "home_opens"
        private const val KEY_LAST_SENT = "last_sent"
        private const val SYNC_DELAY_MS = 3_000L
    }
}
