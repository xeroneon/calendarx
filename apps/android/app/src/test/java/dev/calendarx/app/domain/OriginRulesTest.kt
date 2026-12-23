package dev.calendarx.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OriginRulesTest {

    @Test
    fun addsHttpsWhenSchemeIsMissing() {
        assertEquals("https://calendar.example.com", OriginRules.normalize("calendar.example.com"))
        assertEquals("https://calendar.example.com", OriginRules.normalize("  calendar.example.com  "))
    }

    @Test
    fun keepsHttpAndPortForSelfHostedServer() {
        assertEquals("http://192.168.1.100:3101", OriginRules.normalize("http://192.168.1.100:3101"))
        assertEquals("https://localhost:3443", OriginRules.normalize("localhost:3443"))
        assertEquals("https://calendar.xeroneon.dev", OriginRules.normalize("https://calendar.xeroneon.dev"))
    }

    @Test
    fun stripsPathQueryAndTrailingSlashToOrigin() {
        assertEquals(
            "https://calendar.example.com",
            OriginRules.normalize("https://calendar.example.com/app?x=1#frag"),
        )
        assertEquals(
            "https://calendar.example.com:8443",
            OriginRules.normalize("https://calendar.example.com:8443/"),
        )
    }

    @Test
    fun rejectsBlankAndNonHttpEntries() {
        assertNull(OriginRules.normalize(""))
        assertNull(OriginRules.normalize("   "))
        assertNull(OriginRules.normalize("ftp://calendar.example.com"))
        assertNull(OriginRules.normalize("https://"))
        assertNull(OriginRules.normalize("not a url"))
    }

    @Test
    fun cleartextIsTrueOnlyForHttpOrigins() {
        assertTrue(OriginRules.isCleartext("http://192.168.1.100:3101"))
        assertFalse(OriginRules.isCleartext("https://calendar.example.com"))
        assertFalse(OriginRules.isCleartext("calendar.example.com"))
        assertFalse(OriginRules.isCleartext(""))
    }

    @Test
    fun healthProbeAcceptsOnlyTheCalendarxName() {
        assertNull(OriginRules.healthFailure("calendarx"))
        assertNull(OriginRules.healthFailure(" calendarx "))

        val other = OriginRules.healthFailure("radicale")
        assertNotNull(other)
        assertTrue(other!!.contains("radicale"))

        val missing = OriginRules.healthFailure(null)
        assertNotNull(missing)
        assertTrue(missing!!.contains("did not identify itself as CalendarX"))
    }
}
