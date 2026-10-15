package com.magec.runtime.plugins.text

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class TextOpsTest {

    @Test
    fun `trim upper lower`() {
        assertEquals("hola", TextOps.trim("  hola \n"))
        assertEquals("HOLA", TextOps.upper("hola"))
        assertEquals("hola", TextOps.lower("HOLA"))
    }

    @Test
    fun `after and before split at the first delimiter`() {
        // Piped watch URLs: "/watch?v=abcdef" -> id after "=".
        assertEquals("abcdef", TextOps.after("/watch?v=abcdef", "="))
        assertEquals("/watch?v", TextOps.before("/watch?v=abcdef", "="))
        assertEquals("", TextOps.after("no-delimiter", "="))
        assertEquals("", TextOps.before("no-delimiter", "="))
        assertEquals("", TextOps.after("abc", ""))
    }

    @Test
    fun `afterLast and beforeLast split at the last delimiter`() {
        assertEquals("c", TextOps.afterLast("a/b/c", "/"))
        assertEquals("a/b", TextOps.beforeLast("a/b/c", "/"))
    }

    @Test
    fun `replace and replaceRegex`() {
        assertEquals("a-b-c", TextOps.replace("a b c", " ", "-"))
        assertEquals("abc", TextOps.replace("abc", "", "-"))
        assertEquals("aXc", TextOps.replaceRegex("abc", "[b]", "X"))
    }

    @Test
    fun `substring clamps the range`() {
        assertEquals("ell", TextOps.substring("hello", 1, 4))
        assertEquals("llo", TextOps.substring("hello", 2))
        assertEquals("hello", TextOps.substring("hello", -5))
        assertEquals("hello", TextOps.substring("hello", 0, 99))
    }

    @Test
    fun `length contains startsWith endsWith matches isBlank`() {
        assertEquals(5, TextOps.length("hello"))
        assertTrue(TextOps.contains("hello", "ell"))
        assertFalse(TextOps.contains("hello", ""))
        assertTrue(TextOps.startsWith("https://x", "https://"))
        assertTrue(TextOps.endsWith("song.mp3", ".mp3"))
        assertTrue(TextOps.matches("abc123", "\\d+"))
        assertFalse(TextOps.matches("abc", "\\d+"))
        assertTrue(TextOps.isBlank("   "))
        assertFalse(TextOps.isBlank("x"))
    }

    @Test
    fun `orDefault picks the fallback on blank input`() {
        assertEquals("sin título", TextOps.orDefault("", "sin título"))
        assertEquals("sin título", TextOps.orDefault("   ", "sin título"))
        assertEquals("canción", TextOps.orDefault("canción", "sin título"))
    }

    @Test
    fun `extract returns the capture group`() {
        assertEquals("abc", TextOps.extract("id=abc&x=1", "id=([^&]+)"))
        assertEquals("abc", TextOps.extract("id=abc&x=1", "id=([^&]+)", group = 1))
        assertEquals("", TextOps.extract("nothing here", "id=([^&]+)"))
        // Whole match when the pattern has no groups.
        assertEquals("123", TextOps.extract("abc123", "\\d+"))
    }

    @Test
    fun `invalid regex fails loudly`() {
        assertThrows(IllegalArgumentException::class.java) {
            TextOps.matches("x", "(")
        }
    }

    @Test
    fun `url encoding uses percent escapes for spaces`() {
        assertEquals("paso%20doble", TextOps.urlEncode("paso doble"))
        assertEquals("a%26b%3Dc", TextOps.urlEncode("a&b=c"))
        assertEquals("paso doble", TextOps.urlDecode("paso%20doble"))
        assertEquals("a&b=c", TextOps.urlDecode("a%26b%3Dc"))
    }
}