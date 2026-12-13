package com.magec.runtime.plugins.tts

/**
 * Effective voice of an utterance: language, speed and pitch already validated.
 */
data class TtsVoice(
    val languageTag: String,
    val rate: Float,
    val pitch: Float,
)

/**
 * Voice configuration normalization. Pure logic (JVM-testable);
 * clamping avoids out-of-range values that the native TTS ignores or
 * interpreta de forma sorprendente.
 */
object TtsSettings {

    /** Speed: 1.0 = normal. Range accepted by Android: 0.1-2.0. */
    fun clampRate(value: Float): Float = value.coerceIn(0.1f, 2.0f)

    /** Pitch: 1.0 = normal. Range accepted by Android: 0.5-2.0. */
    fun clampPitch(value: Float): Float = value.coerceIn(0.5f, 2.0f)

    fun parseFloat(raw: String?, default: Float): Float =
        raw?.trim()?.toFloatOrNull() ?: default

    /**
     * Builds the voice from the parameters (config or action),
     * applying defaults and clamping. The language must be a BCP-47 tag
     * ("es-ES", "en-US"); empty = system language.
     */
    fun voice(
        languageTag: String?,
        rate: String?,
        pitch: String?,
        defaultLanguageTag: String = "",
        defaultRate: Float = 1.0f,
        defaultPitch: Float = 1.0f,
    ): TtsVoice = TtsVoice(
        languageTag = languageTag?.trim().orEmpty().ifBlank { defaultLanguageTag },
        rate = clampRate(parseFloat(rate, defaultRate)),
        pitch = clampPitch(parseFloat(pitch, defaultPitch)),
    )
}
