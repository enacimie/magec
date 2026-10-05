package com.magec.runtime.plugins.tts

/**
 * Voz efectiva de una locución: idioma, velocidad y tono ya validados.
 */
data class TtsVoice(
    val languageTag: String,
    val rate: Float,
    val pitch: Float,
)

/**
 * Normalización de la configuración de voz. Lógica pura (testable en JVM);
 * el clamping evita valores fuera de rango que el TTS nativo ignora o
 * interpreta de forma sorprendente.
 */
object TtsSettings {

    /** Velocidad: 1.0 = normal. Rango aceptado por Android: 0.1–2.0. */
    fun clampRate(value: Float): Float = value.coerceIn(0.1f, 2.0f)

    /** Tono: 1.0 = normal. Rango aceptado por Android: 0.5–2.0. */
    fun clampPitch(value: Float): Float = value.coerceIn(0.5f, 2.0f)

    fun parseFloat(raw: String?, default: Float): Float =
        raw?.trim()?.toFloatOrNull() ?: default

    /**
     * Construye la voz a partir de los parámetros (config o acción),
     * aplicando defaults y clamping. El idioma debe ser una etiqueta BCP-47
     * ("es-ES", "en-US"); vacío = idioma del sistema.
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
