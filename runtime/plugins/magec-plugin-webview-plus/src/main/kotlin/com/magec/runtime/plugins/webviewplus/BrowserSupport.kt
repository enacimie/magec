package com.magec.runtime.plugins.webviewplus

import java.util.Locale

/**
 * Lógica del navegador embebido. Pura (JVM-testable): el plugin aporta el
 * WebView real.
 */
object BrowserSupport {

    /** Normaliza una URL escrita a mano: sin esquema se asume `https://`. */
    fun normalizeUrl(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        return when {
            trimmed.startsWith("http://") || trimmed.startsWith("https://") ||
                trimmed.startsWith("file://") || trimmed.startsWith("content://") ||
                trimmed.startsWith("about:") || trimmed.startsWith("data:") -> trimmed
            trimmed.contains("://") -> trimmed
            else -> "https://$trimmed"
        }
    }

    /**
     * Host de una URL, sin esquema, usuario, puerto ni ruta. Cadena vacía si
     * no se puede determinar: URLs opacas (`about:blank`, `data:…`) y
     * `file://` no tienen host.
     */
    fun hostOf(url: String): String {
        val colon = url.indexOf(':')
        val slash = url.indexOf('/')
        val hasScheme = colon > 0 && (slash < 0 || colon < slash)
        val authority = if (!hasScheme) {
            url.substringBefore('/').substringBefore('?').substringBefore('#')
        } else {
            val afterScheme = url.substring(colon + 1)
            if (!afterScheme.startsWith("//")) return ""
            afterScheme.removePrefix("//").substringBefore('/').substringBefore('?').substringBefore('#')
        }
        val withoutUser = authority.substringAfterLast('@')
        return withoutUser.substringBefore(':').lowercase(Locale.US)
    }

    /** Lista de hosts desde `config` o params: `"a.com, b.com"`. */
    fun parseHosts(csv: String?): List<String> =
        csv.orEmpty().split(',')
            .map { it.trim().lowercase(Locale.US) }
            .filter { it.isNotEmpty() }
            .distinct()

    /**
     * Un host bloquea su dominio y sus subdominios: `"ads.example.com"` está
     * bloqueado por `"example.com"`, y `"example.com"` no bloquea a
     * `"notexample.com"`.
     */
    fun isBlocked(url: String, blockedHosts: List<String>): Boolean {
        if (blockedHosts.isEmpty()) return false
        val host = hostOf(url)
        if (host.isEmpty()) return false
        return blockedHosts.any { blocked ->
            val normalized = blocked.removePrefix("*.").trim('.')
            host == normalized || host.endsWith(".$normalized")
        }
    }
}

/** Configuración del plugin webview-plus declarada en app.yaml. */
data class BrowserConfig(
    val jsEnabled: Boolean = true,
    val domStorage: Boolean = true,
    val zoom: Boolean = true,
    val autoplay: Boolean = false,
    val openExternalLinks: Boolean = false,
    val userAgent: String = "",
    val blockedHosts: List<String> = emptyList(),
) {
    companion object {
        fun from(config: Map<String, String>): BrowserConfig = BrowserConfig(
            jsEnabled = config["jsEnabled"]?.trim()?.toBooleanStrictOrNull() ?: true,
            domStorage = config["domStorage"]?.trim()?.toBooleanStrictOrNull() ?: true,
            zoom = config["zoom"]?.trim()?.toBooleanStrictOrNull() ?: true,
            autoplay = config["autoplay"]?.trim()?.toBooleanStrictOrNull() ?: false,
            openExternalLinks = config["openExternalLinks"]?.trim()?.toBooleanStrictOrNull() ?: false,
            userAgent = config["userAgent"]?.trim().orEmpty(),
            blockedHosts = BrowserSupport.parseHosts(config["blockHosts"]),
        )
    }
}
