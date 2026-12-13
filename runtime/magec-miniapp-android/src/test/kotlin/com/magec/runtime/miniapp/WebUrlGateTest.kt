package com.magec.runtime.miniapp

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Puerta de esquemas del WebView (L1): solo http(s) entra, con o sin
 * `://`, in any capitalization and with surrounding whitespace. The same
 * puerta decide la carga inicial y `shouldOverrideUrlLoading` (la
 * navegación interna no escapa a otros esquemas).
 */
class WebUrlGateTest {

    @Test
    fun `http and https are allowed`() {
        listOf(
            "http://example.com",
            "https://example.com/x?q=1",
            "HTTPS://EXAMPLE.COM",
            "  https://example.com  ",
        ).forEach { url ->
            assertTrue(isWebUrlAllowed(url), "must allow: $url")
        }
    }

    @Test
    fun `anything else is blocked`() {
        listOf(
            "file:///etc/passwd",
            "FILE:///etc/passwd",
            "javascript:alert(1)",
            "intent://scan/#Intent;scheme=zxing;end",
            "data:text/html,<h1>x</h1>",
            "content://media/external/images/1",
            "about:blank",
            "notaurl",
            "",
        ).forEach { url ->
            assertFalse(isWebUrlAllowed(url), "must block: $url")
        }
    }
}
