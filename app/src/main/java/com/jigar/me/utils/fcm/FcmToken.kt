package com.jigar.me.utils.fcm

import android.util.Log
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/** This phone's Firebase push token, or null (no Google Play services, no network yet). Never throws. */
object FcmToken {
    private const val TAG = "FcmToken"

    suspend fun current(): String? = try {
        suspendCancellableCoroutine { continuation ->
            FirebaseMessaging.getInstance().token
                .addOnSuccessListener { continuation.resume(it?.takeIf { token -> token.isNotEmpty() }) }
                .addOnFailureListener {
                    Log.e(TAG, "token fetch failed", it)
                    continuation.resume(null)
                }
        }
    } catch (e: Exception) {
        Log.e(TAG, "token fetch failed", e)
        null
    }
}
