package com.magec.runtime.plugins.translate

import java.util.Locale

/**
 * Language-code normalization. Pure (JVM-testable).
 *
 * On-device ML Kit works with the primary subtag (`es`, `en`, `zh`...), so
 * that `es-MX` or `ES_es` reduce to `es`. The real validation that the
 * language is supported is done by `TranslateLanguage.fromLanguageTag` in the
 * plugin (the list grows with ML Kit versions; duplicating it here would be
 * a desync source).
 */
object TranslateSupport {

    val TEXT_MAX_LENGTH = 5_000

    /**
     * `ES`, `es-MX`, `es_es` -> `es`. Returns null when no valid code remains
     * usable (empty, separators only).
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
     * Like [normalize] but with an error message ready to return to the
     * user.
     */
    fun normalizeOrError(code: String?, parameter: String): Result<String> {
        val normalized = normalize(code)
            ?: return Result.failure(
                IllegalArgumentException("translate requires '$parameter' (p. ej. \"es\", \"en\", \"fr\")")
            )
        return Result.success(normalized)
    }

    /**
     * Normalizes and checks that the text is not empty and does not exceed the limit
     * reasonable for an on-device call.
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

    /** Same source and target language is not an error, but it is reported. */
    fun sameLanguage(from: String, to: String): Boolean = from == to
}

/** Translate plugin configuration declared in app.yaml. */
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
