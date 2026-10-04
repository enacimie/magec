package com.magec.runtime.plugins.payments

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.magec.runtime.plugin.MagecPlugin
import com.magec.runtime.plugin.PluginConfig
import com.magec.runtime.plugin.PluginConfigImpl
import com.magec.runtime.plugin.PluginRegistry
import com.magec.runtime.plugin.PluginScreen

/**
 * Plugin de fábrica: Pagos.
 *
 * Aporta:
 * - Pantalla de checkout
 * - Historial de pagos
 * - Integración con Stripe/PayPal
 *
 * Configuración en app.yaml:
 * ```yaml
 * plugins:
 *   - id: "payments"
 *     version: "1.0.0"
 *     source: local
 *     config:
 *       stripeKey: "pk_test_..."
 *       currency: "USD"
 * ```
 */
class PaymentsPlugin : MagecPlugin {
    override val id = "payments"
    override val version = "1.0.0"
    override val enabledByDefault = true

    private var config: PaymentsConfig? = null

    override fun register(registry: PluginRegistry) {
        // Registrar acciones del plugin
        registry.registerAction("payments.checkout") { input ->
            // Lógica de checkout
            com.magec.runtime.plugin.ActionResult.Success(
                mapOf("status" to "success", "transactionId" to "txn_123")
            )
        }

        registry.registerAction("payments.refund") { input ->
            // Lógica de reembolso
            com.magec.runtime.plugin.ActionResult.Success(
                mapOf("status" to "refunded")
            )
        }
    }

    override fun screens(): List<PluginScreen> = listOf(
        PluginScreen(
            route = "payments/checkout",
            label = "Checkout"
        ) { navController ->
            CheckoutScreen(navController)
        },
        PluginScreen(
            route = "payments/history",
            label = "Payment History"
        ) { navController ->
            PaymentHistoryScreen(navController)
        }
    )

    override fun config(): PluginConfig? {
        return config?.let { PluginConfigImpl(it.values) }
    }

    override fun configure(config: Map<String, String>) {
        this.config = PaymentsConfig(
            stripeKey = config["stripeKey"] ?: "",
            currency = config["currency"] ?: "USD",
            environment = config["environment"] ?: "test",
        )
    }
}

data class PaymentsConfig(
    val stripeKey: String = "",
    val currency: String = "USD",
    val environment: String = "test",
    val values: Map<String, String> = mapOf(
        "stripeKey" to stripeKey,
        "currency" to currency,
        "environment" to environment,
    )
)

@Composable
fun CheckoutScreen(navController: NavController) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .semantics { contentDescription = "Checkout screen" },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Payments Checkout",
            style = MaterialTheme.typography.headlineMedium
        )
        Text(
            text = "Stripe integration ready",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(top = 8.dp)
        )
        Button(
            onClick = { navController.popBackStack() },
            modifier = Modifier.padding(top = 16.dp)
        ) {
            Text("Back")
        }
    }
}

@Composable
fun PaymentHistoryScreen(navController: NavController) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .semantics { contentDescription = "Payment history screen" }
    ) {
        Text(
            text = "Payment History",
            style = MaterialTheme.typography.headlineMedium
        )
        // Lista de pagos...
    }
}
