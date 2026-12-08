package com.jigar.me.data.pref

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.jigar.me.utils.AppConstants
import com.jigar.me.utils.Constants
import javax.inject.Inject
import com.jigar.me.utils.progress.RoundQueue
import com.jigar.me.utils.progress.WaitingProgress


class AppPreferencesHelper @Inject constructor(
    context: Context,
    @PreferenceInfo private val prefFileName: String
) : PreferencesHelper {
    companion object {
        private const val PREF_KEY_ACCESS_TOKEN = "PREF_KEY_ACCESS_TOKEN"
        private const val PREF_KEY_IS_USER_LOGGED_IN = "PREF_KEY_IS_USER_LOGGED_IN"
        private const val PREF_KEY_IS_USER_IN_FREE_TRIAL = "PREF_KEY_IS_USER_IN_FREE_TRIAL"
        private const val PREF_KEY_LOGIN_DATA = "PREF_KEY_LoginData"

        const val KEY_DEFAULT_TTS_VOICE = "KEY_DEFAULT_TTS_VOICE"
        const val DEFAULT_TTS_VOICE_VALUE = "en-in-x-end-network"
//        const val DEFAULT_TTS_VOICE_VALUE = "hi-in-x-hie-local"

        const val KEY_DEFAULT_TTS_LANGUAGE = "KEY_DEFAULT_TTS_LANGUAGE"
        const val DEFAULT_TTS_LANGUAGE_VALUE = "en_IN" // hi_IN, en_US

        const val KEY_DEFAULT_TTS_PITCH = "KEY_DEFAULT_TTS_PITCH"
        const val KEY_DEFAULT_TTS_SPEECH = "KEY_DEFAULT_TTS_SPEECH"
    }

    private val mPrefs: SharedPreferences =
        context.getSharedPreferences(prefFileName, Context.MODE_PRIVATE)


    override fun getCustomParam(paramName: String, defaultValue: String): String =
        mPrefs.getString(paramName, defaultValue).toString()

    override fun setCustomParam(paramName: String, paramValue: String) = mPrefs.edit {
        putString(paramName, paramValue)
    }

    override fun getCustomParamInt(paramName: String, defaultValue: Int): Int =
        mPrefs.getInt(paramName, defaultValue)

    override fun setCustomParamInt(paramName: String, paramValue: Int) = mPrefs.edit {
        putInt(paramName, paramValue)
    }

    override fun getCustomParamBoolean(paramName: String, defaultValue: Boolean): Boolean =
        mPrefs.getBoolean(paramName, defaultValue)

    override fun setCustomParamBoolean(paramName: String, paramValue: Boolean) = mPrefs.edit {
        putBoolean(paramName, paramValue)
    }

    override fun getCustomParamFloat(paramName: String, defaultValue: Float): Float =
        mPrefs.getFloat(paramName, defaultValue)

    override fun setCustomParamFloat(paramName: String, paramValue: Float) = mPrefs.edit {
        putFloat(paramName, paramValue)
    }

    override fun isUserLoggedIn(): Boolean = mPrefs.getBoolean(PREF_KEY_IS_USER_LOGGED_IN, false)

    override fun setUserLoggedIn(value: Boolean) = mPrefs.edit {
        putBoolean(PREF_KEY_IS_USER_LOGGED_IN, value)
    }
override fun getAccessToken(): String? = mPrefs.getString(PREF_KEY_ACCESS_TOKEN, null)

    override fun setAccessToken(accessToken: String?) = mPrefs.edit {
        putString(PREF_KEY_ACCESS_TOKEN, accessToken)
    }
    override fun getLoginData(): String? = mPrefs.getString(PREF_KEY_LOGIN_DATA, null)

    override fun setLoginData(data: String?) = mPrefs.edit {
        putString(PREF_KEY_LOGIN_DATA, data)
    }

    fun getDefaultTTSPitch(): Float {
        return getCustomParamFloat(KEY_DEFAULT_TTS_PITCH, 10f)
    }

    fun getDefaultTTSSpeed(): Float {
        return getCustomParamFloat(KEY_DEFAULT_TTS_SPEECH, 9f)
    }

    fun clearPref() {
        val lastSyncTime  = getCustomParam(Constants.last_sync_time, Constants.last_sync_default_time)
        val bgMusicVolume = getCustomParamInt(AppConstants.Settings.Setting_bg_music_volume, AppConstants.Settings.Setting_bg_music_volume_default)
        // The streak is the child's: cleared with the rest of the child's data (owner, 2026-12-05). At login the saved one
        // comes back from the server (ProgressSyncManager.restoreIfNeeded).
        // Notification UX state — device-level, preserve across logout
        val notifPermAsked     = getCustomParamBoolean(AppConstants.Notifications.permissionAsked, false)
        val notifSheetLastDate = getCustomParam(AppConstants.Notifications.sheetLastShownDate, "")
        // Review gate — device-level, preserve across logout (otherwise a
        // logout+login cycle wipes "already asked"/"already answered day 2"
        // while the active days come back from the server, re-firing both gates)
        val reviewNextMilestone = getCustomParamInt(AppConstants.Review.nextMilestoneDay, AppConstants.Review.milestones.first())
        val reviewLastAskDate   = getCustomParam(AppConstants.Review.lastAskDate, "")
        val reviewDay2Shown     = getCustomParamBoolean(AppConstants.Review.day2ReviewShown, false)
        // Timed Home offer window — device-level; otherwise logout+login would restart it
        val homeOfferStartedAt   = getCustomParam(AppConstants.HomeOffer.startedAt, "")
        val homeOfferStartedName = getCustomParam(AppConstants.HomeOffer.startedName, "")
        // Freemium time limit -- device-level; otherwise logout+login would restart or lift the free window
        val fmStartAt    = getCustomParam(AppConstants.Freemium.startAt, "")
        val fmGrand      = getCustomParamBoolean(AppConstants.Freemium.grandfathered, false)
        val fmRegistered = getCustomParamBoolean(AppConstants.Freemium.registered, false)
        val fmReminders  = getCustomParamInt(AppConstants.Freemium.remindersShown, 0)
        val fmEnded      = getCustomParamBoolean(AppConstants.Freemium.endedLogged, false)
        val fmDays       = getCustomParamInt(AppConstants.RemoteConfig.freemiumDays, 0)
        val fmCore       = getCustomParamInt(AppConstants.RemoteConfig.freeCoreAfterWindow, 2)
        val rpFirstSeen  = getCustomParam(AppConstants.Freemium.firstSeenAt, "")
        val rpShown      = getCustomParam(AppConstants.Freemium.returningShown, "")
        val rpLastPrompt = getCustomParam(AppConstants.Freemium.lastPromptDay, "")
        val rpLastPaywall = getCustomParam(AppConstants.Freemium.lastPaywallDay, "")
        val rpDays       = getCustomParam(AppConstants.RemoteConfig.returningPaywallDays, "")
        val pwOpenCount  = getCustomParamInt(AppConstants.Freemium.paywallOpenCount, 0)
        val billingDay   = getCustomParam(AppConstants.Freemium.billingIssueDay, "")
        val lifetimeMin  = getCustomParamInt(AppConstants.RemoteConfig.lifetimeMinPaywalls, 0)
        val onboardingSeen = getCustomParamBoolean("ab_onboarding_seen", false)   // the first-launch tutorial is shown once per device
        // Level 3 / Level 4 rounds still waiting: each carries its student and only that student's are ever sent, so they
        // wait for that child's next login instead of being lost (an expired login, or "Log out anyway" offline; owner
        // 2026-12-07). Same as the iPhone.
        val waitingRounds = getCustomParam(RoundQueue.KEY, "")
        // and the rest of what a child had not sent when their login expired (401): only that child's next login takes it
        val waitingProgress = getCustomParam(WaitingProgress.KEY, "")
        // the app version this phone last ran: device-level. Without it the next app start takes the phone for a very old
        // install and runs the 136 -> 137 update step, which clears everything again (the child logged in after a log out
        // was logged out at the next start; found 2026-12-07)
        val appVersionCode = getCustomParamInt(AppConstants.PREF_KEY_APP_VERSION_CODE, 0)
        mPrefs.edit { clear() }
        if (waitingRounds.isNotEmpty()) setCustomParam(RoundQueue.KEY, waitingRounds)
        if (waitingProgress.isNotEmpty()) setCustomParam(WaitingProgress.KEY, waitingProgress)
        if (appVersionCode > 0) setCustomParamInt(AppConstants.PREF_KEY_APP_VERSION_CODE, appVersionCode)
        setCustomParam(Constants.last_sync_time, lastSyncTime)
        setCustomParamInt(AppConstants.Settings.Setting_bg_music_volume, bgMusicVolume)
        setCustomParamBoolean(AppConstants.Notifications.permissionAsked, notifPermAsked)
        setCustomParam(AppConstants.Notifications.sheetLastShownDate, notifSheetLastDate)
        setCustomParamInt(AppConstants.Review.nextMilestoneDay, reviewNextMilestone)
        setCustomParam(AppConstants.Review.lastAskDate, reviewLastAskDate)
        setCustomParamBoolean(AppConstants.Review.day2ReviewShown, reviewDay2Shown)
        setCustomParam(AppConstants.HomeOffer.startedAt, homeOfferStartedAt)
        setCustomParam(AppConstants.HomeOffer.startedName, homeOfferStartedName)
        setCustomParam(AppConstants.Freemium.startAt, fmStartAt)
        setCustomParamBoolean(AppConstants.Freemium.grandfathered, fmGrand)
        setCustomParamBoolean(AppConstants.Freemium.registered, fmRegistered)
        setCustomParamInt(AppConstants.Freemium.remindersShown, fmReminders)
        setCustomParamBoolean(AppConstants.Freemium.endedLogged, fmEnded)
        setCustomParamInt(AppConstants.RemoteConfig.freemiumDays, fmDays)
        setCustomParamInt(AppConstants.RemoteConfig.freeCoreAfterWindow, fmCore)
        setCustomParam(AppConstants.Freemium.firstSeenAt, rpFirstSeen)
        setCustomParam(AppConstants.Freemium.returningShown, rpShown)
        setCustomParam(AppConstants.Freemium.lastPromptDay, rpLastPrompt)
        setCustomParam(AppConstants.Freemium.lastPaywallDay, rpLastPaywall)
        setCustomParam(AppConstants.RemoteConfig.returningPaywallDays, rpDays)
        setCustomParamInt(AppConstants.Freemium.paywallOpenCount, pwOpenCount)
        setCustomParam(AppConstants.Freemium.billingIssueDay, billingDay)
        setCustomParamInt(AppConstants.RemoteConfig.lifetimeMinPaywalls, lifetimeMin)
        setCustomParamBoolean("ab_onboarding_seen", onboardingSeen)
    }
}
