package com.magec.runtime.plugins.webviewplus

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class BrowserSupportTest {

    @Test
    fun `normalize adds https when the scheme is missing`() {
        assertEquals("https://example.com", BrowserSupport.normalizeUrl("example.com"))
        assertEquals("https://example.com/a?b=1", BrowserSupport.normalizeUrl(" example.com/a?b=1 "))
        assertEquals("http://example.com", BrowserSupport.normalizeUrl("http://example.com"))
        assertEquals("https://x", BrowserSupport.normalizeUrl("https://x"))
        assertEquals("file:///sdcard/a.html", BrowserSupport.normalizeUrl("file:///sdcard/a.html"))
        assertEquals("about:blank", BrowserSupport.normalizeUrl("about:blank"))
        assertNull(BrowserSupport.normalizeUrl(null))
        assertNull(BrowserSupport.normalizeUrl("   "))
    }

    @Test
    fun `host parsing ignores scheme, user, port and path`() {
        assertEquals("example.com", BrowserSupport.hostOf("https://example.com/a/b?c=1#d"))
        assertEquals("example.com", BrowserSupport.hostOf("http://user:pass@example.com:8080/x"))
        assertEquals("sub.example.com", BrowserSupport.hostOf("https://sub.example.com"))
        assertEquals("example.com", BrowserSupport.hostOf("EXAMPLE.com"))
        assertEquals("", BrowserSupport.hostOf("about:blank"))
    }

    @Test
    fun `host lists parse, dedupe and normalize`() {
        assertEquals(listOf("a.com", "b.com"), BrowserSupport.parseHosts(" A.com , b.com ,, a.com "))
        assertEquals(emptyList<String>(), BrowserSupport.parseHosts(null))
        assertEquals(emptyList<String>(), BrowserSupport.parseHosts("  ,  "))
    }

    @Test
    fun `blocked hosts match domain and subdomains, not lookalikes`() {
        val blocked = listOf("example.com", "tracker.net")
        assertTrue(BrowserSupport.isBlocked("https://example.com/ad.js", blocked))
        assertTrue(BrowserSupport.isBlocked("https://ads.example.com/x", blocked))
        assertTrue(BrowserSupport.isBlocked("http://deep.sub.example.com", blocked))
        assertFalse(BrowserSupport.isBlocked("https://notexample.com", blocked))
        assertFalse(BrowserSupport.isBlocked("https://example.com.evil.net", blocked))
        assertFalse(BrowserSupport.isBlocked("https://other.com", blocked))
        assertFalse(BrowserSupport.isBlocked("https://example.com", emptyList()))
    }

    @Test
    fun `wildcard prefix and trailing dots are accepted`() {
        assertTrue(BrowserSupport.isBlocked("https://ads.x.com", listOf("*.x.com")))
        assertTrue(BrowserSupport.isBlocked("https://x.com", listOf("x.com.")))
        assertFalse(BrowserSupport.isBlocked("https://x.com", listOf("y.com")))
    }

    @Test
    fun `config parses booleans, agent and hosts`() {
        assertEquals(BrowserConfig(), BrowserConfig.from(emptyMap()))
        val config = BrowserConfig.from(
            mapOf(
                "jsEnabled" to "false",
                "domStorage" to "false",
                "zoom" to "false",
                "autoplay" to "true",
                "openExternalLinks" to "true",
                "userAgent" to " MagecBot/1.0 ",
                "blockHosts" to "a.com, b.com",
            )
        )
        assertEquals(
            BrowserConfig(
                jsEnabled = false,
                domStorage = false,
                zoom = false,
                autoplay = true,
                openExternalLinks = true,
                userAgent = "MagecBot/1.0",
                blockedHosts = listOf("a.com", "b.com"),
            ),
            config,
        )
        assertEquals(
            BrowserConfig(),
            BrowserConfig.from(mapOf("jsEnabled" to "quizá", "blockHosts" to "  ")),
        )
    }
}
