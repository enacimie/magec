package com.magec.runtime.plugins.i18n

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class I18nSupportTest {

    @Test
    fun `language list parses, normalizes and dedupes`() {
        assertEquals(listOf("es", "en", "fr"), I18nSupport.parseLanguages(" es, EN , fr "))
        assertEquals(listOf("es"), I18nSupport.parseLanguages("es, ES, es-"))
        assertEquals(emptyList<String>(), I18nSupport.parseLanguages(null))
        assertEquals(emptyList<String>(), I18nSupport.parseLanguages("  ,  "))
    }

    @Test
    fun `tags are canonicalized`() {
        assertEquals("es", I18nSupport.normalize("ES"))
        assertEquals("es-MX", I18nSupport.normalize("es_mx"))
        assertEquals("en-GB", I18nSupport.normalize("en-gb"))
        assertEquals("zh-Hans-CN", I18nSupport.normalize("zh-hans-cn"))
    }

    @Test
    fun `unusable tags return null`() {
        assertNull(I18nSupport.normalize(null))
        assertNull(I18nSupport.normalize(""))
        assertNull(I18nSupport.normalize("   "))
        assertNull(I18nSupport.normalize("12"))
        assertNull(I18nSupport.normalize("español"))
    }

    @Test
    fun `support matches exact tags and base languages`() {
        val supported = listOf("es", "en")
        assertTrue(I18nSupport.isSupported("es", supported))
        assertTrue(I18nSupport.isSupported("ES", supported))
        assertTrue(I18nSupport.isSupported("es-MX", supported), "regional variant of a supported base")
        assertFalse(I18nSupport.isSupported("fr", supported))
        assertTrue(I18nSupport.isSupported("fr", emptyList()), "empty config accepts everything")
    }

    @Test
    fun `config parses languages from app yaml`() {
        assertEquals(
            I18nConfig(languages = listOf("es", "en")),
            I18nConfig.from(mapOf("languages" to "es, en")),
        )
        assertEquals(I18nConfig(), I18nConfig.from(emptyMap()))
    }
}
