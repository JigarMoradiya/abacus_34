package com.jigar.me

import com.jigar.me.utils.DeviceCountry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The country the app sends for the admin's push filters: Play Store country, then SIM, then network, then the phone's region.
 * A Play account without a country answers "ZZ" (unknown); that and the other placeholder codes must not stop the search.
 */
class DeviceCountryTest {
    @Test fun `the Play Store country comes first`() =
        assertEquals("IN", DeviceCountry.pick(listOf("IN", "US", "US", "GB")))

    @Test fun `ZZ from Play falls back to the SIM country`() =
        assertEquals("IN", DeviceCountry.pick(listOf("ZZ", "in", null, "US")))

    @Test fun `every placeholder code is skipped`() {
        for (code in listOf("AA", "QM", "QQ", "QZ", "XA", "XX", "XZ", "ZZ")) {
            assertEquals(code, "AE", DeviceCountry.pick(listOf(code, "ae")))
        }
    }

    @Test fun `Kosovo is a real country`() =
        assertEquals("XK", DeviceCountry.pick(listOf("XK", "RS")))

    @Test fun `codes that are not two letters are skipped`() =
        assertEquals("MX", DeviceCountry.pick(listOf("", "419", "IND", " mx ")))

    @Test fun `nothing known gives null`() =
        assertNull(DeviceCountry.pick(listOf(null, "ZZ", "", "001")))
}
