package com.magec.runtime.plugins.payments

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.navigation.NavController
import com.magec.runtime.plugin.ActionResult
import com.magec.runtime.plugin.MagecPlugin
import com.magec.runtime.plugin.PluginConfig
import com.magec.runtime.plugin.PluginConfigImpl
import com.magec.runtime.plugin.PluginRegistry
import com.magec.runtime.plugin.PluginScreen
import org.koin.java.KoinJavaComponent

/**
 * Plugin de fábrica: pago por pasarela externa.
 *
 * `checkout` abre en el navegador la URL configurada (`checkoutUrl`,
 * obligatoria — el validador bloquea el build sin ella) sustituyendo
 * placeholders `{amount}`, `{currency}`, `{description}`, `{reference}`.
 * Funciona con Stripe Payment Links, PayPal, Redsys, etc. **No** procesa
 * tarjetas ni confirma pagos dentro de la app: eso es del proveedor.
 *
 * Configuración en app.yaml:
 * ```yaml
 * plugins:
 *   - id: payments
 *     version: "1.0.0"
 *     config:
 *       checkoutUrl: "https://buy.stripe.com/xxx?client_reference_id={reference}"
 *       currency: "EUR"
 * ```
 *
 * Acciones:
 * - `payments.checkout` (`amount?`, `currency?`, `description?`, `reference?`)
 *   → `{url, opened}`
 *
 * Pantalla: `type: plugin`, `plugin: payments`, `screen: checkout`.
 */
class PaymentsPlugin : MagecPlugin {
    override val id = "payments"
    override val version = "1.0.0"
    override val enabledByDefault = true

    private var pluginConfig: PluginConfig? = null
    private var config = PaymentsConfig()

    override fun configure(config: Map<String, String>) {
        this.config = PaymentsConfig.from(config)
        this.pluginConfig = PluginConfigImpl(config)
    }

    override fun config(): PluginConfig? = pluginConfig

    override fun register(registry: PluginRegistry) {
        registry.registerAction("payments.checkout") { input ->
            val values = mapOf(
                "amount" to input.params["amount"]?.toString().orEmpty(),
                "currency" to (input.params["currency"]?.toString() ?: config.currency),
                "description" to input.params["description"]?.toString().orEmpty(),
                "reference" to (input.params["reference"]?.toString()
                    ?: System.currentTimeMillis().toString()),
            )
            PaymentsSupport.buildCheckoutUrl(config.checkoutUrl, values).fold(
                onSuccess = { url -> openInBrowser(url) },
                onFailure = { error -> ActionResult.Error(error.message ?: "URL de pago no válida") },
            )
        }
    }

    override fun screens(): List<PluginScreen> = listOf(
        PluginScreen(
            route = "payments/checkout",
            label = "Pago",
        ) { navController: NavController -> PaymentsCheckoutScreen(navController, this) },
    )

    // ─── API usada también por la pantalla ───────────────────────────────

    /** Abre la pasarela con una referencia nueva; devuelve la URL abierta. */
    fun checkout(
        reference: String? = null,
        amount: String? = null,
        description: String? = null,
    ): Result<String> {
        // P12: el botón de la pantalla puede ahora rellenar `{amount}` y
        // `{description}` (antes solo la acción `call` podía, y la pantalla
        // los dejaba vacíos).
        val values = mapOf(
            "reference" to (reference ?: System.currentTimeMillis().toString()),
            "currency" to config.currency,
            "amount" to amount.orEmpty(),
            "description" to description.orEmpty(),
        )
        val url = PaymentsSupport.buildCheckoutUrl(config.checkoutUrl, values).getOrElse { error ->
            return Result.failure(error)
        }
        return when (val result = openInBrowser(url)) {
            is ActionResult.Success -> Result.success(url)
            is ActionResult.Error -> Result.failure(IllegalStateException(result.message))
        }
    }

    val checkoutHost: String get() = PaymentsSupport.hostOf(config.checkoutUrl)

    val currency: String get() = config.currency

    private fun openInBrowser(url: String): ActionResult {
        val context = context()
        return try {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            ActionResult.Success(mapOf("url" to url, "opened" to true))
        } catch (e: ActivityNotFoundException) {
            ActionResult.Error("No hay ningún navegador instalado para abrir la pasarela de pago")
        }
    }

    private fun context(): Context = KoinJavaComponent.getKoin().get<Context>()
}
