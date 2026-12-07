package com.jigar.me

import com.jigar.me.utils.DateTimeUtils
import com.jigar.me.utils.toDate
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The server's times ("2026-12-02T05:13:43.415Z") are read to the millisecond. The pattern had "sss" (seconds again) in
 * place of "SSS", so the milliseconds were added as seconds: Results cards showed up to 16 minutes late, in a mixed order.
 */
class ServerDateTest {
    private val savedAt = 1_796_188_423_415L   // 2026-12-02T05:13:43.415Z

    @Test fun `server time is read exactly`() = assertEquals(savedAt, "2026-12-02T05:13:43.415Z".toDate().time)

    @Test fun `the shared pattern reads milliseconds`() =
        assertEquals(savedAt, java.text.SimpleDateFormat(DateTimeUtils.yyyy_MM_dd_T_HH_mm_ss_sssz, java.util.Locale.US)
            .apply { timeZone = java.util.TimeZone.getTimeZone("UTC") }.parse("2026-12-02T05:13:43.415Z")!!.time)

    @Test fun `a time written and read back is the same`() {
        val format = java.text.SimpleDateFormat(DateTimeUtils.yyyy_MM_dd_T_HH_mm_ss_sssz, java.util.Locale.US)
            .apply { timeZone = java.util.TimeZone.getTimeZone("UTC") }
        assertEquals("2026-12-02T05:13:43.415Z", format.format(java.util.Date(savedAt)))
    }
}
