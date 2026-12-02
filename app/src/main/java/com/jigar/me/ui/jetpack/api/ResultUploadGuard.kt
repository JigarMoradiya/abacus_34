package com.jigar.me.ui.jetpack.api

import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Sends each result (Exam, Exercise, Custom Challenge, Abacus Practice) to the server once.
 * Extra taps on the last answer used to save the same result 2-4 times. Now the same result (same content) is not
 * sent again while it is being sent, nor for [SAVED_WINDOW_MS] after it was saved: that call is answered "saved".
 * A real new attempt always differs (other questions, answers or time), and no set is finished again within seconds.
 * Same rule as iOS ResultUploadGuard.
 */
object ResultUploadGuard {
    private const val SAVED_WINDOW_MS = 10_000L

    private val mutex = Mutex()
    private val sending = HashSet<String>()
    private val savedAt = HashMap<String, Long>()

    /** true: send it now (then call [finish]). false: the same result was just saved, do not send it again. */
    suspend fun begin(key: String): Boolean {
        while (true) {
            val decision: Boolean? = mutex.withLock {
                val now = System.currentTimeMillis()
                savedAt.entries.removeAll { now - it.value > SAVED_WINDOW_MS }
                when {
                    savedAt.containsKey(key) -> false
                    sending.contains(key) -> null          // the same result is on its way: wait for it
                    else -> { sending.add(key); true }
                }
            }
            if (decision != null) return decision
            delay(200)
        }
    }

    suspend fun finish(key: String, saved: Boolean) = mutex.withLock {
        sending.remove(key)
        if (saved) savedAt[key] = System.currentTimeMillis()
    }
}
