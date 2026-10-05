package com.magec.runtime.plugins.tts

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class TtsSettingsTest {

    @Test
    fun `rate clamps to android range`() {
        assertEquals(0.1f, TtsSettings.clampRate(0.0f))
        assertEquals(0.1f, TtsSettings.clampRate(-3f))
        assertEquals(2.0f, TtsSettings.clampRate(9f))
        assertEquals(1.0f, TtsSettings.clampRate(1.0f))
    }

    @Test
    fun `pitch clamps to android range`() {
        assertEquals(0.5f, TtsSettings.clampPitch(0.0f))
        assertEquals(2.0f, TtsSettings.clampPitch(3f))
        assertEquals(1.2f, TtsSettings.clampPitch(1.2f))
    }

    @Test
    fun `parseFloat uses default for invalid input`() {
        assertEquals(1.0f, TtsSettings.parseFloat(null, 1.0f))
        assertEquals(1.0f, TtsSettings.parseFloat("", 1.0f))
        assertEquals(1.0f, TtsSettings.parseFloat("abc", 1.0f))
        assertEquals(0.8f, TtsSettings.parseFloat("0.8", 1.0f))
        assertEquals(1.5f, TtsSettings.parseFloat(" 1.5 ", 1.0f))
    }

    @Test
    fun `voice applies defaults and clamping`() {
        val voice = TtsSettings.voice(languageTag = null, rate = "5", pitch = "0.1")
        assertEquals("", voice.languageTag)
        assertEquals(2.0f, voice.rate)
        assertEquals(0.5f, voice.pitch)
    }

    @Test
    fun `voice overrides defaults when params are present`() {
        val voice = TtsSettings.voice(
            languageTag = "en-US",
            rate = "0.5",
            pitch = "1.8",
            defaultLanguageTag = "es-ES",
            defaultRate = 1.0f,
            defaultPitch = 1.0f,
        )
        assertEquals("en-US", voice.languageTag)
        assertEquals(0.5f, voice.rate)
        assertEquals(1.8f, voice.pitch)
    }

    @Test
    fun `blank language tag falls back to default`() {
        val voice = TtsSettings.voice(languageTag = "   ", rate = null, pitch = null, defaultLanguageTag = "es-ES")
        assertEquals("es-ES", voice.languageTag)
    }
}
