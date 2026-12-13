package com.magec.runtime.plugins.speech

import java.util.Locale

/**
 * Pure speech-recognition logic: language normalization, choice
 * of the best result and translation of error codes into readable messages.
 *
 * Sin dependencias de Android para poder probarla en JVM.
 */
object SpeechSupport {

    /**
     * Códigos de error de `android.speech.SpeechRecognizer`. Se replican aquí
     * (they are stable public constants since API 3/31) to keep this
     * fichero testeable en JVM.
     */
    const val ERROR_NETWORK_TIMEOUT = 1
    const val ERROR_NETWORK = 2
    const val ERROR_AUDIO = 3
    const val ERROR_SERVER = 4
    const val ERROR_CLIENT = 5
    const val ERROR_SPEECH_TIMEOUT = 6
    const val ERROR_NO_MATCH = 7
    const val ERROR_RECOGNIZER_BUSY = 8
    const val ERROR_INSUFFICIENT_PERMISSIONS = 9
    const val ERROR_TOO_MANY_REQUESTS = 10
    const val ERROR_SERVER_DISCONNECTED = 11
    const val ERROR_LANGUAGE_NOT_SUPPORTED = 12
    const val ERROR_CANNOT_LISTEN_TO_DOWNLOAD_EVENTS = 13

    /** Default language regions for when app.yaml only gives the language. */
    private val LANGUAGE_DEFAULTS = mapOf(
        "es" to "es-ES",
        "en" to "en-US",
        "pt" to "pt-BR",
        "fr" to "fr-FR",
        "de" to "de-DE",
        "it" to "it-IT",
        "ca" to "ca-ES",
        "gl" to "gl-ES",
        "eu" to "eu-ES",
        "nl" to "nl-NL",
        "pl" to "pl-PL",
        "ru" to "ru-RU",
        "ar" to "ar-SA",
        "zh" to "zh-CN",
        "ja" to "ja-JP",
        "ko" to "ko-KR",
    )

    /**
     * `es` -> `es-ES`; already-complete tags are canonicalized
     * (`EN-gb` → `en-GB`, `zh-hans-cn` → `zh-Hans-CN`) para que la forma
     * written in app.yaml does not depend on capitalization.
     */
    fun normalizeLanguage(tag: String?, fallback: String): String {
        val trimmed = tag?.trim().orEmpty()
        if (trimmed.isEmpty()) return fallback
        if (trimmed.contains("-")) return canonicalizeTag(trimmed)
        return LANGUAGE_DEFAULTS[trimmed.lowercase(Locale.US)] ?: trimmed
    }

    /**
     * BCP 47 in canonical form: language lowercase, script in
     * title case, region and variants uppercase.
     */
    private fun canonicalizeTag(tag: String): String =
        tag.split("-").mapIndexed { index, part ->
            when {
                index == 0 -> part.lowercase(Locale.US)
                part.length == 4 && part.all { it.isLetter() } ->
                    part.lowercase(Locale.US).replaceFirstChar { it.uppercase() }
                else -> part.uppercase(Locale.US)
            }
        }.joinToString("-")

    /** Mensaje de error legible para un código de `SpeechRecognizer`. */
    fun describeError(code: Int): String = when (code) {
        ERROR_NETWORK_TIMEOUT -> "Tiempo de espera agotado con el servicio de voz (red)"
        ERROR_NETWORK -> "Fallo de red al contactar con el servicio de voz"
        ERROR_AUDIO -> "Error al grabar el audio"
        ERROR_SERVER -> "El servicio de voz devolvió un error"
        ERROR_CLIENT -> "Error del cliente de reconocimiento"
        ERROR_SPEECH_TIMEOUT -> "No se ha detectado voz"
        ERROR_NO_MATCH -> "No se ha reconocido nada"
        ERROR_RECOGNIZER_BUSY -> "El reconocedor está ocupado con otra petición"
        ERROR_INSUFFICIENT_PERMISSIONS -> "Falta el permiso de micrófono (RECORD_AUDIO)"
        ERROR_TOO_MANY_REQUESTS -> "Demasiadas peticiones al servicio de voz"
        ERROR_SERVER_DISCONNECTED -> "El servicio de voz se ha desconectado"
        ERROR_LANGUAGE_NOT_SUPPORTED -> "Idioma no soportado por el servicio de voz"
        ERROR_CANNOT_LISTEN_TO_DOWNLOAD_EVENTS -> "No se puede escuchar la descarga del modelo de voz"
        else -> "Error de reconocimiento (código $code)"
    }

    /** Resultado elegido entre los candidatos del reconocedor. */
    data class RecognitionOutcome(
        val text: String,
        val confidence: Float?,
        val alternatives: List<String>,
    )

    /**
     * Picks the transcription with the highest confidence. If the service returns
     * confianzas (algunos lo dejan vacío), se queda con la primera.
     *
     * Returns null when no usable transcription exists.
     */
    fun bestResult(texts: List<String>?, confidences: List<Float>?): RecognitionOutcome? {
        val candidates = texts?.mapIndexed { index, text -> index to text.trim() }
            ?.filter { it.second.isNotEmpty() }
            .orEmpty()
        if (candidates.isEmpty()) return null

        val usableConfidences = confidences?.takeIf { it.size == texts?.size }
        val bestIndex = if (usableConfidences != null) {
            candidates.maxByOrNull { (index, _) -> usableConfidences[index] }?.first ?: candidates.first().first
        } else {
            candidates.first().first
        }

        return RecognitionOutcome(
            text = candidates.first { it.first == bestIndex }.second,
            confidence = usableConfidences?.getOrNull(bestIndex)?.takeIf { it > 0f },
            alternatives = candidates.map { it.second },
        )
    }

    /** Formats the confidence for display (0-100%) or an empty string. */
    fun formatConfidence(confidence: Float?): String =
        confidence?.let { "${(it * 100).toInt()} %" } ?: ""
}

/** Configuración del plugin speech declarada en app.yaml. */
data class SpeechConfig(
    val language: String = "es-ES",
    val maxResults: Int = 5,
    val partialResults: Boolean = true,
    val prompt: String = "",
) {
    companion object {
        val MAX_RESULTS_RANGE = 1..10

        fun from(config: Map<String, String>): SpeechConfig = SpeechConfig(
            language = SpeechSupport.normalizeLanguage(config["language"], "es-ES"),
            maxResults = (config["maxResults"]?.trim()?.toIntOrNull() ?: 5)
                .coerceIn(MAX_RESULTS_RANGE.first, MAX_RESULTS_RANGE.last),
            partialResults = config["partialResults"]?.trim()?.toBooleanStrictOrNull() ?: true,
            prompt = config["prompt"]?.trim().orEmpty(),
        )
    }
}
