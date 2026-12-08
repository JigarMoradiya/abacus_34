package com.jigar.me.utils

import android.content.Context
import com.jigar.me.BuildConfig
import com.jigar.me.data.pref.AppPreferencesHelper


object VersionUpdation {
    lateinit var prefManager : AppPreferencesHelper
    fun init(context: Context) {
        prefManager = AppPreferencesHelper(context, AppConstants.PREF_NAME)
        val versionCode = BuildConfig.VERSION_CODE
        val previousVersionCode = prefManager.getCustomParamInt(AppConstants.PREF_KEY_APP_VERSION_CODE,136)
        if (previousVersionCode > 0){
            if (versionCode != previousVersionCode){
                for (i in previousVersionCode until versionCode){
                    updateMigration((i.toString()+"_"+(i+1).toString()),context)
                }
                prefManager.setCustomParamInt(AppConstants.PREF_KEY_APP_VERSION_CODE,versionCode)
            }
        }else{
            prefManager.setCustomParamInt(AppConstants.PREF_KEY_APP_VERSION_CODE,versionCode)
        }

    }

    private fun updateMigration(versionMigration: String,context: Context) {
        if (versionMigration == "136_137"){
            val oldDB = context.getDatabasePath(AppConstants.DB_NAME)
            val oldDbExists = oldDB.exists()
            val newDbExists = try { context.getDatabasePath(AppConstants.DB_NAME_NEW).exists() } catch (e: Exception) { false }
            if (oldDbExists){
                oldDB.delete()
            }
            if (clearsSettings(versionMigration, oldDbExists, newDbExists)) prefManager.clearPref()
        }
    }

    /**
     * Only the 136 -> 137 step clears the settings, and not for a phone that is clearly a new install: its new database is
     * there and the very old one is gone. Such a phone only lost the saved version number (16.0.8: a log out dropped it and
     * the child logged in again before the app was closed); clearing it would log the child out again. Every other case
     * is cleared exactly as before.
     */
    fun clearsSettings(versionMigration: String, oldDbExists: Boolean, newDbExists: Boolean): Boolean =
        versionMigration == "136_137" && (oldDbExists || !newDbExists)

}