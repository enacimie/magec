package com.magec.runtime.plugins.translate

import java.util.Locale

/**
 * Normalización de códigos de idioma. Pura (JVM-testable).
 *
 * ML Kit on-device trabaja con el subtag primario (`es`, `en`, `zh`…), así
 * que `es-MX` o `ES_es` se reducen a `es`. La validación real de que el
 * idioma está soportado la hace `TranslateLanguage.fromLanguageTag` en el
 * plugin (la lista crece con las versiones de ML Kit; duplicarla aquí sería
 * una fuente de desincronización).
 */
object TranslateSupport {

    val TEXT_MAX_LENGTH = 5_000

    /**
     * `ES`, `es-MX`, `es_es` → `es`. Devuelve null si no queda un código
     * aprovechable (vacío, solo separadores).
     */
    fun normalize(code: String?): String? {
        val cleaned = code?.trim()?.lowercase(Locale.US)?.replace('_', '-')
            ?: return null
        if (cleaned.isEmpty()) return null
        val primary = cleaned.substringBefore('-').trim()
        if (primary.isEmpty()) return null
        return primary
    }

    /**
     * Igual que [normalize] pero con mensaje de error listo para devolver al
     * usuario.
     */
    fun normalizeOrError(code: String?, parameter: String): Result<String> {
        val normalized = normalize(code)
            ?: return Result.failure(
                IllegalArgumentException("translate requires '$parameter' (p. ej. \"es\", \"en\", \"fr\")")
            )
        return Result.success(normalized)
    }

    /**
     * Normaliza y comprueba que el texto no está vacío ni excede el límite
     * razonable de una llamada on-device.
     */
    fun validateText(text: String?): Result<String> {
        val value = text?.trim().orEmpty()
        if (value.isEmpty()) {
            return Result.failure(IllegalArgumentException("translate requires 'text'"))
        }
        if (value.length > TEXT_MAX_LENGTH) {
            return Result.failure(
                IllegalArgumentException(
                    "translate: el texto tiene ${value.length} caracteres; el máximo por llamada es $TEXT_MAX_LENGTH"
                )
            )
        }
        return Result.success(value)
    }

    /** Mismo idioma origen y destino no es un error, pero se informa. */
    fun sameLanguage(from: String, to: String): Boolean = from == to
}

/** Configuración del plugin translate declarada en app.yaml. */
data class TranslateConfig(
    val from: String? = null,
    val to: String? = null,
    val wifiOnly: Boolean = false,
) {
    companion object {
        fun from(config: Map<String, String>): TranslateConfig = TranslateConfig(
            from = TranslateSupport.normalize(config["from"]),
            to = TranslateSupport.normalize(config["to"]),
            wifiOnly = config["wifiOnly"]?.trim()?.toBooleanStrictOrNull() ?: false,
        )
    }
}
