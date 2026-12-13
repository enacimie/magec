package com.magec.runtime.plugins.http

/**
 * URL resolution and configuration parsing for the http plugin.
 * Pure logic (JVM-testable).
 */
object HttpSupport {

    /**
     * If [url] is absolute (http/https) it is used as-is; a relative one is
     * resolved against [baseUrl]. Without a base or scheme it is returned as-is
     * so the HTTP client fails with a clear message.
     */
    fun resolveUrl(baseUrl: String, url: String): String {
        if (url.startsWith("http://") || url.startsWith("https://")) return url
        if (baseUrl.isBlank()) return url
        return baseUrl.trimEnd('/') + "/" + url.trimStart('/')
    }

    /** true only for http(s) URLs the plugin may request. */
    fun isSupported(url: String): Boolean =
        url.startsWith("http://") || url.startsWith("https://")
}

/**
 * Validated http plugin configuration (bounded values; never negative).
 */
data class HttpConfig(
    val baseUrl: String = "",
    val timeoutMs: Int = 30_000,
    val retries: Int = 1,
) {
    companion object {
        const val MIN_TIMEOUT_MS = 1_000
        const val MAX_TIMEOUT_MS = 120_000
        const val MAX_RETRIES = 5

        fun from(config: Map<String, String>): HttpConfig = HttpConfig(
            baseUrl = config["baseUrl"]?.trim().orEmpty(),
            timeoutMs = (config["timeoutMs"]?.trim()?.toIntOrNull() ?: 30_000)
                .coerceIn(MIN_TIMEOUT_MS, MAX_TIMEOUT_MS),
            retries = (config["retries"]?.trim()?.toIntOrNull() ?: 1)
                .coerceIn(0, MAX_RETRIES),
        )
    }
}
