package com.magec.runtime.plugins.payments

import java.net.URLEncoder

/**
 * Payment URL construction. Pure (JVM-testable).
 *
 * El plugin no procesa tarjetas ni cobra: abre la pasarela externa que el
 * autor configure (`checkoutUrl`), con placeholders `{amount}`, `{currency}`,
 * `{description}`, `{reference}` sustituidos y URL-encoded. La confirmación
 * of the payment arrives via the provider (webhook/panel), not through this app.
 */
object PaymentsSupport {

    private val PLACEHOLDER = Regex("\\{([a-zA-Z][a-zA-Z0-9_]*)}")

    /**
     * Sustituye `{clave}` por su valor URL-encoded. Si la plantilla usa una
     * clave sin valor, devuelve error con la lista — nunca una URL a medias.
     */
    fun buildCheckoutUrl(template: String, values: Map<String, String>): Result<String> {
        val trimmed = template.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("payments: 'checkoutUrl' está vacía"))
        }
        val missing = linkedSetOf<String>()
        val result = PLACEHOLDER.replace(trimmed) { match ->
            val key = match.groupValues[1]
            val value = values[key]
            if (value.isNullOrEmpty()) {
                missing += key
                match.value
            } else {
                URLEncoder.encode(value, "UTF-8")
            }
        }
        return if (missing.isEmpty()) {
            Result.success(result)
        } else {
            Result.failure(
                IllegalArgumentException(
                    "payments.checkout: la URL de pago necesita valores para " +
                        missing.joinToString(", ") { "{$it}" }
                )
            )
        }
    }

    /** URL host for display in the UI; the whole URL when that is not possible. */
    fun hostOf(url: String): String {
        val withoutScheme = url.substringAfter("://", missingDelimiterValue = url)
        val authority = withoutScheme.substringBefore('/').substringBefore('?')
        return authority.ifEmpty { url }
    }

    /** True when the author configured an http(s)-looking URL. */
    fun isUsableCheckoutUrl(url: String): Boolean =
        url.startsWith("http://") || url.startsWith("https://")
}

/** Configuración del plugin payments declarada en app.yaml. */
data class PaymentsConfig(
    val checkoutUrl: String = "",
    val currency: String = "EUR",
) {
    companion object {
        fun from(config: Map<String, String>): PaymentsConfig = PaymentsConfig(
            checkoutUrl = config["checkoutUrl"]?.trim().orEmpty(),
            currency = config["currency"]?.trim()?.uppercase()?.takeIf { it.isNotEmpty() } ?: "EUR",
        )
    }
}
