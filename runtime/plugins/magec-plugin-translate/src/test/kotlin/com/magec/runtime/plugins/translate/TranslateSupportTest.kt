package com.magec.runtime.plugins.translate

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class TranslateSupportTest {

    @Test
    fun `language codes reduce to the primary subtag`() {
        assertEquals("es", TranslateSupport.normalize("es"))
        assertEquals("es", TranslateSupport.normalize("ES"))
        assertEquals("es", TranslateSupport.normalize(" es-MX "))
        assertEquals("es", TranslateSupport.normalize("es_es"))
        assertEquals("zh", TranslateSupport.normalize("zh-Hans-CN"))
        assertEquals("pt", TranslateSupport.normalize("PT-br"))
    }

    @Test
    fun `unusable codes return null instead of guessing`() {
        assertNull(TranslateSupport.normalize(null))
        assertNull(TranslateSupport.normalize(""))
        assertNull(TranslateSupport.normalize("   "))
        assertNull(TranslateSupport.normalize("-"))
        assertNull(TranslateSupport.normalize("-ES"))
    }

    @Test
    fun `normalizeOrError explains the parameter`() {
        val ok = TranslateSupport.normalizeOrError("ES-MX", "from")
        assertTrue(ok.isSuccess)
        assertEquals("es", ok.getOrThrow())

        val bad = TranslateSupport.normalizeOrError(null, "to")
        assertTrue(bad.isFailure)
        assertTrue(bad.exceptionOrNull()!!.message!!.contains("'to'"))
    }

    @Test
    fun `text validation rejects empty and oversized input`() {
        assertEquals("hola", TranslateSupport.validateText("  hola  ").getOrThrow())
        assertTrue(TranslateSupport.validateText("").isFailure)
        assertTrue(TranslateSupport.validateText(null).isFailure)

        val long = "a".repeat(TranslateSupport.TEXT_MAX_LENGTH + 1)
        val result = TranslateSupport.validateText(long)
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()!!.message!!.contains("5000"))
    }

    @Test
    fun `same language is reported but not an error`() {
        assertTrue(TranslateSupport.sameLanguage("es", "es"))
        assertFalse(TranslateSupport.sameLanguage("es", "en"))
    }

    @Test
    fun `config normalizes languages and wifi flag`() {
        assertEquals(TranslateConfig(null, null, false), TranslateConfig.from(emptyMap()))
        assertEquals(
            TranslateConfig(from = "en", to = "es", wifiOnly = true),
            TranslateConfig.from(mapOf("from" to "EN-gb", "to" to "ES", "wifiOnly" to "true")),
        )
        assertEquals(
            TranslateConfig(from = null, to = null, wifiOnly = false),
            TranslateConfig.from(mapOf("from" to "", "wifiOnly" to "quizá")),
        )
    }
}
