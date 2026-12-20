package com.ynews.client.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TimeFormatterTest {

    private val now = 1_700_000_000L

    @Test
    fun `formats all relative time buckets accurately`() {
        assertEquals("", TimeFormatter.formatRelativeTime(0L, now))
        assertEquals("just now", TimeFormatter.formatRelativeTime(now - 10, now))
        assertEquals("just now", TimeFormatter.formatRelativeTime(now + 30, now))
        assertEquals("5m", TimeFormatter.formatRelativeTime(now - 5 * 60, now))
        assertEquals("3h", TimeFormatter.formatRelativeTime(now - 3 * 3_600, now))
        assertEquals("2d", TimeFormatter.formatRelativeTime(now - 2 * 86_400, now))
        assertEquals("4mo", TimeFormatter.formatRelativeTime(now - 4 * 2_592_000, now))
        assertEquals("2y", TimeFormatter.formatRelativeTime(now - 2 * 31_536_000, now))
    }

    @Test
    fun `extracts domain and strips www prefix`() {
        assertEquals("example.com", TimeFormatter.extractDomain("https://www.example.com/path?a=1"))
        assertEquals("news.ycombinator.com", TimeFormatter.extractDomain("https://NEWS.YCOMBINATOR.COM:443/item"))
        assertEquals("github.com", TimeFormatter.extractDomain("http://github.com/owner/repo"))
    }

    @Test
    fun `returns null for blank or invalid urls`() {
        assertNull(TimeFormatter.extractDomain(null))
        assertNull(TimeFormatter.extractDomain(""))
        assertNull(TimeFormatter.extractDomain("   "))
        assertNull(TimeFormatter.extractDomain("not a valid url"))
        assertNull(TimeFormatter.extractDomain("mailto:user@example.com"))
    }
}
