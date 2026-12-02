package com.jigar.me

import com.jigar.me.ui.jetpack.api.ResultUploadGuard
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** One result is sent once: extra calls with the same content are not sent again. */
class ResultUploadGuardTest {

    @Test
    fun sameResultAfterSaveIsNotSentAgain() = runBlocking {
        val key = "exam-a-" + System.nanoTime()
        assertTrue(ResultUploadGuard.begin(key))
        ResultUploadGuard.finish(key, saved = true)
        assertFalse(ResultUploadGuard.begin(key))
    }

    @Test
    fun failedUploadCanBeSentAgain() = runBlocking {
        val key = "exam-b-" + System.nanoTime()
        assertTrue(ResultUploadGuard.begin(key))
        ResultUploadGuard.finish(key, saved = false)
        assertTrue(ResultUploadGuard.begin(key))
        ResultUploadGuard.finish(key, saved = true)
    }

    @Test
    fun differentResultIsSent() = runBlocking {
        val a = "exam-c-" + System.nanoTime()
        assertTrue(ResultUploadGuard.begin(a))
        assertTrue(ResultUploadGuard.begin(a + "-other"))
        ResultUploadGuard.finish(a, saved = true)
        ResultUploadGuard.finish(a + "-other", saved = true)
    }

    @Test
    fun fourTapsWhileSendingSendOnce() = runBlocking {
        val key = "exam-d-" + System.nanoTime()
        assertTrue(ResultUploadGuard.begin(key))            // the first tap sends
        val extraTaps = (1..3).map { async { ResultUploadGuard.begin(key) } }
        delay(300)                                            // upload in progress
        ResultUploadGuard.finish(key, saved = true)
        assertEquals(listOf(false, false, false), extraTaps.map { it.await() })
    }
}
