package com.magec.runtime.plugins.http

/**
 * Resolución de URLs y parsing de configuración del plugin http.
 * Lógica pura (JVM-testable).
 */
object HttpSupport {

    /**
     * Si [url] es absoluta (http/https) se usa tal cual; si es relativa se
     * resuelve contra [baseUrl]. Sin base ni esquema, se devuelve tal cual
     * para que el cliente HTTP falle con un mensaje claro.
     */
    fun resolveUrl(baseUrl: String, url: String): String {
        if (url.startsWith("http://") || url.startsWith("https://")) return url
        if (baseUrl.isBlank()) return url
        return baseUrl.trimEnd('/') + "/" + url.trimStart('/')
    }

    /** true solo para URLs http(s) que el plugin puede solicitar. */
    fun isSupported(url: String): Boolean =
        url.startsWith("http://") || url.startsWith("https://")
}

/**
 * Configuración validada del plugin http (valores acotados; nunca negativos).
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
