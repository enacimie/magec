package com.magec.runtime.plugins.i18n

import java.util.Locale

/**
 * Language normalization. Pure (JVM-testable).
 */
object I18nSupport {

    private val LANGUAGE = Regex("^[a-z]{2,3}$")

    /** `"es, en , fr"` → `["es", "en", "fr"]` (normalizados y sin duplicados). */
    fun parseLanguages(csv: String?): List<String> =
        csv.orEmpty().split(',')
            .mapNotNull { normalize(it) }
            .distinct()

    /**
     * Canonical form: language lowercase, script in title case, region
     * title case, region uppercase (`ES_es` -> `es-ES`, `zh-hans-cn` -> `zh-Hans-CN`).
     * Null when no usable code remains.
     */
    fun normalize(tag: String?): String? {
        val parts = tag?.trim()?.replace('_', '-')
            ?.split('-')
            ?.filter { it.isNotEmpty() }
            ?: return null
        if (parts.isEmpty()) return null

        val language = parts.first().lowercase(Locale.US)
        if (!LANGUAGE.matches(language)) return null

        val rest = parts.drop(1).map { part ->
            if (part.length == 4 && part.all { it.isLetter() }) {
                part.lowercase(Locale.US).replaceFirstChar { it.uppercase() }
            } else {
                part.uppercase(Locale.US)
            }
        }
        return (listOf(language) + rest).joinToString("-")
    }

    /** True when the tag (or its base language) is in the configured list. */
    fun isSupported(tag: String, supported: List<String>): Boolean {
        if (supported.isEmpty()) return true
        val normalized = normalize(tag) ?: return false
        return supported.any {
            it.equals(normalized, ignoreCase = true) ||
                it.equals(normalized.substringBefore('-'), ignoreCase = true)
        }
    }

    /** Visible label for the UI (per-language names are up to the app). */
    fun displayName(tag: String): String = tag.uppercase(Locale.US)
}

/** I18n plugin configuration declared in app.yaml. */
data class I18nConfig(
    val languages: List<String> = emptyList(),
) {
    companion object {
        fun from(config: Map<String, String>): I18nConfig =
            I18nConfig(languages = I18nSupport.parseLanguages(config["languages"]))
    }
}
