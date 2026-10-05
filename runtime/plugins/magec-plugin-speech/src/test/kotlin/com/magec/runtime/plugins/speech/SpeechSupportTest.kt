package com.magec.runtime.plugins.speech

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SpeechSupportTest {

    @Test
    fun `short language codes expand to a full tag`() {
        assertEquals("es-ES", SpeechSupport.normalizeLanguage("es", "en-US"))
        assertEquals("en-US", SpeechSupport.normalizeLanguage("en", "es-ES"))
        assertEquals("pt-BR", SpeechSupport.normalizeLanguage("pt", "es-ES"))
        assertEquals("ca-ES", SpeechSupport.normalizeLanguage("ca", "es-ES"))
    }

    @Test
    fun `full tags are canonicalized and blanks fall back`() {
        assertEquals("es-MX", SpeechSupport.normalizeLanguage("es-MX", "en-US"))
        assertEquals("en-GB", SpeechSupport.normalizeLanguage(" EN-GB ", "es-ES"))
        assertEquals("en-GB", SpeechSupport.normalizeLanguage("en-gb", "es-ES"))
        assertEquals("zh-Hans-CN", SpeechSupport.normalizeLanguage("zh-hans-cn", "es-ES"))
        assertEquals("en-US", SpeechSupport.normalizeLanguage(null, "en-US"))
        assertEquals("en-US", SpeechSupport.normalizeLanguage("   ", "en-US"))
        // Lengua desconocida: se pasa tal cual (el servicio decide).
        assertEquals("cy", SpeechSupport.normalizeLanguage("cy", "en-US"))
    }

    @Test
    fun `error codes become readable messages`() {
        assertTrue(SpeechSupport.describeError(SpeechSupport.ERROR_NO_MATCH).contains("No se ha reconocido"))
        assertTrue(SpeechSupport.describeError(SpeechSupport.ERROR_SPEECH_TIMEOUT).contains("No se ha detectado voz"))
        assertTrue(SpeechSupport.describeError(SpeechSupport.ERROR_INSUFFICIENT_PERMISSIONS).contains("RECORD_AUDIO"))
        assertTrue(SpeechSupport.describeError(SpeechSupport.ERROR_NETWORK).contains("red"))
        assertTrue(SpeechSupport.describeError(SpeechSupport.ERROR_LANGUAGE_NOT_SUPPORTED).contains("Idioma"))
        assertTrue(SpeechSupport.describeError(999).contains("999"), "unknown codes keep their number")
    }

    @Test
    fun `best result picks the most confident candidate`() {
        val outcome = SpeechSupport.bestResult(
            texts = listOf("hola mundo", "ola mundo", "hola"),
            confidences = listOf(0.42f, 0.91f, 0.10f),
        )
        assertEquals("ola mundo", outcome?.text)
        assertEquals(0.91f, outcome?.confidence)
        assertEquals(listOf("hola mundo", "ola mundo", "hola"), outcome?.alternatives)
    }

    @Test
    fun `best result falls back to the first candidate without confidences`() {
        val outcome = SpeechSupport.bestResult(texts = listOf("primera", "segunda"), confidences = null)
        assertEquals("primera", outcome?.text)
        assertNull(outcome?.confidence)

        val empty = SpeechSupport.bestResult(texts = listOf("primera"), confidences = emptyList())
        assertEquals("primera", empty?.text, "a confidence list of another size is ignored")
        assertNull(empty?.confidence)
    }

    @Test
    fun `blank candidates produce no outcome`() {
        assertNull(SpeechSupport.bestResult(null, null))
        assertNull(SpeechSupport.bestResult(emptyList(), emptyList()))
        assertNull(SpeechSupport.bestResult(listOf("  ", ""), listOf(0.9f, 0.8f)))
    }

    @Test
    fun `zero confidence is reported as unknown`() {
        val outcome = SpeechSupport.bestResult(listOf("texto"), listOf(0f))
        assertEquals("texto", outcome?.text)
        assertNull(outcome?.confidence, "0.0 means 'service did not score this'")
        assertEquals("", SpeechSupport.formatConfidence(outcome?.confidence))
        assertEquals("87 %", SpeechSupport.formatConfidence(0.87f))
    }

    @Test
    fun `config clamps and normalizes`() {
        val config = SpeechConfig.from(mapOf("language" to "es", "maxResults" to "3", "partialResults" to "false", "prompt" to " Di algo "))
        assertEquals("es-ES", config.language)
        assertEquals(3, config.maxResults)
        assertFalse(config.partialResults)
        assertEquals("Di algo", config.prompt)

        val defaults = SpeechConfig.from(emptyMap())
        assertEquals("es-ES", defaults.language)
        assertEquals(5, defaults.maxResults)
        assertTrue(defaults.partialResults)

        val extreme = SpeechConfig.from(mapOf("maxResults" to "999", "language" to ""))
        assertEquals(SpeechConfig.MAX_RESULTS_RANGE.last, extreme.maxResults)
        assertEquals("es-ES", extreme.language)
    }
}
